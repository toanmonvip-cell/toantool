import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.objectweb.asm.*;

/** Use ordinary movement on the sale map for regular V3 trade for the verified V7.20 build. */
public final class SmoothSale implements Opcodes {
    public static void main(String[] args) throws Exception {
        byte[] bytes = Files.readAllBytes(Path.of(args[0]));
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        if (!sha.equals("8f86d7ddba5f1f4afd8045556e34e743c171d2b8b26e4821bca1378e56cef6fa"))
            throw new IllegalArgumentException("Unknown TradeEscort");
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        int[] edits = new int[2];
        reader.accept(new ClassVisitor(ASM9, writer) {
            public MethodVisitor visitMethod(int a,String n,String d,String sig,String[] ex) {
                MethodVisitor out = super.visitMethod(a,n,d,sig,ex);
                boolean move = n.equals("move") && d.equals("(IIJ)V");
                boolean travel = n.equals("beforeTravel") && d.equals("(I)Z");
                if (!move && !travel) return out;
                return new MethodVisitor(ASM9, out) {
                    boolean mapEight;
                    @Override public void visitIntInsn(int op, int operand) {
                        super.visitIntInsn(op, operand);
                        mapEight = op == BIPUSH && operand == 8;
                    }
                    @Override public void visitJumpInsn(int op, Label ordinary) {
                        super.visitJumpInsn(op, ordinary);
                        if (mapEight && op == IF_ICMPNE) {
                            // Reuse the existing non-sale-map branch and its stack frame.
                            // Preserve guild movement. beforeSale() still checks the NPC,
                            // detects stalled pets, rejoins and gates the sale itself.
                            mv.visitMethodInsn(INVOKESTATIC,"local/compat/BrandKeyStateSource",
                                               "guildSelected","()Z",false);
                            mv.visitJumpInsn(IFEQ,ordinary);
                            edits[move ? 0 : 1]++;
                        }
                        mapEight = false;
                    }
                };
            }
        },0);
        if (edits[0]!=1 || edits[1]!=3) throw new IllegalStateException("Unexpected map checks");
        Files.write(Path.of(args[1]), writer.toByteArray());
    }
}
