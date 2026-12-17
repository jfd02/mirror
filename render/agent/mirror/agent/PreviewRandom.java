package mirror.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** Changes the delegate of Kotlin's singleton without changing its identity or any app signatures. */
final class PreviewRandom {
    static final String DEFAULT = "kotlin/random/Random$Default";
    private static final String RANDOM = "kotlin/random/Random";
    private static final String DELEGATE = "()L" + RANDOM + ";";
    private static final String SUPPLIER = "Ljava/util/function/UnaryOperator;";

    private PreviewRandom() {}

    static byte[] transform(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        boolean[] found = {false};
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM9, super.visitMethod(access, name, descriptor, signature, exceptions)) {
                    @Override
                    public void visitMethodInsn(int opcode, String owner, String method, String desc, boolean itf) {
                        super.visitMethodInsn(opcode, owner, method, desc, itf);
                        if (opcode == Opcodes.INVOKESTATIC && desc.equals(DELEGATE) &&
                                ((owner.equals(RANDOM + "Kt") || owner.equals("kotlin/random/PlatformRandomKt"))
                                        && method.equals("getDefaultRandom")
                                 || owner.equals(RANDOM) && method.equals("access$getDefaultRandom$cp"))) {
                            found[0] = true;
                            mv.visitMethodInsn(Opcodes.INVOKESTATIC, DEFAULT, "mirrorPreviewDelegate",
                                    "(L" + RANDOM + ";)L" + RANDOM + ";", false);
                        }
                    }
                };
            }
        }, 0);
        if (!found[0]) return null;

        writer.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC | Opcodes.ACC_VOLATILE,
                "mirrorPreviewRandom", SUPPLIER, null, null).visitEnd();
        // The hook lives on the stdlib class so it also works when Gradle and Robolectric use different loaders.
        MethodVisitor method = writer.visitMethod(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC,
                "mirrorPreviewDelegate", "(L" + RANDOM + ";)L" + RANDOM + ";", null, null);
        method.visitCode();
        method.visitFieldInsn(Opcodes.GETSTATIC, DEFAULT, "mirrorPreviewRandom", SUPPLIER);
        method.visitVarInsn(Opcodes.ASTORE, 1);
        method.visitVarInsn(Opcodes.ALOAD, 1);
        var unseeded = new org.objectweb.asm.Label();
        method.visitJumpInsn(Opcodes.IFNULL, unseeded);
        method.visitVarInsn(Opcodes.ALOAD, 1);
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/function/UnaryOperator",
                "apply", "(Ljava/lang/Object;)Ljava/lang/Object;", true);
        method.visitTypeInsn(Opcodes.CHECKCAST, RANDOM);
        method.visitInsn(Opcodes.ARETURN);
        method.visitLabel(unseeded);
        method.visitFrame(Opcodes.F_APPEND, 1, new Object[]{"java/util/function/UnaryOperator"}, 0, null);
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitInsn(Opcodes.ARETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
        writer.visitEnd();
        return writer.toByteArray();
    }
}
