package dev.aushaif.bls.agent;

import java.lang.instrument.*;
import java.security.ProtectionDomain;
import java.util.*;
import dev.aushaif.bls.internal.asm.*;
import dev.aushaif.bls.internal.asm.commons.*;
import dev.aushaif.bls.internal.asm.tree.*;
import static dev.aushaif.bls.internal.asm.Opcodes.*;

/** Install the existing BLS handlers on a standard release or OptiFine launch. */
public final class Agent implements ClassFileTransformer {
    private static final String ROOT = "dev/aushaif/bls/";
    private static final String CANCEL = ROOT + "Cancel";
    private final Map<String,String> targets = new HashMap<>();
    private final Set<ClassLoader> loaders = new HashSet<>();

    public static void premain(String args, Instrumentation instrumentation) {
        if (System.getProperty("sun.java.command", "").contains("fabricmc")) return;
        try (var game = ClassLoader.getSystemResourceAsStream("version.json");
             var expected = Agent.class.getResourceAsStream("/bls-protocol.txt")) {
            if (game == null || expected == null) return;
            String protocol = new String(expected.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            String info = new String(game.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            if (!java.util.regex.Pattern.compile("\"protocol_version\"\\s*:\\s*" + protocol + "\\b").matcher(info).find()) {
                System.err.println("[BLS] Please select the matching Minecraft build.");
                return;
            }
        } catch (java.io.IOException error) {
            System.err.println("[BLS] Cannot read game version: " + error);
            return;
        }
        System.setProperty("bls.standalone", "true");
        instrumentation.addTransformer(new Agent());
    }

    private final Properties names = new Properties();

    private Agent() {
        try (var in = Agent.class.getResourceAsStream("/bls-legacy.properties")) {
            if (in != null) names.load(in);
        } catch (java.io.IOException ex) {
            throw new IllegalStateException(ex);
        }
        target("425", "client/gui/screens/LoadingOverlay", "Bar");
        target("309", "client/KeyboardHandler", "Input");
        target("312", "client/MouseHandler", "Input");
        target("310", "client/Minecraft", "Client");
        target("1066", "client/resources/server/DownloadedPackSource", "Packs");
        target("1066$3", "client/resources/server/DownloadedPackSource$3", "DownloadToast");
        target("9044", "client/resources/server/ServerPackManager", "Batch");
        target("412$1", "client/gui/screens/ConnectScreen$1", "Join");
        target("8673", "client/multiplayer/ClientCommonPacketListenerImpl", "Hello");
    }

    private void target(String id, String path, String hook) {
        targets.put(names.getProperty("net/minecraft/class_" + id, "net/minecraft/" + path), hook);
    }

    private Remapper mapping(String template, String target) {
        return new Remapper(ASM9) {
            public String map(String name) {
                if (name.equals(template)) return target;
                if (name.equals("org/spongepowered/asm/mixin/injection/callback/CallbackInfo")) return CANCEL;
                return names.getProperty(name, name);
            }
            public String mapMethodName(String owner, String name, String descriptor) {
                return names.getProperty(name, name);
            }
            public String mapFieldName(String owner, String name, String descriptor) {
                return names.getProperty(name, name);
            }
        };
    }

    @Override public byte[] transform(ClassLoader loader, String name, Class<?> type,
                                     ProtectionDomain domain, byte[] bytes) {
        if (name == null) return null;
        if (!names.isEmpty() && name.equals(ROOT + "Options")) {
            var out = new ClassWriter(0);
            new ClassReader(bytes).accept(new ClassRemapper(out, mapping("", "")), 0);
            return out.toByteArray();
        }
        String hook = targets.get(name);
        if (hook == null) return null;
        try {
            if (loader.getClass().getName().equals("net.minecraft.launchwrapper.LaunchClassLoader")) {
                synchronized (loaders) {
                    if (loaders.add(loader)) loader.getClass().getMethod("addURL", java.net.URL.class)
                            .invoke(loader, Agent.class.getProtectionDomain().getCodeSource().getLocation());
                }
            }
            byte[] result = weave(bytes, hook);
            System.out.println("[BLS] Applied " + hook + " to " + name);
            return result;
        } catch (Exception | LinkageError failure) {
            System.err.println("[BLS] Could not apply " + hook + ": " + failure);
            return null;
        }
    }

    private byte[] weave(byte[] bytes, String hook) throws Exception {
        ClassNode game = new ClassNode();
        new ClassReader(bytes).accept(game, 0);
        String template = ROOT + "mixin/" + hook;
        ClassNode mix = new ClassNode();
        try (var in = Agent.class.getResourceAsStream("/" + template + ".class")) {
            var remap = mapping(template, game.name);
            new ClassReader(in).accept(new ClassRemapper(mix, remap), 0);
        }
        game.interfaces.addAll(mix.interfaces);
        for (var field : mix.fields) {
            if (field.name.startsWith("bls$") || field.name.equals("BLS_PRESENT")) {
                field.visibleAnnotations = field.invisibleAnnotations = null;
                game.fields.add(field);
            }
        }
        var original = List.copyOf(game.methods);
        for (var handler : mix.methods) {
            if (handler.name.equals("<clinit>") || handler.name.equals("<init>")) {
                if (hook.equals("Hello") && handler.name.equals("<clinit>")) {
                    var init = original.stream().filter(m -> m.name.equals("<clinit>")).findFirst();
                    if (init.isEmpty()) game.methods.add(handler);
                    else {
                        handler.instructions.remove(handler.instructions.getLast());
                        init.get().instructions.insert(handler.instructions);
                    }
                }
                continue;
            }
            if (!handler.name.startsWith("bls$")) continue;
            if (handler.visibleAnnotations != null) for (var annotation : handler.visibleAnnotations) {
                if (!annotation.desc.endsWith("/Inject;")) continue;
                int index = annotation.values.indexOf("method");
                var names = (List<?>)annotation.values.get(index + 1);
                for (Object key : names) {
                    String selector = this.names.getProperty("selector." + key.toString().split("[(]")[0], key.toString());
                    var target = original.stream().filter(m -> selector.equals(m.name)
                            || selector.equals(m.name + m.desc)).findFirst().orElseThrow(
                                    () -> new IllegalStateException("Missing method " + selector));
                    inject(game.name, target, handler);
                }
            }
            handler.visibleAnnotations = handler.invisibleAnnotations = null;
            game.methods.add(handler);
        }
        for (var method : original) {
            if (hook.equals("Packs") && method.name.equals("<init>")) {
                for (var ins : method.instructions.toArray()) if (ins.getOpcode() == RETURN) {
                    var code = new MethodNode();
                    code.visitVarInsn(ALOAD, 0);
                    code.visitTypeInsn(NEW, ROOT + "PackState");
                    code.visitInsn(DUP);
                    code.visitMethodInsn(INVOKESPECIAL, ROOT + "PackState", "<init>", "()V", false);
                    code.visitFieldInsn(PUTFIELD, game.name, "bls$state", "L" + ROOT + "PackState;");
                    method.instructions.insertBefore(ins, code.instructions);
                }
            }
            if (hook.equals("Packs") && method.name.equals(names.getProperty("method_55541", "cleanupAfterDisconnect")) && method.desc.equals("()V")) {
                for (var ins : method.instructions.toArray()) if (ins instanceof MethodInsnNode call
                        && call.name.equals(names.getProperty("method_55552", "popAll")) && call.owner.equals(names.getProperty("net/minecraft/class_9044", "net/minecraft/client/resources/server/ServerPackManager")) && call.desc.equals("()V")) {
                    var code = new MethodNode();
                    code.visitVarInsn(ALOAD, 0);
                    code.visitInsn(SWAP);
                    code.visitMethodInsn(INVOKESPECIAL, game.name,"bls$disconnect","(L"+call.owner+";)V",false);
                    method.instructions.insertBefore(ins, code.instructions);
                    method.instructions.remove(ins);
                }
            }
            if (hook.equals("Input") || hook.equals("Client") && method.name.equals(names.getProperty("method_1574", "tick")) && method.desc.equals("()V")) {
                int reads = 0;
                String overlay = "L" + names.getProperty("net/minecraft/class_4071", "net/minecraft/client/gui/screens/Overlay") + ";";
                for (var ins : method.instructions.toArray()) {
                    boolean match = ins instanceof MethodInsnNode call && call.desc.equals("()" + overlay)
                            && (call.name.equals("overlay") || call.name.equals(names.getProperty("method_18506", "getOverlay")));
                    if (ins instanceof FieldInsnNode f && f.getOpcode() == GETFIELD &&
                            f.name.equals(names.getProperty("field_18175", "overlay")) && f.desc.equals(overlay) && ++reads == 3) match = true;
                    if (match) method.instructions.insert(ins, new MethodInsnNode(INVOKESTATIC,
                            ROOT+"Options", "input", "("+overlay+")"+overlay, false));
                }
            }
        }
        ClassWriter out = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        game.accept(out);
        return out.toByteArray();
    }

    private static void inject(String owner, MethodNode target, MethodNode handler) {
        if (!target.desc.endsWith(")V")) throw new IllegalStateException(target.name);
        var code = new MethodNode();
        int slot = Type.getArgumentsAndReturnSizes(target.desc) >> 2;
        code.visitTypeInsn(NEW, CANCEL);
        code.visitInsn(DUP);
        code.visitMethodInsn(INVOKESPECIAL, CANCEL, "<init>", "()V", false);
        code.visitVarInsn(ASTORE, slot);
        code.visitVarInsn(ALOAD, 0);
        var args = Type.getArgumentTypes(handler.desc);
        int local = 1;
        for (int i = 0; i < args.length - 1; i++) {
            code.visitVarInsn(args[i].getOpcode(ILOAD), local);
            local += args[i].getSize();
        }
        code.visitVarInsn(ALOAD, slot);
        code.visitMethodInsn(INVOKESPECIAL, owner, handler.name, handler.desc, false);
        code.visitVarInsn(ALOAD, slot);
        code.visitFieldInsn(GETFIELD, CANCEL, "cancelled", "Z");
        Label proceed = new Label();
        code.visitJumpInsn(IFEQ, proceed);
        code.visitInsn(RETURN);
        code.visitLabel(proceed);
        code.visitFrame(F_SAME, 0, null, 0, null);
        target.instructions.insert(code.instructions);
    }
}
