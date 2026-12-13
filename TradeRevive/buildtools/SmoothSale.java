import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.objectweb.asm.*;

/** Only alter the intermediate pause in TradeEscort.move for the verified V7.20 build. */
public final class SmoothSale implements Opcodes {
    public static void main(String[] args) throws Exception {
        byte[] bytes = Files.readAllBytes(Path.of(args[0]));
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        if (!sha.equals("8f86d7ddba5f1f4afd8045556e34e743c171d2b8b26e4821bca1378e56cef6fa"))
            throw new IllegalArgumentException("Unknown TradeEscort");
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        String owner = reader.getClassName();
        int[] edits = new int[2];
        reader.accept(new ClassVisitor(ASM9, writer) {
            public MethodVisitor visitMethod(int a,String n,String d,String sig,String[] ex) {
                MethodVisitor out = super.visitMethod(a,n,d,sig,ex);
                if (!n.equals("move") || !d.equals("(IIJ)V")) return out;
                return new MethodVisitor(ASM9, out) {
                    final Label resume = new Label();
                    Label reset;
                    boolean timer;
                    int reads;
                    public void visitFieldInsn(int op,String c,String f,String type) {
                        if (op == GETSTATIC && c.equals(owner) && f.equals("shortWaitAt") && ++reads == 1) {
                            // Inside the map 8 branch after reaching the previous waypoint.
                            // Keep the original wait on rejoin, near the goal or if already waiting.
                            Label wait = new Label();
                            mv.visitFieldInsn(GETSTATIC,owner,"stage","I");
                            mv.visitInsn(ICONST_1);
                            mv.visitJumpInsn(IF_ICMPNE,wait);
                            mv.visitFieldInsn(GETSTATIC,owner,"shortWaitAt","J");
                            mv.visitInsn(LCONST_0);
                            mv.visitInsn(LCMP);
                            mv.visitJumpInsn(IFNE,wait);
                            // Slots 5/6 are the live player coordinates, 0/1 the sale goal.
                            for (int slot : new int[]{5,6,0,1}) mv.visitVarInsn(ILOAD,slot);
                            mv.visitMethodInsn(INVOKESTATIC,owner,"distance","(IIII)I",false);
                            mv.visitIntInsn(BIPUSH,48);
                            mv.visitJumpInsn(IF_ICMPGT,resume);
                            mv.visitLabel(wait);
                            mv.visitFrame(F_SAME,0,null,0,null);
                            edits[0]++;
                        }
                        super.visitFieldInsn(op,c,f,type);
                    }
                    public void visitLdcInsn(Object value) {
                        if (Long.valueOf(400).equals(value)) timer = true;
                        super.visitLdcInsn(value);
                    }
                    public void visitJumpInsn(int op,Label label) {
                        if (timer && op == IFGE) { reset = label; timer = false; }
                        super.visitJumpInsn(op,label);
                    }
                    public void visitLabel(Label label) {
                        if (label == reset) {
                            // Use the native waypoint reset and pathfinding, including no-path stops.
                            mv.visitLabel(resume);
                            edits[1]++;
                        }
                        super.visitLabel(label);
                    }
                };
            }
        },0);
        if (edits[0]!=1 || edits[1]!=1) throw new IllegalStateException("Unexpected move structure");
        Files.write(Path.of(args[1]), writer.toByteArray());
    }
}
