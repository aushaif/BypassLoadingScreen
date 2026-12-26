package checks;
import java.util.Arrays;
public class Standalone {
    public static void main(String[] args) throws Exception {
        ClassLoader loader = Standalone.class.getClassLoader();
        if (args.length > 0) {
            var wrapper = Class.forName("net.minecraft.launchwrapper.LaunchClassLoader");
            var urls = Arrays.stream(System.getProperty("java.class.path").split(java.io.File.pathSeparator))
                .map(p -> { try { return new java.io.File(p).toURI().toURL(); } catch(Exception e) { throw new RuntimeException(e); } })
                .toArray(java.net.URL[]::new);
            loader = (ClassLoader)wrapper.getConstructor(java.net.URL[].class).newInstance((Object)urls);
            wrapper.getMethod("addClassLoaderExclusion", String.class).invoke(loader, "optifine.");
            wrapper.getMethod("registerTransformer", String.class).invoke(loader, "optifine.OptiFineClassTransformer");
            if (((java.util.List<?>)wrapper.getMethod("getTransformers").invoke(loader)).isEmpty()) throw new AssertionError();
        }
        boolean legacy = Boolean.getBoolean("legacy");
        String[] targets = legacy ? new String[]{"gfj","grr","gfi","gfk","ioq","iom","iom$3","hia","grb$1"} : new String[]{"Minecraft","gui.screens.LoadingOverlay","KeyboardHandler","MouseHandler",
                "resources.server.ServerPackManager","resources.server.DownloadedPackSource","resources.server.DownloadedPackSource$3",
                "multiplayer.ClientCommonPacketListenerImpl","gui.screens.ConnectScreen$1"};
        for (String target : targets) {
            var type = Class.forName(legacy ? target : "net.minecraft.client."+target,false,loader);
            if (Arrays.stream(type.getDeclaredMethods()).noneMatch(m -> m.getName().startsWith("bls$"))) throw new AssertionError(target);
        }
        Class.forName("dev.aushaif.bls.Options",true,loader);
        if (!legacy) Class.forName("checks.BatchTest", true, loader).getMethod("verify").invoke(null);
        System.out.println("BLS verified");
        System.exit(0);
    }
}
