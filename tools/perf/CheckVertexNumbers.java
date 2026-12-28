import com.cybersicilian.exile_core.client.perf.ExactFloats;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Random;
import java.util.zip.ZipFile;

/** Only conversion time and allocation, excluding JSON token creation, I/O and client startup. */
public final class CheckVertexNumbers {
    private static final com.sun.management.ThreadMXBean CPU =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final long THREAD = Thread.currentThread().threadId();
    private static final long[] allocated = new long[2], time = new long[2];
    private static int count, arrays;
    private static final String[] tokens = new String[4096];
    private static final int[] bits = new int[tokens.length];

    private static final class Previous {
        private final String[] names = new String[256];
        private final float[] values = new float[256];

        float parse(String text) {
            int h = text.hashCode(), slot = (h ^ (h >>> 16)) & 255;
            if (text.equals(names[slot])) return values[slot];
            float value = Float.parseFloat(text);
            names[slot] = text;
            return values[slot] = value;
        }
    }

    private static void measure(int length, Previous previous, ExactFloats current) {
        if (length == 0) return;
        // Precompute both expected values and String hashes before timing either converter.
        for (int i=0;i<length;i++) {
            tokens[i].hashCode();
            bits[i]=Float.floatToRawIntBits(Float.parseFloat(tokens[i]));
        }
        for (int j=0;j<2;j++) {
            int mode = (arrays + j) & 1;
            long before = CPU.getThreadAllocatedBytes(THREAD);
            long start = CPU.getCurrentThreadCpuTime();
            for (int i=0;i<length;i++) {
                float value = mode == 0 ? previous.parse(tokens[i]) : current.parse(tokens[i]);
                if (Float.floatToRawIntBits(value)!=bits[i]) throw new AssertionError(tokens[i]);
            }
            time[mode] += CPU.getCurrentThreadCpuTime()-start;
            allocated[mode] += CPU.getThreadAllocatedBytes(THREAD)-before;
        }
        count += length;
    }

    private static void read(JsonReader in) throws Exception {
        switch (in.peek()) {
            case BEGIN_OBJECT -> {
                in.beginObject();
                while (in.hasNext()) { in.nextName(); read(in); }
                in.endObject();
            }
            case BEGIN_ARRAY -> {
                in.beginArray();
                var old = new Previous();
                var now = new ExactFloats();
                int used = 0;
                arrays++;
                while (in.hasNext()) {
                    if (in.peek() != JsonToken.NUMBER) { read(in); continue; }
                    tokens[used++] = in.nextString();
                    if (used == tokens.length) { measure(used,old,now); used=0; }
                }
                measure(used,old,now);
                in.endArray();
            }
            default -> in.skipValue();
        }
    }

    public static void main(String[] args) throws Exception {
        var cache = new ExactFloats();
        var random = new Random(3709);
        for (int i=0;i<100000;i++) {
            String token = (i%2==0 ? "-" : "") + random.nextInt(2000) + "." + random.nextInt(100000);
            assert Float.floatToRawIntBits(cache.parse(token)) == Float.floatToRawIntBits(Float.parseFloat(token));
        }
        for (var token:List.of("-0.0","16777216","16777217","0.0000001","-0","1E30","+.2","3.4028235E38","NaN"))
            assert Float.floatToRawIntBits(cache.parse(token)) == Float.floatToRawIntBits(Float.parseFloat(token));
        for (var token:List.of("-","..","-.",".","","3.7.0","8x","1.0-")) {
            try { cache.parse(token); throw new AssertionError(token); } catch(NumberFormatException expected) {}
        }
        try (var jar = new ZipFile(args[0])) {
            var entries = jar.entries();
            int files = 0;
            while (entries.hasMoreElements()) {
                var e=entries.nextElement();
                if (!e.getName().startsWith("assets/celestech/mallas/") || !e.getName().endsWith(".json")) continue;
                files++;
                try (var in = new JsonReader(new InputStreamReader(jar.getInputStream(e), StandardCharsets.UTF_8))) { read(in); }
            }
            System.out.printf("%d mesh files, %,d numbers, conversion MiB %.2f -> %.2f, CPU ms %.1f -> %.1f%n",
                    files,count,allocated[0]/1048576.,allocated[1]/1048576.,time[0]/1e6,time[1]/1e6);
            assert files >= 53 && count>1000000 && allocated[1]<allocated[0];
        }
    }
}
