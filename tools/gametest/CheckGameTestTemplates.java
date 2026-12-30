import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarFile;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

/** Inspect the shipped annotations without initializing test classes or starting a game. */
public final class CheckGameTestTemplates {
    private static final String HOLDER = "Lnet/neoforged/neoforge/gametest/GameTestHolder;";
    private static final String PREFIX = "Lnet/neoforged/neoforge/gametest/PrefixGameTestTemplate;";
    private static final String TEST = "Lnet/minecraft/gametest/framework/GameTest;";

    private static AnnotationNode annotation(List<AnnotationNode> annotations, String type) {
        if (annotations != null)
            for (var a : annotations) if (type.equals(a.desc)) return a;
        return null;
    }

    private static Object value(AnnotationNode a, String key, Object fallback) {
        if (a != null && a.values != null)
            for (int i = 0; i < a.values.size(); i += 2)
                if (key.equals(a.values.get(i))) return a.values.get(i + 1);
        return fallback;
    }

    public static void main(String[] args) throws IOException {
        Map<String, String> templates = new TreeMap<>();
        int tests = 0;
        try (var jar = new JarFile(args[0])) {
            for (var entry : jar.stream().filter(e -> e.getName().endsWith(".class")).toList()) {
                var type = new ClassNode();
                try (var in = jar.getInputStream(entry)) {
                    new ClassReader(in).accept(type, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                }
                var holder = annotation(type.visibleAnnotations, HOLDER);
                var prefix = value(annotation(type.visibleAnnotations, PREFIX), "value", true);
                for (var method : type.methods) {
                    var test = annotation(method.visibleAnnotations, TEST);
                    if (test == null) continue;
                    String owner = type.name + "." + method.name;
                    String name = (String) value(test, "template", "");
                    if (name.isBlank()) throw new IOException(owner + " must specify @GameTest(template = ...)");
                    String namespace = (String) value(test, "templateNamespace", "");
                    if (namespace.isEmpty()) namespace = (String) value(holder, "value", "minecraft");
                    if ((boolean) value(annotation(method.visibleAnnotations, PREFIX), "value", prefix)) {
                        String simple = type.name.substring(Math.max(type.name.lastIndexOf('/'), type.name.lastIndexOf('$')) + 1);
                        name = simple.toLowerCase(Locale.ROOT) + "." + name;
                    }
                    templates.putIfAbsent("data/" + namespace + "/structure/" + name + ".nbt", owner);
                    tests++;
                }
            }
            if (tests == 0) throw new IOException("No @GameTest methods found in " + args[0]);
            for (var template : templates.entrySet()) {
                String path = template.getKey();
                var entry = jar.getJarEntry(path);
                if (entry == null) throw new IOException(template.getValue() + " requires missing " + path);
                try (var in = jar.getInputStream(entry)) {
                    var root = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
                    var size = root.getList("size", Tag.TAG_INT);
                    if (size.size() != 3 || size.getInt(0) <= 0 || size.getInt(1) <= 0 || size.getInt(2) <= 0)
                        throw new IOException("Expected three positive integers in size, got " + root.get("size"));
                    if (root.getList("palette", Tag.TAG_COMPOUND).isEmpty() && root.getList("palettes", Tag.TAG_LIST).isEmpty())
                        throw new IOException("Missing structure palette");
                    for (String key : List.of("blocks", "entities")) {
                        if (!root.contains(key, Tag.TAG_LIST) || !root.get(key).equals(root.getList(key, Tag.TAG_COMPOUND)))
                            throw new IOException("Expected a list of compounds for " + key);
                    }
                } catch (IOException | RuntimeException e) {
                    throw new IOException("Invalid " + path + " used by " + template.getValue(), e);
                }
            }
        }
        System.out.println("Verified " + tests + " GameTests against " + templates.size() + " packaged structures");
    }
}
