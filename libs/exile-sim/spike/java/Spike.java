import com.google.gson.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;

public final class Spike {
    static final BlockingQueue<String> A = new LinkedBlockingQueue<>(), B = new LinkedBlockingQueue<>();

    static String next(BlockingQueue<String> q, int ms) throws Exception {
        String s = q.poll(ms, TimeUnit.MILLISECONDS);
        return s == null ? "(nothing in " + ms + " ms)" : s.length() > 900 ? s.substring(0, 900) + "…" : s;
    }

    static void say(String what, HttpResponse<String> r) {
        System.out.println(what + ": " + r.statusCode() + " " + r.body().strip()
                + r.headers().map().keySet().stream().filter(k -> k.startsWith("spacetime")).toList());
    }

    public static void main(String[] x) throws Exception {
        Link a = new Link("http://127.0.0.1:3197", "exile-sim-spike"), b = new Link("http://127.0.0.1:3197", "exile-sim-spike");
        System.out.println("== subscribe (my_worlds, my_events)");
        a.subscribe(A::add, "SELECT * FROM my_worlds", "SELECT * FROM my_events");
        b.subscribe(B::add, "SELECT * FROM my_worlds", "SELECT * FROM my_events");
        Thread.sleep(500);
        for (String s; (s = A.poll()) != null; ) System.out.println("A< " + (s.length() > 700 ? s.substring(0, 700) + "…" : s));
        for (String s; (s = B.poll()) != null; ) System.out.println("B< " + (s.length() > 120 ? s.substring(0, 120) + "…" : s));

        System.out.println("== a world with a seed over 2^53, by an identity made a moment ago");
        say("create_world", a.call("create_world", new java.math.BigInteger("18446744073709551557")));
        System.out.println("A< " + next(A, 2000));
        System.out.println("B< " + next(B, 500));
        long world = Long.parseLong(System.getProperty("world", "1"));
        say("turn", a.call("turn", world));
        System.out.println("A< " + next(A, 2000));
        say("B turns A's world", b.call("turn", world));
        say("no such reducer", a.call("nope"));
        say("bad args", a.call("turn", "one"));

        System.out.println("== a deed sent three times");
        for (int i = 0; i < 3; i++) say("do_deed", a.call("do_deed", world, "d-1", "an heirloom came home"));
        Thread.sleep(400);
        int told = 0;
        for (String s; (s = A.poll()) != null; ) if (s.contains("an heirloom came home")) told++;
        System.out.println("told " + told + " time(s); B heard " + B.size() + " message(s)");

        System.out.println("== private table");
        BlockingQueue<String> p = new LinkedBlockingQueue<>();
        a.subscribe(p::add, "SELECT * FROM world");
        Thread.sleep(400);
        for (String s; (s = p.poll()) != null; ) System.out.println("A< " + (s.length() > 300 ? s.substring(0, 300) + "…" : s));
        System.out.println("== other protocols");
        for (String proto : new String[]{"v2.json.spacetimedb", "v3.json.spacetimedb"}) {
            try { a.subscribeAs(proto, m -> { }, "SELECT * FROM my_worlds"); System.out.println(proto + " accepted"); }
            catch (ExecutionException e) { System.out.println(proto + " refused: " + e.getCause()); }
        }

        System.out.println("== round trip on this machine");
        double[] ms = new double[200];
        for (int i = 0; i < 200; i++) { long t = System.nanoTime(); a.call("turn", world); ms[i] = (System.nanoTime() - t) / 1e6; }
        Arrays.sort(ms);
        System.out.printf("HTTP turn, 200 calls: median %.2f ms, p95 %.2f ms, max %.2f ms%n", ms[100], ms[190], ms[199]);
    }
}
