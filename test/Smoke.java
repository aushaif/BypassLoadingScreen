import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.launch.knot.Knot;

public class Smoke {
    public static void main(String[] args) throws Exception {
        ClassLoader cl = new Knot(EnvType.CLIENT).init(new String[]{"--gameDir","."});
        for (String name : args) {
            Class<?> type = Class.forName(name, false, cl);
            if (java.util.Arrays.stream(type.getDeclaredMethods()).noneMatch(m -> m.getName().contains("bls$")))
                throw new AssertionError("Mixin missing on " + name);
            if (name.endsWith(".LoadingOverlay") || name.endsWith(".class_425")) {
                Class<?> hook = Class.forName("dev.aushaif.bls.Options$Compact", false, cl);
                if (!hook.isAssignableFrom(type)) throw new AssertionError("Missing overlay input hook");
                type.getMethod("bls$compact");
            }
            System.out.println("PASS " + name);
        }
        if (args[0].endsWith("ServerPackManager"))
            Class.forName("checks.BatchTest", true, cl).getMethod("verify").invoke(null);
        System.exit(0);
    }
}
