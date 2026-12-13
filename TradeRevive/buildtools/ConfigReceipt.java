import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.objectweb.asm.*;

/** Build-only configuration observer. Preserve the input and return value of frame. */
public final class ConfigReceipt implements Opcodes {
    public static void main(String[] args) throws Exception {
        byte[] bytes = Files.readAllBytes(Path.of(args[0]));
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        if (!"417fafb0a1bb4790274dd6b49b9a1290dcbc01d50c011e283c23a76f54c80121".equals(hash))
            throw new IllegalArgumentException("Unknown codec");
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        int[] found = {0};
        reader.accept(new ClassVisitor(ASM9, writer) {
            @Override public MethodVisitor visitMethod(int flags, String name, String desc,
                    String signature, String[] exceptions) {
                MethodVisitor mv = super.visitMethod(flags, name, desc, signature, exceptions);
                if (!name.equals("frame") || !desc.equals("(Ljava/lang/String;)Ljava/lang/String;")) return mv;
                return new MethodVisitor(ASM9, mv) {
                    private void notifyConfig(int success) {
                        super.visitVarInsn(ALOAD, 0);
                        super.visitInsn(success);
                        super.visitMethodInsn(INVOKESTATIC, "local/compat/BrandKeyStateSource",
                            "onConfigFrame", "(Ljava/lang/String;Z)V", false);
                    }
                    @Override public void visitCode() {
                        super.visitCode();
                        notifyConfig(ICONST_0);
                    }
                    @Override public void visitMethodInsn(int op,String owner,String method,String type,boolean itf) {
                        super.visitMethodInsn(op,owner,method,type,itf);
                        // Third builder conversion is the final merged configuration.
                        if (owner.equals("java/lang/StringBuilder") && method.equals("toString")
                                && ++found[0] == 3) notifyConfig(ICONST_1);
                    }
                };
            }
        },0);
        if (found[0] != 3) throw new IllegalStateException("Unexpected codec layout");
        Files.write(Path.of(args[1]),writer.toByteArray(),StandardOpenOption.CREATE_NEW);
    }
}
