import java.io.IOException;
import java.util.*;
import org.objectweb.asm.ClassReader;

/** Classify against class files without defining or initializing entity types. */
final class Living {
    private static boolean check(String type, Map<String,Boolean> answers) throws IOException {
        Boolean existing = answers.get(type);
        if (existing != null) return existing;
        try (var input = ClassLoader.getSystemResourceAsStream(type + ".class")) {
            if (input == null) throw new IOException("Missing hierarchy member " + type);
            var reader = new ClassReader(input);
            if (!type.equals(reader.getClassName())) throw new IOException("Wrong class " + type);
            String parent = reader.getSuperName();
            if (parent == null) throw new IOException("Expected an entity " + type);
            boolean living = check(parent, answers);
            answers.put(type, living);
            return living;
        }
    }

    static Set<String> targets(List<String> names) throws IOException {
        var answers = new HashMap<String,Boolean>();
        answers.put("net/minecraft/world/entity/LivingEntity", true);
        answers.put("net/minecraft/world/entity/Entity", false);
        var result = new TreeSet<String>();
        for (String name : names) if (check(name, answers)) result.add(name);
        return result;
    }
}
