import com.dylibso.chicory.compiler.InterpreterFallback;
import com.dylibso.chicory.compiler.MachineFactoryCompiler;
import com.dylibso.chicory.runtime.ExportFunction;
import com.dylibso.chicory.runtime.Instance;
import com.dylibso.chicory.wasm.Parser;
import java.nio.file.Path;
import java.util.HexFormat;
import java.util.function.LongSupplier;

/** Annal U0: the tier 1 fixture, run as WebAssembly inside the JVM. Prints what the native bench prints. */
public final class Bench {
    public static void main(String[] args) {
        String mode = args.length > 1 ? args[1] : "compiled";
        long seed = args.length > 2 ? Long.parseLong(args[2]) : 2026;
        long events = args.length > 3 ? Long.parseLong(args[3]) : 10_000;
        long sealEvery = args.length > 4 ? Long.parseLong(args[4]) : 512;

        var module = Parser.parse(Path.of(args[0]));
        var builder = Instance.builder(module);
        if (mode.equals("compiled")) {
            // WARN names any function too large for one JVM method: Chicory interprets those, far more slowly.
            builder = builder.withMachineFactory(
                    MachineFactoryCompiler.builder(module).withInterpreterFallback(InterpreterFallback.WARN).compile());
        }
        Instance wasm = builder.build();
        ExportFunction fixture = wasm.export("annal_fixture");
        ExportFunction merge = wasm.export("annal_merge");
        int out = (int) wasm.export("annal_alloc").apply(32)[0];

        if (fixture.apply(seed, events, sealEvery, out)[0] != 0) {
            throw new IllegalStateException("the store refused the fixture");
        }
        System.out.println("mode " + mode);
        System.out.println("digest " + HexFormat.of().formatHex(wasm.memory().readBytes(out, 32)));
        System.out.flush();
        if (args.length > 5 && args[5].equals("digest-only")) {
            return;
        }
        // Warm the JIT before timing, then take the best of seven, as the native bench does.
        for (int i = 0; i < 3; i++) {
            fixture.apply(seed, 100_000, sealEvery, out);
            merge.apply(seed, 16, 50_000);
        }
        System.out.printf("append_ms %.3f%n", best(() -> fixture.apply(seed, 100_000, sealEvery, out)[0]));
        System.out.printf("merge_ms %.3f%n", best(() -> merge.apply(seed, 16, 50_000)[0]));
        System.out.println("merge_checksum " + Long.toUnsignedString(merge.apply(seed, 16, 50_000)[0]));
    }

    private static double best(LongSupplier run) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i < 7; i++) {
            long t = System.nanoTime();
            run.getAsLong();
            best = Math.min(best, (System.nanoTime() - t) / 1e6);
        }
        return best;
    }
}
