import dev.aushaif.bls.UpdateVersion;
import dev.aushaif.bls.PackState;
import java.nio.file.Path;
import java.util.*;
import dev.aushaif.bls.PackState.FileRef;

public class StateTest {
    static final UUID PACK = UUID.randomUUID();
    static final Path FILE = Path.of("cache", "pack");
    static final String HASH = "e".repeat(40);
    static PackState active() {
        var s = new PackState();
        assert !s.connect("server:25565", false);
        s.request(PACK, HASH);
        assert !s.begin(List.of(new FileRef(PACK,FILE)), false);
        s.success(List.of(new FileRef(PACK,FILE)));
        return s;
    }
    static PackState retained() {
        var s = active();
        assert s.disconnect(true, false);
        return s;
    }
    public static void main(String[] args) {
        assert UpdateVersion.older("1.0.0", "1.0.0-build.2");
        assert !UpdateVersion.older("1.0.0-build.2", "1.0.0-build.2");
        assert UpdateVersion.older("1.0.0-build.2", "1.0.0-build.10");
        assert UpdateVersion.older("1.0.1", "1.0.2");
        assert UpdateVersion.older("1.9.9", "1.10.0");
        assert !UpdateVersion.older("1.0.1", "1.0.1");
        assert !UpdateVersion.older("1.0.2", "1.0.1");
        assert !UpdateVersion.older("1.0.1", "2.0.0-beta");
        if (!StateTest.class.desiredAssertionStatus()) throw new AssertionError("Run with -ea");
        var s = retained();
        for (int i=0; i<3; i++) {
            assert !s.connect("server:25565", false);
            s.request(PACK, HASH);
            assert s.begin(List.of(new FileRef(PACK,FILE)), false);
            assert s.disconnect(true, false);
        }
        assert s.connect("other:25565", false);
        assert !s.disconnect(true, false);
        assert retained().connect("server:25565", true);
        assert retained().leave();
        assert retained().request(UUID.randomUUID(), HASH);
        assert !active().disconnect(false, false);
        assert !active().disconnect(true, true);
        s = retained();
        s.request(PACK, "b".repeat(40));
        assert !s.begin(List.of(new FileRef(PACK,FILE)), false);
        assert !s.disconnect(true, false);
        s = retained();
        s.request(PACK, HASH);
        assert !s.begin(List.of(new FileRef(PACK,Path.of("changed"))), false);
        s = retained();
        s.clear();
        assert !s.disconnect(true, false);
        s = active();
        s.request(PACK, "");
        assert !s.begin(List.of(new FileRef(PACK,FILE)), false);
        s.success(List.of(new FileRef(PACK,FILE)));
        assert !s.disconnect(true, false);
        var music = UUID.randomUUID();
        var both = List.of(new FileRef(PACK,FILE), new FileRef(music,Path.of("songs")));
        s = active();
        s.request(music, null);
        assert !s.begin(both, false);
        s.success(both);
        assert !s.disconnect(true, false);
        s = active();
        s.request(music, HASH);
        assert !s.begin(both, false);
        s.success(both);
        assert s.disconnect(true, false);
        assert s.connect("server:25565", true);
        assert !s.disconnect(true, false);
        s = active();
        s.request(music, HASH);
        assert !s.begin(both, false);
        s.clear();
        s.success(both);
        assert !s.disconnect(true, false);
        System.out.println("PackState tests passed");
    }
}
