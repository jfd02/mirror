package mirror.agent;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;
import java.util.Arrays;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

/** Redirects locale-sensitive Java calls while preserving Java types at the sandbox boundary. */
public final class AndroidTextAgent implements ClassFileTransformer {
    private static final String BRIDGE = "mirror/libcore/";
    private static final String WEAR_RESOURCES = "androidx/wear/compose/materialcore/ResourcesKt";
    private static final String SANDBOX = "org.robolectric.internal.bytecode.SandboxClassLoader";
    private static final String[] APP_PACKAGES = Arrays.stream(System.getProperty("canvas.appPackages", "").split(","))
            .map(String::trim).filter(pkg -> !pkg.isEmpty()).map(pkg -> pkg.replace('.', '/') + "/").toArray(String[]::new);
    private static final ClassValue<Boolean> SANDBOX_LOADER = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> loader) {
            for (Class<?> type = loader; type != null; type = type.getSuperclass()) {
                if (type.getName().equals(SANDBOX)) return true;
            }
            return false;
        }
    };
    private static final Set<String> BREAKS = Set.of(
            "getLineInstance", "getWordInstance", "getSentenceInstance", "getCharacterInstance", "getAvailableLocales");
    private static final Set<String> NUMBERS = Set.of("getInstance", "getNumberInstance", "getCurrencyInstance",
            "getIntegerInstance", "getPercentInstance", "getAvailableLocales");
    private static final Set<String> DATES = Set.of(
            "getInstance", "getTimeInstance", "getDateInstance", "getDateTimeInstance", "getAvailableLocales");
    private static final Set<String> CHARACTER = Set.of(
            "digit", "isDefined", "isDigit", "isLetter", "isLetterOrDigit", "isLowerCase",
            "isUpperCase", "isTitleCase", "isMirrored", "isSpaceChar", "isIdentifierIgnorable",
            "isJavaIdentifierPart", "isJavaIdentifierStart", "isUnicodeIdentifierPart", "isUnicodeIdentifierStart",
            "toLowerCase", "toUpperCase", "toTitleCase");
    private static final Set<String> CHARACTER_BRIDGE = Set.of(
            "getType", "getDirectionality", "getNumericValue", "isWhitespace", "isAlphabetic", "isIdeographic",
            "isEmoji", "isEmojiPresentation", "isEmojiModifier", "isEmojiModifierBase", "isEmojiComponent",
            "isExtendedPictographic");
    private static final Set<String> DISPLAY = Set.of(
            "getDisplayLanguage", "getDisplayCountry", "getDisplayScript", "getDisplayVariant", "getDisplayName");

    public static void premain(String arguments, Instrumentation instrumentation) {
        instrumentation.addTransformer(new AndroidTextAgent());
    }

    @Override
    public byte[] transform(ClassLoader loader, String name, Class<?> redefined,
                            ProtectionDomain protectionDomain, byte[] bytes) {
        if (PreviewRandom.DEFAULT.equals(name)) return PreviewRandom.transform(bytes);
        if ("com/android/internal/util/ArrayUtils".equals(name) &&
                Boolean.getBoolean("canvas.discoveryAndroid") && !inSandbox(loader)) {
            return PreviewDiscovery.hostArrays(bytes);
        }
        if (name == null || name.startsWith(BRIDGE) || name.startsWith("android/") || name.startsWith("com/android/")
                || name.startsWith("libcore/") || name.startsWith("org/robolectric/") || !inSandbox(loader)) {
            return null;
        }
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, 0);
        boolean appCode = Arrays.stream(APP_PACKAGES).anyMatch(name::startsWith);
        Rewriter rewriter = new Rewriter(writer, name.equals(WEAR_RESOURCES), appCode);
        ClassVisitor visitor = rewriter;
        // Bidi is final. Compose keeps it inside its text implementation, so redirect the type there.
        if (name.startsWith("androidx/compose/ui/text/") || name.equals("mirror/render/AndroidTextTest")) {
            visitor = new ClassRemapper(rewriter, new Remapper(Opcodes.ASM9) {
                @Override public String map(String type) {
                    if (!type.equals("java/text/Bidi")) return type;
                    rewriter.changed = true;
                    return BRIDGE + "IcuBidi";
                }
            });
        }
        reader.accept(visitor, 0);
        return rewriter.changed ? writer.toByteArray() : null;
    }

    private static boolean inSandbox(ClassLoader loader) {
        for (ClassLoader current = loader; current != null; current = current.getParent()) {
            if (SANDBOX_LOADER.get(current.getClass())) return true;
        }
        return false;
    }

    private static final class Rewriter extends ClassVisitor {
        boolean changed;
        private final boolean wearResources;
        private final boolean appCode;

        Rewriter(ClassWriter output, boolean wearResources, boolean appCode) {
            super(Opcodes.ASM9, output);
            this.wearResources = wearResources;
            this.appCode = appCode;
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
            return new MethodVisitor(Opcodes.ASM9, super.visitMethod(access, name, descriptor, signature, exceptions)) {
                private int pendingDecimalFormat;
                private int pendingDateFormat;

                @Override
                public void visitTypeInsn(int opcode, String type) {
                    if (opcode == Opcodes.NEW) {
                        if (type.equals("java/text/DecimalFormat")) {
                            pendingDecimalFormat++;
                            type = BRIDGE + "IcuDecimalFormat";
                            changed = true;
                        } else if (type.equals("java/text/SimpleDateFormat")) {
                            pendingDateFormat++;
                            type = BRIDGE + "IcuDateFormat";
                            changed = true;
                        }
                    }
                    super.visitTypeInsn(opcode, type);
                }

                @Override
                public void visitMethodInsn(int opcode, String owner, String method, String desc, boolean itf) {
                    if (appCode && opcode == Opcodes.INVOKESTATIC && owner.equals("kotlinx/coroutines/Dispatchers")
                            && method.equals("getDefault") && desc.equals("()Lkotlinx/coroutines/CoroutineDispatcher;")) {
                        changed = true;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, "mirror/render/PreviewBackgroundWork",
                                "defaultDispatcher", desc, false);
                        return;
                    }
                    if (opcode == Opcodes.INVOKESPECIAL && method.equals("<init>")) {
                        if (owner.equals("java/text/DecimalFormat") && pendingDecimalFormat > 0) {
                            pendingDecimalFormat--;
                            owner = BRIDGE + "IcuDecimalFormat";
                        } else if (owner.equals("java/text/SimpleDateFormat") && pendingDateFormat > 0) {
                            pendingDateFormat--;
                            owner = BRIDGE + "IcuDateFormat";
                        }
                    }
                    if (opcode == Opcodes.INVOKESTATIC) {
                        if (wearResources && name.equals("currentTimeMillis") && method.equals("currentTimeMillis")
                                && desc.equals("()J") && (owner.equals("java/lang/System")
                                || owner.equals("org/robolectric/shadows/ShadowSystem"))) {
                            changed = true;
                            super.visitMethodInsn(opcode, BRIDGE + "WatchClock", method, desc, false);
                            return;
                        }
                        String target = staticTarget(owner, method, desc);
                        if (target != null) {
                            changed = true;
                            if (owner.equals("java/lang/Character")) {
                                // The JVM uses an int stack slot for both char and int.
                                desc = desc.replace("(C", "(I");
                                if (desc.endsWith(")C")) desc = desc.substring(0, desc.length() - 1) + "I";
                            }
                            if (owner.endsWith("FormatSymbols")) method = "symbols";
                            else if (owner.equals("java/text/NumberFormat") || owner.equals("java/text/DateFormat")) {
                                method = "android" + Character.toUpperCase(method.charAt(0)) + method.substring(1);
                            }
                            super.visitMethodInsn(opcode, target, method, desc, false);
                            return;
                        }
                    }
                    String target = opcode == Opcodes.INVOKEVIRTUAL ? virtualTarget(owner, method, desc) : null;
                    if (target != null) {
                        changed = true;
                        String receiver = owner.startsWith("java/text/") ? "java/text/Format" : owner;
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, target, method, "(L" + receiver + ";" + desc.substring(1), false);
                        return;
                    }
                    super.visitMethodInsn(opcode, owner, method, desc, itf);
                }
            };
        }
    }

    private static String staticTarget(String owner, String method, String desc) {
        return switch (owner) {
            case "java/text/BreakIterator" -> BREAKS.contains(method) ? BRIDGE + "IcuBreakIterator" : null;
            case "java/text/NumberFormat" -> NUMBERS.contains(method) ? BRIDGE + "IcuDecimalFormat" : null;
            case "java/text/DecimalFormatSymbols" -> method.equals("getInstance") ? BRIDGE + "IcuDecimalFormat" : null;
            case "java/text/DateFormat" -> DATES.contains(method) ? BRIDGE + "IcuDateFormat" : null;
            case "java/text/DateFormatSymbols" -> method.equals("getInstance") ? BRIDGE + "IcuDateFormat" : null;
            case "java/text/Collator" -> method.equals("getInstance") || method.equals("getAvailableLocales")
                    ? BRIDGE + "IcuCollator" : null;
            case "java/text/Normalizer" -> method.equals("normalize") || method.equals("isNormalized")
                    ? BRIDGE + "AndroidText" : null;
            case "java/lang/String" -> method.equals("format") ? BRIDGE + "AndroidText" : null;
            case "java/lang/Character" -> CHARACTER_BRIDGE.contains(method) ? BRIDGE + "AndroidText"
                    : CHARACTER.contains(method) ? "android/icu/lang/UCharacter" : null;
            case "java/util/Locale" -> desc.startsWith("()") && (method.equals("getAvailableLocales")
                    || method.equals("getISOLanguages") || method.equals("getISOCountries")) ? BRIDGE + "AndroidText" : null;
            default -> null;
        };
    }

    private static String virtualTarget(String owner, String method, String desc) {
        return switch (owner) {
            case "java/lang/String" -> method.equals("toLowerCase") || method.equals("toUpperCase")
                    || method.equals("formatted") ? BRIDGE + "AndroidText" : null;
            case "java/util/Locale" -> DISPLAY.contains(method) ? BRIDGE + "AndroidText" : null;
            case "java/util/Currency" -> method.equals("getSymbol") || method.equals("getDisplayName")
                    || method.equals("getDefaultFractionDigits") ? BRIDGE + "AndroidText" : null;
            case "java/text/Format", "java/text/NumberFormat", "java/text/DecimalFormat" ->
                    method.equals("format") && (desc.equals("(Ljava/lang/Object;)Ljava/lang/String;")
                    || desc.equals("(Ljava/lang/Object;Ljava/lang/StringBuffer;Ljava/text/FieldPosition;)Ljava/lang/StringBuffer;")
                    || desc.equals("(D)Ljava/lang/String;") || desc.equals("(J)Ljava/lang/String;"))
                    ? BRIDGE + "IcuDecimalFormat" : null;
            default -> null;
        };
    }
}
