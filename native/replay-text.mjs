// The pinned Android ICU common-data file maps each dictionary on first use.
// Keep its offsets and headers intact. Minikin's C++ Hyphenator also borrows
// a pointer at installation and reads the pattern trie only for hyphenation.
const tablesHash = 'a2c3ad74646e4d7afb7158ff45fec7586f7d6085519aa091445f24c81718f41f';
const hooks = ['at_measured_build','at_break','at_break_hyphenated','at_line_breaker_compute','at_line_breaker_new'];
const binding = name => 'export const ' + name + ' = (...args) => loadedWasm._.' + name + '(...args);';

export function splitText(loader, tables, address, hyphens, hash, write) {
    if (hash(tables) !== tablesHash || !hooks.every(name => loader.includes(binding(name)))) return loader;

    const chunks = {};
    function move(name, start, end) {
        const file = hash(tables.subarray(start, end)) + '.bin';
        write(file, tables.subarray(start, end));
        chunks[name] = [file, address + start, end - start];
        tables.fill(0, start, end);
    }
    const header = tables.readUInt16LE();
    const count = tables.readUInt32LE(header);
    for (let i=0; i<count; i++) {
        const entry = header + 4 + i*8;
        const offset = header + tables.readUInt32LE(entry);
        const path = tables.toString('ascii', offset, tables.indexOf(0,offset));
        const name = /\/brkitr\/(\w+)dict\.dict$/.exec(path)?.[1];
        if (name) move(name,header + tables.readUInt32LE(entry+4),header + tables.readUInt32LE(entry+12));
    }
    move('hyphen',hyphens,tables.length);

    for (const name of hooks) {
        loader = loader.replace(binding(name),
            'export const ' + name + ' = (...args) => { ensureText("' + name + '", args); return loadedWasm._.' + name + '(...args); };');
    }
    return loader + '\nconst ensureText = (' + lazyText + ')(' + JSON.stringify(chunks) +
        ', () => loadedWasm._.memory.buffer, new URL(".", import.meta.url));\n';
}

// Included in the generated loader. All calls into Android line breaking
// are synchronous. Fetch only the dictionary requested by the paragraph,
// using the same byte-preserving transport as the system font reader.
function lazyText(chunks, memory, base) {
    function need(name) {
        if (!chunks[name]) return;
        const [file,offset,length] = chunks[name];
        const request = new XMLHttpRequest();
        request.open('GET', new URL(file,base),false);
        request.overrideMimeType('text/plain; charset=x-user-defined');
        request.send();
        const data = request.responseText;
        if (request.status !== 200 || data.length !== length) throw Error('Incomplete Android text data: ' + name);
        const dest = new Uint8Array(memory(),offset,length);
        for (let i=0; i<length; i++) dest[i] = data.charCodeAt(i);
        delete chunks[name];
    }
    return (name,args) => {
        if (name === 'at_line_breaker_new') {
            if (args[1]) need('hyphen');
            return;
        }
        if ((name === 'at_measured_build' && args[4]) || (name === 'at_break_hyphenated' && args[9])) need('hyphen');
        const text = new Uint16Array(memory(),args[2],args[3]);
        for (const c of text) {
            if (c < 0xe00) continue;
            if (c < 0xe80) need('thai');
            else if (c < 0xf00) need('lao');
            else if (c >= 0x1780 && c <= 0x17ff) need('khmer');
            else if ((c >= 0x1000 && c <= 0x109f) || (c >= 0xa9e0 && c <= 0xa9ff) ||
                (c >= 0xaa60 && c <= 0xaa7f)) need('burmese');
            // Include supplementary Han and Kana, without charging emoji
            // or the object replacement character for the CJK dictionary.
            else if ((c >= 0x2e80 && c <= 0x9fff) || (c >= 0xac00 && c <= 0xd7ff) ||
                (c >= 0xf900 && c <= 0xfaff) || (c >= 0xff66 && c <= 0xff9f) ||
                c === 0xd82c || (c >= 0xd840 && c <= 0xd88f)) need('cj');
        }
    };
}
