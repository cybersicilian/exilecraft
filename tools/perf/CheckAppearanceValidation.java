import com.cybersicilian.exile.rules.character.Appearance;
import com.cybersicilian.exile.rules.character.Appearance.Pick;
import java.lang.management.ManagementFactory;
import java.util.Map;
import java.util.Random;
import java.util.regex.Pattern;

/** Offline parity and allocation check for Appearance.wellFormed; run with Java 21 and assertions. */
public final class CheckAppearanceValidation {
    private static final Pattern ID = Pattern.compile("[a-z0-9_]{0,32}");
    private static volatile int sink;

    private static boolean original(Appearance a) {
        if (!ID.matcher(a.tone()).matches() || !ID.matcher(a.eyes()).matches() || a.picks().size() > 32) return false;
        for (var e : a.picks().entrySet()) {
            if (e.getKey().isEmpty() || !ID.matcher(e.getKey()).matches() || !ID.matcher(e.getValue().part()).matches()
                    || !ID.matcher(e.getValue().colour()).matches()) return false;
        }
        return a.own() || (!a.tone().isEmpty() && !a.eyes().isEmpty());
    }

    private static void check(Appearance a) {
        if (original(a) != a.wellFormed()) throw new AssertionError("Mismatch: " + a);
    }

    private static void measure(String label, Appearance[] values, boolean baseline) {
        var bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long id = Thread.currentThread().threadId();
        for (int warm = 0; warm < 3; warm++) run(values, baseline, 500_000);
        long startBytes = bean.getThreadAllocatedBytes(id);
        long start = System.nanoTime();
        run(values, baseline, 2_000_000);
        long elapsed = System.nanoTime() - start;
        long bytes = bean.getThreadAllocatedBytes(id) - startBytes;
        System.out.printf("%s: %.1f bytes/check, %.1f ns/check%n", label, bytes / 2_000_000.0, elapsed / 2_000_000.0);
    }

    private static void run(Appearance[] values, boolean baseline, int count) {
        int result = 0;
        for (int i = 0; i < count; i++) {
            Appearance value = values[i % values.length];
            if (baseline ? original(value) : value.wellFormed()) result++;
        }
        sink = result;
    }

    public static void main(String[] args) {
        for (int c = 0; c <= Character.MAX_VALUE; c++) {
            String id = Character.toString((char) c);
            check(new Appearance(true, false, id, "", Map.of()));
            check(new Appearance(true, false, "", "", Map.of(id, new Pick(id, id))));
        }
        Random random = new Random(3709);
        for (int n = 0; n < 100_000; n++) {
            int length = random.nextInt(40);
            StringBuilder id = new StringBuilder();
            for (int i = 0; i < length; i++) id.append((char) random.nextInt(128));
            check(new Appearance(true, false, id.toString(), "", Map.of()));
        }
        Appearance[] values = {
            new Appearance(false, false, "fair", "blue", Map.of("hair", new Pick("long", "black"))),
            new Appearance(false, true, "tan", "green", Map.of("beard", new Pick("full", "brown"), "ears", new Pick("pointed", ""))),
            new Appearance(true, false, "", "", Map.of()),
            new Appearance(false, false, "bad-id", "blue", Map.of())
        };
        System.out.println("PASS parity: all UTF-16 code units and 100,000 seeded identifiers");
        measure("original", values, true);
        measure("candidate", values, false);
    }
}
