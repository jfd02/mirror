import { cpSync, mkdirSync, readdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';

const [upstream, output] = process.argv.slice(2);
const coordinate = 'androidx/constraintlayout';
const google = join(upstream, 'constraintlayout-compose-android', 'androidMain', coordinate, 'compose');
const port = join(upstream, 'constraintlayout-compose-multiplatform-wasm-js');
const compose = join(output, coordinate, 'compose');
const solver = join(output, coordinate, 'core');

function stageTree(input, destination, adapt) {
    mkdirSync(destination, { recursive: true });
    for (const entry of readdirSync(input, { withFileTypes: true })) {
        const source = join(input, entry.name);
        const target = join(destination, entry.name);
        if (entry.isDirectory()) stageTree(source, target, adapt);
        else if (entry.name.endsWith('.kt')) {
            const text = adapt(entry.name, readFileSync(source, 'utf8'));
            if (text != null) writeFileSync(target, text);
        }
    }
}

function replace(text, pattern, replacement) {
    if (!pattern.test(text)) throw new Error(`Pinned ConstraintLayout source changed: ${pattern}`);
    return text.replace(pattern, replacement);
}

// The solver is the Kotlin translation of Google's Java solver. Fold its two Wasm actuals
// into the staged compilation and use the host's existing weak reference implementation.
stageTree(join(port, 'commonMain', coordinate, 'core'), solver, (file, text) => {
    if (file === 'System.kt' || file === 'WeakReference.kt') return null;
    return text.replace(/^import kotlin\.jvm\.\w+\n/gm, '')
        .replace(/^[ \t]*@(?:JvmStatic|Throws\([^\n]*\))[ \t]*\n/gm, '');
});
const platform = join(solver, 'platform');
const system = join(port, 'wasmJsMain', coordinate, 'core/platform/System.wasmJs.kt');
writeFileSync(join(platform, 'System.kt'), readFileSync(system, 'utf8').replace(/\bactual /g, '')
    .replace('                println(value)', '                kotlin.io.println(value)') +
    '\ninternal interface PrintStream { fun println(value: String) }\n');
writeFileSync(join(platform, 'WeakReference.kt'), `package androidx.constraintlayout.core.platform

typealias WeakReference<T> = java.lang.ref.WeakReference<T>
`);

// Keep Google's Compose API and measure policies. Bridge JVM-only implementation details.
stageTree(google, compose, (file, text) => {
    if (file === 'MotionRenderDebug.kt') return null;
    text = text.replace(/^import (?:org\.intellij\.lang\.annotations\.Language|org\.jetbrains\.annotations\.TestOnly)\n/gm, '')
        .replace(/^[ \t]*@(?:JvmInline|JvmDefaultWithCompatibility)[ \t]*\n/gm, '')
        .replace(/@(?:TestOnly|SuppressWarnings\([^\n)]*\))\s*/g, '')
        .replace(/@Language\((?:value = )?"json5"\)\s*/g, '')
        .replace(/^import (.*)\.(WRAP_DIMENSION|MATCH_CONSTRAINT_SPREAD|MATCH_CONSTRAINT_WRAP|TRY_GIVEN_DIMENSIONS|USE_GIVEN_DIMENSIONS|PARENT)\n/gm,
            'import $1.Companion.$2\n')
        .replace(/javaClass != other\?\.javaClass/g, 'other == null || this::class != other::class');
    switch (file) {
        case 'ConstraintLayout.kt':
            text = text.replace(/^import (?:android\.os\.(?:Handler|Looper)|androidx\.compose\.foundation\.Image|androidx\.compose\.ui\.res\.painterResource)\n/gm, '')
                .replace('import androidx.constraintlayout.core.parser.CLElement', 'import androidx.constraintlayout.core.platform.System\nimport androidx.constraintlayout.core.parser.CLElement')
                .replace('java.lang.Long.parseLong(str2, 16)', 'str2.toLong(16)')
                .replace('lastMeasures = mutableMapOf<String, Array<Int>>()', 'lastMeasures = mutableMapOf<String?, Array<Int>>()');
            text = replace(text, /                    "image" -> \{[\s\S]*?\n                    }/, '');
            return replace(text, /    private var handler: Handler\? = null[\s\S]*?\n    }\n/, `
    // Browser composition and snapshot delivery run on the same thread.
    private val observer = SnapshotStateObserver { it() }
`);
        case 'JSONConstraintSet.kt':
            return text.replace('import androidx.constraintlayout.core.parser.CLKey', 'import androidx.constraintlayout.core.platform.System\nimport androidx.constraintlayout.core.parser.CLKey')
                .replace('key.value.float', 'key.value?.getFloat() ?: Float.NaN');
        case 'Measurer.kt':
            return text.replace('lastMeasures = mutableMapOf<String, Array<Int>>()', 'lastMeasures = mutableMapOf<String?, Array<Int>>()');
        case 'MotionLayout.kt':
            text = text.replace(/^import (?:android\.os\.Build|android\.view\.View|androidx\.annotation\.RequiresApi|androidx\.compose\.ui\.platform\.LocalView|kotlin\.jvm\.internal\.Ref\.FloatRef)\n/gm, '');
            text = replace(text, /    if \(\n\s*Build\.VERSION\.SDK_INT[\s\S]*?doShowBounds = true\n    }\n/, '');
            text = replace(text, /\/\*\* Wrapper to pass Class Verification[^\n]*\n@RequiresApi\(30\)\nprivate object Api30Impl \{[\s\S]*?\n}\n/, '');
            return replace(text, /FloatRef\(\)\.apply \{ element = progress \}/, 'floatArrayOf(progress)')
                .replaceAll('last.element', 'last[0]');
        case 'MotionMeasurer.kt':
            text = text.replace(/^import androidx\.compose\.ui\.graphics\.nativeCanvas\n/gm, '');
            text = replace(text, /        val debugRender = MotionRenderDebug\(23f\)\n        debugRender\.basicDraw\([\s\S]*?\n        \)\n/,
                '        // The Android Canvas path overlay is only available in Studio.\n');
            return replace(text, /        val debugRender = MotionRenderDebug\(23f\)\n\n        debugRender\.draw\([\s\S]*?\n        \)\n/, '');
        case 'MotionSceneScope.kt':
            return text.replace(/(elementName|toJSON|ext|csName|str): String\?/g, '$1: String')
                .replace('String.format("#%08X", this.toArgb())', '"#" + toArgb().toUInt().toString(16).padStart(8, \'0\')');
        case 'ToolingUtils.kt':
            return text.replace('anchor.target.owner', 'checkNotNull(anchor.target).owner')
                .replace('val widgetId = constraintWidget.stringId', 'val widgetId = constraintWidget.stringId.toString()');
        case 'TransitionScope.kt':
            return text.replace('protected fun <E : NamedPropertyOrValue?>', 'internal fun <E : NamedPropertyOrValue?>');
        default:
            return text;
    }
});

// Retain the Google source archive's notice with the generated source tree.
const license = join(upstream, 'constraintlayout-compose-android',
    'META-INF/androidx/constraintlayout/constraintlayout-compose/LICENSE.txt');
const notice = join(output, 'LICENSE-constraintlayout.txt');
mkdirSync(dirname(notice), { recursive: true });
cpSync(license, notice);
