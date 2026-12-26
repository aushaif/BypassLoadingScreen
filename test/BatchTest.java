package checks;

import com.google.common.hash.HashCode;
import dev.aushaif.bls.Session;
import java.net.URI;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.client.resources.server.*;
import net.minecraft.server.packs.DownloadQueue;

/** Runs inside Fabric against the transformed manager, with no network or GPU. */
public final class BatchTest {
    final Queue<Runnable> events = new ArrayDeque<>();
    final List<List<UUID>> reloads = new ArrayList<>();
    final List<UUID> applied = new ArrayList<>();
    final ServerPackManager manager;
    BatchTest() {
        manager = new ServerPackManager((requests, done) -> {
            Map<UUID,Path> paths = new HashMap<>();
            for (UUID id : requests.keySet()) paths.put(id, Path.of(id.toString()));
            events.add(() -> done.accept(new DownloadQueue.BatchResult(paths, Set.of())));
        }, new PackLoadFeedback() {
            public void reportUpdate(UUID id, Update update) {}
            public void reportFinalResult(UUID id, FinalResult result) {
                if (result == FinalResult.APPLIED) applied.add(id);
            }
        }, task -> {
            reloads.add(task.packsToLoad().stream().map(p -> p.id()).toList());
            task.onSuccess();
        }, this::schedule, ServerPackManager.PackPromptStatus.ALLOWED);
    }
    void schedule() { events.add(manager::tick); }
    void drain() {
        for (int i=0; !events.isEmpty(); i++) {
            if (i>50) throw new AssertionError("Repeated wakeup");
            events.remove().run();
        }
    }
    void poll(long advance) {
        ((Session.Batch)manager).bls$poll(System.nanoTime() + advance);
        drain();
    }
    void run(int count) throws Exception {
        List<UUID> expected = new ArrayList<>();
        for (int i=0; i<count; i++) {
            if (i>0) Thread.sleep(150);
            UUID id = UUID.randomUUID();
            expected.add(id);
            manager.pushPack(id, URI.create("https://example.invalid/"+id).toURL(), HashCode.fromString("a".repeat(40)));
            drain(); // each download finishes before the next plugin even makes its request
            poll(500_000_000L);
            if (!reloads.isEmpty() || !applied.isEmpty()) throw new AssertionError("Early activation");
        }
        poll(1_600_000_000L);
        poll(5_000_000_000L);
        if (!reloads.equals(List.of(expected)) || !applied.equals(expected))
            throw new AssertionError("Reloads " + reloads + ", applied " + applied);
        System.out.println("PASS " + count + " separate requests, one ordered reload");
    }
    public static void verify() throws Exception {
        new BatchTest().run(2);
        new BatchTest().run(3);
    }
}
