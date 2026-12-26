import com.google.common.hash.HashCode;
import dev.aushaif.bls.PackState;
import java.net.URI;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.client.resources.server.*;
import net.minecraft.server.packs.DownloadQueue;

/** Real Minecraft manager with a memory-only download callback and counted renderer. */
public class ManagerTest {
    static class Connector extends Thread implements dev.aushaif.bls.Session.Target {
        public String bls$address() { return "example.invalid:25565"; }
    }
    static int reloads, replies, downloads;
    static final UUID id = UUID.randomUUID();
    static final PackState state = new PackState();
    static final Queue<Runnable> queue = new ArrayDeque<>();
    static ServerPackManager manager;
    static void drain() {
        for (int i=0; !queue.isEmpty(); i++) {
            if (i>50) throw new AssertionError("Manager failed to settle");
            queue.remove().run();
        }
    }
    static final UUID disc = UUID.randomUUID();
    static void push(UUID uuid, String hash) throws Exception {
        if (state.request(uuid, hash)) manager.popAll();
        manager.pushPack(uuid, URI.create("https://example.invalid/" + uuid + ".zip").toURL(), HashCode.fromString(hash));
    }
    static void join(String hash) throws Exception { join(hash, null, false); }
    static void join(String hash, String music, boolean reverse) throws Exception {
        var socket = replies % 2 == 0 ? new java.net.InetSocketAddress("127.0.0.1", 25565) : null;
        String key = dev.aushaif.bls.Session.key(new Connector(), socket);
        assert !state.connect(key, false);
        manager.allowServerPacks();
        if (reverse) push(disc, music);
        push(id, hash);
        if (!reverse && music != null) push(disc, music);
        drain();
        assert state.disconnect(true, false);
        manager.resetPromptStatus();
        drain();
    }
    public static void main(String[] args) throws Exception {
        if (!ManagerTest.class.desiredAssertionStatus()) throw new AssertionError("Run with -ea");
        manager = new ServerPackManager((requests, done) -> {
            downloads++;
            var files = new HashMap<UUID,Path>();
            for (var key : requests.keySet()) files.put(key, Path.of(key.toString()));
            queue.add(() -> done.accept(new DownloadQueue.BatchResult(files, Set.of())));
        }, new PackLoadFeedback() {
            public void reportUpdate(UUID key, Update result) {}
            public void reportFinalResult(UUID key, FinalResult result) {
                if (result == FinalResult.APPLIED) replies++;
            }
        }, task -> {
            var files = task.packsToLoad().stream().map(p -> new PackState.FileRef(p.id(),p.path())).toList();
            if (!state.begin(files,false)) {
                reloads++;
                state.success(files);
            }
            task.onSuccess();
        }, () -> queue.add(() -> manager.tick()), ServerPackManager.PackPromptStatus.PENDING);
        join("a".repeat(40));
        join("a".repeat(40));
        assert replies==2 && reloads==1 && downloads==2;
        join("b".repeat(40));
        assert replies==3 && reloads==2;
        for (int i=0; i<10; i++) join("b".repeat(40));
        assert replies==13 && reloads==2;
        String boss = "b".repeat(40), album = "c".repeat(40), update = "d".repeat(40);
        join(boss, album, false);
        assert reloads == 3 && replies == 15;
        for (int i=0; i<5; i++) join(boss, album, false);
        assert reloads == 3 && replies == 25;
        join(boss, update, false);
        assert reloads == 4 && replies == 27;
        join(boss, update, true);
        assert reloads == 5 && replies == 29;
        join(boss);
        assert reloads == 6 && replies == 30;
        state.connect("server:example.invalid:25565", false);
        manager.allowServerPacks();
        push(id, boss);
        drain();
        push(disc, album);
        drain();
        assert reloads == 7 && replies == 33;
        state.remove(disc);
        manager.popPack(disc);
        drain();
        assert reloads == 8 && state.disconnect(true, false);
        System.out.println("Manager passed: " + replies + " successes, " + reloads + " reloads");
    }
}
