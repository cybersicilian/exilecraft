import com.cybersicilian.exile.rules.look.Layers;
import com.cybersicilian.exile.rules.look.LookKit;
import com.cybersicilian.exile.rules.look.LookKit.Worn;
import java.lang.management.ManagementFactory;
import java.util.List;

/** Compare the former stream and current shape-selection path offline with Java 21. */
public final class CheckLookAround {
    private static volatile int sink;

    private static List<String> original(Worn worn, List<Worn> drawn) {
        if (worn.firm() <= 0) return List.of();
        return drawn.stream().filter(other -> other.firm() > worn.firm()).map(Worn::shape).toList();
    }

    private static void run(Worn[] subjects, List<Worn> drawn, boolean baseline, int count) {
        int sum = 0;
        for (int i = 0; i < count; i++) {
            Worn subject = subjects[i % subjects.length];
            sum += (baseline ? original(subject, drawn) : LookKit.around(subject, drawn)).size();
        }
        sink = sum;
    }

    private static void measure(String name, Worn[] subjects, List<Worn> drawn, boolean baseline) {
        var bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long thread = Thread.currentThread().threadId();
        for (int i = 0; i < 3; i++) run(subjects, drawn, baseline, 500_000);
        long allocated = bean.getThreadAllocatedBytes(thread);
        long start = System.nanoTime();
        run(subjects, drawn, baseline, 2_000_000);
        System.out.printf("%s: %.1f bytes/call, %.1f ns/call%n", name,
                (bean.getThreadAllocatedBytes(thread) - allocated) / 2_000_000.0,
                (System.nanoTime() - start) / 2_000_000.0);
    }

    public static void main(String[] args) {
        Layers layers = new Layers("", List.of());
        Worn[] subjects = {new Worn("hair", "hair", layers, 1), new Worn("ear", "ear", layers, 6),
                new Worn("horn", "horn", layers, 7), new Worn("plain", "plain", layers, 0)};
        List<Worn> drawn = List.of(subjects);
        for (Worn subject : subjects) {
            if (!original(subject, drawn).equals(LookKit.around(subject, drawn))) throw new AssertionError(subject);
        }
        System.out.println("PASS identical ordered shapes for four firmness levels");
        measure("original", subjects, drawn, true);
        measure("candidate", subjects, drawn, false);
    }
}
