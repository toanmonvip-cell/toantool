import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.objectweb.asm.*;

/** Observe native row selection only. No action dispatch and no change to the selection. */
public final class GuildSelection implements Opcodes {
    public static void main(String[] args) throws Exception {
        byte[] input = Files.readAllBytes(Paths.get(args[0]));
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input));
        if (!sha.equals("2b231468cc7abf9d855732322e5bf6529caddf2c40e3610dc470ab7906bd9aa7"))
            throw new IllegalArgumentException("Unsupported TabShopNew");
        ClassReader reader = new ClassReader(input);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        int[] edits = {0};
        reader.accept(new ClassVisitor(ASM9, writer) {
            public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                MethodVisitor out = super.visitMethod(access, name, desc, sig, ex);
                if (!name.equals("IIlIiIliiiillIi1lilii1lill1I") || !desc.equals("(ILjava/lang/Object;)V")) return out;
                return new MethodVisitor(ASM9, out) {
                    public void visitFieldInsn(int op, String owner, String field, String type) {
                        super.visitFieldInsn(op, owner, field, type);
                        if (edits[0] != 0 || op != GETFIELD || !owner.equals(reader.getClassName())
                                || !field.equals("idSelect") || !type.equals("I")) return;
                        // First idSelect read follows the join of all native list choices in slot 3.
                        mv.visitInsn(DUP);
                        mv.visitVarInsn(ILOAD, 1);
                        mv.visitVarInsn(ALOAD, 3);
                        mv.visitVarInsn(ALOAD, 0);
                        mv.visitFieldInsn(GETFIELD, owner, "IDTab", "I");
                        mv.visitMethodInsn(INVOKESTATIC, "local/compat/BrandKeyStateSource",
                            "onTradeSelection", "(IILjava/lang/Object;I)V", false);
                        edits[0]++;
                    }
                };
            }
        }, 0);
        if (edits[0] != 1) throw new IllegalStateException("Missing native selection");
        Files.write(Paths.get(args[1]), writer.toByteArray());
    }
}
