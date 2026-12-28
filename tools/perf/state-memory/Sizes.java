import java.lang.instrument.Instrumentation;

/** Attached only to the isolated replay JVM, never to the running game. */
public class Sizes {
    private static Instrumentation probe;
    public static void premain(String args, Instrumentation instrumentation) { probe=instrumentation; }
    public static long size(Object value) { return probe.getObjectSize(value); }
}
