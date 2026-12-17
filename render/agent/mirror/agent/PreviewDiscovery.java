package mirror.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** Uses the host JVM's array allocation in Android's text span containers during JUnit discovery. */
final class PreviewDiscovery {
    private PreviewDiscovery() {}

    static byte[] hostArrays(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, 0);
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                MethodVisitor method = super.visitMethod(access, name, descriptor, signature, exceptions);
                if (!name.startsWith("newUnpadded")) return method;
                return new MethodVisitor(Opcodes.ASM9, method) {
                    @Override
                    public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {
                        if (owner.equals("dalvik/system/VMRuntime")) {
                            if (name.equals("getRuntime")) return;
                            if (name.equals("newUnpaddedArray")) {
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/reflect/Array", "newInstance",
                                        descriptor, false);
                                return;
                            }
                        }
                        super.visitMethodInsn(opcode, owner, name, descriptor, isInterface);
                    }
                };
            }
        }, 0);
        return writer.toByteArray();
    }
}
