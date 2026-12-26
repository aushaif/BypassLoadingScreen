package dev.aushaif.bls;

import java.nio.file.Path;
import java.util.*;

/** One server's ordered, successfully applied stack. Never stores approval or URLs. */
public final class PackState {
    public record FileRef(UUID uuid, Path file) {}
    private record Entry(FileRef ref, String hash) {}
    private String endpoint;
    private final Map<UUID, String> hashes = new HashMap<>();
    private final Set<UUID> outstanding = new HashSet<>();
    private List<Entry> loaded = List.of();
    private List<Entry> loading;
    private boolean retained;

    public boolean connect(String address, boolean denied) {
        boolean unload = false;
        if (denied || address == null || !address.equals(endpoint)) unload = leave();
        if (!denied) endpoint = address;
        return unload;
    }

    public boolean leave() {
        boolean unload = retained;
        clear();
        endpoint = null;
        return unload;
    }

    public void clear() {
        retained = false;
        loaded = List.of();
        loading = null;
        hashes.clear();
        outstanding.clear();
    }

    public void remove(UUID uuid) {
        hashes.remove(uuid);
        outstanding.remove(uuid);
        if (loaded.stream().anyMatch(e -> e.ref().uuid().equals(uuid))) {
            loaded = List.of();
            retained = false;
        }
    }

    // Rebuild the manager's selection from this connection's pushes. Otherwise a
    // plugin removed from the server could leave an old pack in the new stack.
    public boolean request(UUID uuid, String hash) {
        boolean reset = retained && (loaded.size() != 1 || !loaded.getFirst().ref().uuid().equals(uuid));
        if (retained) hashes.clear();
        retained = false;
        hashes.put(uuid, hash == null ? "" : hash.toLowerCase(Locale.ROOT));
        outstanding.add(uuid);
        return reset;
    }

    public boolean disconnect(boolean enabled, boolean busy) {
        if (!enabled || busy || endpoint == null || loaded.isEmpty() || loading != null || !outstanding.isEmpty()) {
            leave();
            return false;
        }
        retained = true;
        return true;
    }

    public boolean begin(List<FileRef> files, boolean busy) {
        var next = new ArrayList<Entry>();
        var seen = new HashSet<UUID>();
        boolean valid = endpoint != null && !files.isEmpty();
        for (var ref : files) {
            String hash = hashes.get(ref.uuid());
            if (ref.file() == null || hash == null || !hash.matches("[a-f0-9]{40}") || !seen.add(ref.uuid()))
                valid = false;
            next.add(new Entry(ref, hash));
            outstanding.remove(ref.uuid());
        }
        boolean reuse = valid && !busy && loading == null && loaded.equals(next);
        retained = false;
        if (!reuse) {
            loaded = List.of();
            loading = valid ? List.copyOf(next) : List.of();
        }
        return reuse;
    }

    public void success(List<FileRef> files) {
        if (loading != null && loading.stream().map(Entry::ref).toList().equals(files))
            loaded = loading;
        else loaded = List.of();
        loading = null;
    }
}
