import com.cybersicilian.exile_core.client.perf.LayerCache;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.Optional;
import java.util.function.Function;

/** Exercises actual native buffers without creating a window or GL context. */
public final class CheckLayerCache {
    private static boolean closed(NativeImage image) {
        try { image.getPixelRGBA(0,0); return false; }
        catch (IllegalStateException released) { return true; }
    }

    public static void main(String[] args) {
        if (!CheckLayerCache.class.desiredAssertionStatus()) throw new IllegalStateException("Use -ea");
        var allocations = new ArrayList<NativeImage>();
        Function<String,Optional<NativeImage>> load = name -> {
            if (name.isEmpty()) return Optional.empty();
            int edge = name.equals("oversize") ? 512 : 128;
            var pixels = new NativeImage(edge, edge, false);
            pixels.fillRect(0, 0, edge, edge, name.hashCode());
            allocations.add(pixels);
            return Optional.of(pixels);
        };
        try (var cache = new LayerCache(2 * 128 * 128 * 4)) {
            var hot = cache.get("a",load).orElseThrow();
            var cold = cache.get("b",load).orElseThrow();
            assert cache.get("a",load).orElseThrow() == hot;
            assert cache.get("",load).isEmpty();
            cache.get("c",load);
            assert !closed(hot) && closed(cold);
            var fresh = cache.get("b",load).orElseThrow();
            assert fresh != cold && fresh.getPixelRGBA(75,31) == "b".hashCode();
            var large = cache.get("oversize",load).orElseThrow();
            assert closed(fresh) && !closed(large);
            cache.get("d",load);
            assert closed(large);
        }
        assert allocations.stream().allMatch(CheckLayerCache::closed);
        for(long budget : new long[]{Long.MAX_VALUE,8L << 20}) {
            allocations.clear();
            try(var cache = new LayerCache(budget)) {
                for(int i=0;i<384;i++) {
                    String key=Integer.toString(i);
                    var pixels=cache.get(key,load).orElseThrow();
                    assert pixels.getPixelRGBA(24,37)==key.hashCode();
                }
                long retained=allocations.stream().filter(p->!closed(p)).count()*128*128*4;
                assert retained==Math.min(24L<<20,budget);
                System.out.println("PASS 384 generated 128x128 layers, retained pixel bytes " + retained);
            }
            assert allocations.stream().allMatch(CheckLayerCache::closed);
        }
    }
}
