import java.nio.file.*;
import java.util.jar.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;

// Keep the agent's ASM independent of libraries provided by game launchers.
class Relocate {
    public static void main(String[] args) throws Exception {
        var remap = new Remapper(Opcodes.ASM9) {
            public String map(String name) {
                return name.replace("org/objectweb/asm/", "dev/aushaif/bls/internal/asm/");
            }
        };
        for (String path : args) {
            try (var jar = new JarFile(path)) {
                for (var entry : jar.stream().toList()) {
                    String name = entry.getName();
                    if (!name.endsWith(".class") || name.equals("module-info.class")) continue;
                    var out = new ClassWriter(0);
                    new ClassReader(jar.getInputStream(entry)).accept(new ClassRemapper(out, remap), 0);
                    Path file = Path.of(remap.map(name));
                    Files.createDirectories(file.getParent());
                    Files.write(file, out.toByteArray());
                }
            }
        }
    }
}
