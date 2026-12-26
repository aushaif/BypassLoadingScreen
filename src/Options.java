package dev.aushaif.bls;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Overlay;

public final class Options {
    public static final boolean KEEP, HIDE_DOWNLOAD;
    private static final boolean BAR;
    public static final int WINDOW_MS;
    static {
        var loader = Boolean.getBoolean("bls.standalone") ? null : FabricLoader.getInstance();
        var file = (loader == null ? java.nio.file.Path.of("config") : loader.getConfigDir()).resolve("bypassloadingscreen.properties");
        var settings = new Properties();
        settings.setProperty("retainServerPack", "true");
        settings.setProperty("hideDownloadToast", "true");
        settings.setProperty("batchWindowMillis", "1500");
        settings.setProperty("compactReload", "true");
        try {
            if (Files.exists(file)) {
                try (var in = Files.newInputStream(file)) { settings.load(in); }
            } else {
                Files.createDirectories(file.getParent());
                try (var out = Files.newOutputStream(file)) {
                    settings.store(out, "BypassLoadingScreen - restart Minecraft after changes");
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("[BypassLoadingScreen] Settings error: " + e);
        }
        HIDE_DOWNLOAD = Boolean.parseBoolean(settings.getProperty("hideDownloadToast", "true"));
        int window = 1500;
        try {
            window = Math.clamp(Integer.parseInt(settings.getProperty("batchWindowMillis").trim()), 0, 4000);
        } catch (NumberFormatException ignored) {
            System.err.println("[BLS] Invalid batchWindowMillis, using 1500");
        }
        WINDOW_MS = window;
        KEEP = Boolean.parseBoolean(settings.getProperty("retainServerPack"));
        BAR = Boolean.parseBoolean(settings.getProperty("compactReload")) && (loader == null || !loader.isModLoaded("rrls"));
    }

    public interface Compact {
        boolean bls$compact();
    }

    public static boolean compact(boolean normalReload) {
        Minecraft mc = Minecraft.getInstance();
        return BAR && normalReload && (mc.level != null || mc.gui.screen() != null);
    }

    public static Overlay input(Overlay current) {
        return current instanceof Compact bar && bar.bls$compact() ? null : current;
    }
}
