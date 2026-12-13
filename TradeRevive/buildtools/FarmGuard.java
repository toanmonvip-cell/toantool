import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.objectweb.asm.*;

/** Build-time only. Preserve the native reset path and every other method.
 * Input is the exact V7.20 Farm class, never an installed client directory.
 */
public final class FarmGuard implements Opcodes {
    public static void main(String[] args) throws Exception {
        byte[] input = Files.readAllBytes(Path.of(args[0]));
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input));
        if (!"e28b5c626cbdaa9536753f8be4cbfcae3afe619515d67297a1527a1f93f71235".equals(hash))
            throw new IllegalArgumentException("Unsupported ModAutoFarm");
        ClassReader reader = new ClassReader(input);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        int[] edits = {0};
        reader.accept(new ClassVisitor(ASM9, writer) {
            @Override public MethodVisitor visitMethod(int access, String name, String desc,
                    String signature, String[] exceptions) {
                MethodVisitor mv = super.visitMethod(access, name, desc, signature, exceptions);
                if (!"iIl11ii1ilIilIliI1i".equals(name) || !"()V".equals(desc)) return mv;
                return new MethodVisitor(ASM9, mv) {
                    @Override public void visitMethodInsn(int op, String owner, String method,
                            String descriptor, boolean itf) {
                        super.visitMethodInsn(op, owner, method, descriptor, itf);
                        if (op == INVOKESTATIC && "mod/iIilli1lI1II1lii1ll1IliI".equals(owner)
                                && "l1lli1lIliIiiiIliIilII".equals(method) && "()Z".equals(descriptor)) {
                            // Original predicate || hold. Same stack shape at original branch.
                            super.visitMethodInsn(INVOKESTATIC, "local/compat/TradeSupport",
                                "holdItemRevive", "()Z", false);
                            super.visitInsn(IOR);
                            edits[0]++;
                        }
                    }
                };
            }
        }, 0);
        if (edits[0] != 1) throw new IllegalStateException("Expected one Farm reset predicate");
        Files.write(Path.of(args[1]), writer.toByteArray(), StandardOpenOption.CREATE_NEW);
    }
}
