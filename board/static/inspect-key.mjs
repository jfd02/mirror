// Stable bucket per source file. Keep full keys inside the bucket for collisions.
export function bucket(file) {
  let hash = 0x811c9dc5;
  for (const c of file) hash = Math.imul(hash ^ c.codePointAt(0), 0x01000193);
  return (hash >>> 0).toString(16);
}

export const callKey = c => [c.file,c.line,c.name].join(':');
