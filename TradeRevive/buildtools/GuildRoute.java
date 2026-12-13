import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.objectweb.asm.*;

/** Build the standalone, manual-loading V3 candidate from the approved class.
 * Does not open or modify Runtime.dat. */
public final class GuildRoute implements Opcodes {
    static final String V3 = "mod/ModAutoTradeV3";
    static final String RESET = "lIIi1iii1l1l1I11I";
    static void mark(MethodVisitor m, Label l) {
        m.visitLabel(l);
        m.visitFrame(F_SAME,0,null,0,null);
    }
    static void call(MethodVisitor m, String name, String desc) {
        m.visitMethodInsn(INVOKESTATIC,V3,name,desc,false);
    }
    static void route(MethodVisitor m) {
        Label normal=new Label(), hold=new Label(), map=new Label(), npc=new Label(), flush=new Label();
        m.visitMethodInsn(INVOKESTATIC,"local/compat/TradeSupport","guildStep","()I",false);
        Label loaded=new Label(), travel=new Label(), waiting=new Label();
        Label recover=new Label(), sale=new Label();
        m.visitTableSwitchInsn(-1,7,hold,normal,hold,map,npc,loaded,travel,waiting,recover,sale);
        mark(m,sale);
        m.visitIntInsn(BIPUSH,8);
        m.visitMethodInsn(INVOKESTATIC,"local/compat/BrandKeyStateSource","takeSaleTarget","()[I",false);
        m.visitInsn(DUP);
        m.visitInsn(ICONST_0);
        m.visitInsn(IALOAD);
        m.visitInsn(SWAP);
        m.visitInsn(ICONST_1);
        m.visitInsn(IALOAD);
        call(m,"IIlIiIliiiillIi1lilii1lill1I","(III)V");
        m.visitJumpInsn(GOTO,flush);
        mark(m,recover);
        m.visitMethodInsn(INVOKESTATIC,"local/compat/BrandKeyStateSource","guildReturnMap","()I",false);
        call(m,"IliIl1i11Ilii1li1II1iIl","(I)V");
        m.visitJumpInsn(GOTO,flush);
        mark(m,waiting);
        m.visitInsn(RETURN);
        mark(m,loaded);
        m.visitLdcInsn("Buôn bang: dắt Voi Vàng");
        call(m,"IliIl1i11Ilii1li1II1iIl","(Ljava/lang/String;)V");
        m.visitInsn(RETURN);
        mark(m,travel);
        m.visitMethodInsn(INVOKESTATIC,"local/compat/TradeSupport","guildMap","()I",false);
        call(m,"lIlI11lIIl1ll1II1IIill","(I)V");
        m.visitJumpInsn(GOTO,flush);
        mark(m,hold);
        call(m,"llIIilIiiiIl1lII11","()V");
        m.visitInsn(RETURN);
        mark(m,map);
        m.visitIntInsn(BIPUSH,7);
        m.visitIntInsn(BIPUSH,52);
        call(m,"l1lli1lIliIiiiIliIilII","(II)V");
        m.visitJumpInsn(GOTO,flush);
        mark(m,npc);
        m.visitMethodInsn(INVOKESTATIC,"mod/ModAutoMove","lIlI11lIIl1ll1II1IIill","()V",false);
        m.visitIntInsn(BIPUSH,7);
        m.visitIntInsn(SIPUSH,336);
        m.visitIntInsn(SIPUSH,432);
        call(m,"IIlIiIliiiillIi1lilii1lill1I","(III)V");
        mark(m,flush);
        call(m,"Il111il1li1l1liII","()V");
        m.visitInsn(RETURN);
        mark(m,normal);
    }
    public static void main(String[] args) throws Exception {
        byte[] bytes=Files.readAllBytes(Paths.get(args[0]));
        String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        if (!hash.equals("8825c16a9cbfd24dd8284506767e5f305907df80d36997e18179d0c2c28055f8"))
            throw new IllegalArgumentException("Unknown V3 version");
        ClassReader r=new ClassReader(bytes);
        ClassWriter w=new ClassWriter(r,ClassWriter.COMPUTE_MAXS);
        int[] edits={0,0,0,0};
        r.accept(new ClassVisitor(ASM9,w) {
            public MethodVisitor visitMethod(int a,String n,String d,String s,String[] e) {
                MethodVisitor out=super.visitMethod(a,n,d,s,e);
                if (n.equals("i1I1lil1ilil111l1i11l1I1IlIi") && d.equals("()Ljava/lang/String;")) {
                    return new MethodVisitor(ASM9,out) {
                        public void visitCode() {
                            super.visitCode();
                            Label normal=new Label();
                            mv.visitMethodInsn(INVOKESTATIC,"local/compat/BrandKeyStateSource","guildSelected","()Z",false);
                            mv.visitJumpInsn(IFEQ,normal);
                            mv.visitLdcInsn("Buôn bang");
                            mv.visitInsn(ARETURN);
                            mark(mv,normal);
                            edits[1]++;
                        }
                    };
                }
                if (!n.equals("l1iIiilIIII1I1llilI11Ili") || !d.equals("()V")) return out;
                return new MethodVisitor(ASM9,out) {
                    @Override public void visitFieldInsn(int op,String owner,String name,String desc) {
                        super.visitFieldInsn(op,owner,name,desc);
                        // V3 tests !farmRevive before its own item timer and dispatch.
                        // Extend only that predicate. Keep the death and travel cleanup.
                        if (op==GETSTATIC && "mod/ModAutoFarm".equals(owner)
                                && "i1l1IIll111IIi1iI111lil1i1".equals(name) && "Z".equals(desc)) {
                            mv.visitMethodInsn(INVOKESTATIC,"local/compat/BrandKeyStateSource",
                                "v3GemSelected","()Z",false);
                            mv.visitInsn(IOR);
                            edits[2]++;
                        }
                    }
                    @Override public void visitMethodInsn(int op,String owner,String name,String desc,boolean itf) {
                        if (op==INVOKESTATIC && "mod/IlII11l1IIi1iI".equals(owner)
                                && "IIlIiIliiiillIi1lilii1lill1I".equals(name)
                                && "(Ljava/lang/String;I[I)Z".equals(desc)) {
                            if (edits[2]!=1) throw new IllegalStateException("Missing V3 item gate");
                            edits[3]++;
                        }
                        super.visitMethodInsn(op,owner,name,desc,itf);
                        // First reset is in the unavailable-action path. Only
                        // the second runs after V3 has acquired the scheduler.
                        if (op==INVOKESTATIC && V3.equals(owner) && RESET.equals(name)
                                && desc.equals("()V") && ++edits[0]==2) route(mv);
                    }
                };
            }
        },0);
        if (edits[0]!=2 || edits[1]!=1 || edits[2]!=1 || edits[3]!=1) throw new IllegalStateException(java.util.Arrays.toString(edits));
        Files.write(Paths.get(args[1]),w.toByteArray());
    }
}
