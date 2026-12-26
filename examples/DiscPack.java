package dev.aushaif.discs;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

/** Optional Paper helper. Use one stable, globally unique ID per logical pack. */
public final class DiscPack {
    private static final UUID ID = UUID.fromString("82ce9f16-ee45-4a5d-8c0f-9927c04a27dc");
    private final String url;
    private final byte[] hash;

    // Build once off the server thread after the final ZIP is published.
    public DiscPack(Path zip, URI directUrl) throws IOException {
        if (directUrl.getHost() == null || !("https".equalsIgnoreCase(directUrl.getScheme())
                || "http".equalsIgnoreCase(directUrl.getScheme())))
            throw new IllegalArgumentException("Expected a public HTTP(S) download URL");
        url = directUrl.toASCIIString();
        try (var in = Files.newInputStream(zip)) {
            var digest = MessageDigest.getInstance("SHA-1");
            byte[] buffer = new byte[65536];
            for (int n; (n = in.read(buffer)) != -1;) digest.update(buffer, 0, n);
            hash = digest.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // Call on the server thread after the player chooses the download option.
    public void offer(Player player) {
        player.addResourcePack(ID, url, hash.clone(), "Load custom music disc sounds?", false);
    }

    public static boolean owns(PlayerResourcePackStatusEvent event) {
        return ID.equals(event.getID());
    }

    public static void remove(Player player) {
        player.removeResourcePack(ID);
    }
}
