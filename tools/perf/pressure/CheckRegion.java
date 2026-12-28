import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.stream.Stream;
import net.caffeinemc.mods.sodium.client.gl.arena.*;
import net.caffeinemc.mods.sodium.client.gl.arena.staging.StagingBuffer;
import net.caffeinemc.mods.sodium.client.gl.buffer.*;
import net.caffeinemc.mods.sodium.client.gl.device.CommandList;
import net.caffeinemc.mods.sodium.client.util.NativeBuffer;

/** Exercise the pinned allocator with host byte arrays in place of GL stores. */
public final class CheckRegion {
    private static final Map<Object,byte[]> storage = new IdentityHashMap<>();
    private static int copies;

    static <T> T driver(Class<T> api) {
        return api.cast(Proxy.newProxyInstance(api.getClassLoader(), new Class<?>[]{api}, (proxy, method, a) -> {
            switch (method.getName()) {
                case "createMutableBuffer": return new GlMutableBuffer();
                case "allocateStorage":
                    var buffer=(GlMutableBuffer)a[0];
                    buffer.setSize((long)a[1]);
                    storage.put(buffer,new byte[Math.toIntExact(buffer.getSize())]);
                    break;
                case "deleteBuffer": storage.remove(a[0]); break;
                case "copyBufferSubData":
                    System.arraycopy(storage.get(a[0]),Math.toIntExact((long)a[2]),storage.get(a[1]),
                            Math.toIntExact((long)a[3]),Math.toIntExact((long)a[4]));
                    copies++;
                    break;
                case "enqueueCopy":
                    var data=(ByteBuffer)a[1];
                    data.get(storage.get(a[2]),Math.toIntExact((long)a[3]),data.remaining());
                    break;
                case "flush": break;
                default: throw new AssertionError(method);
            }
            return null;
        }));
    }

    public static void main(String[] args) throws Exception {
        var budget=Class.forName("com.cybersicilian.exile_core.mixin.compat.sodium.RegionBudgetMixin")
                .getDeclaredMethod("exile$regionStart",int.class);
        budget.setAccessible(true);
        assert (int)budget.invoke(null,1234)==1234;
        boolean compact=Boolean.getBoolean("exilecraft.compact");
        for (int initial : new int[]{193536,96768}) {
            int start=(int)budget.invoke(null,initial);
            assert start==initial/(compact ? 4 : 2);
            int stride=initial==193536 ? 20 : 4;
            var commands=driver(CommandList.class);
            var arena=new GlBufferArena(commands,start,stride,driver(StagingBuffer.class));
            long first=arena.getDeviceAllocatedMemory();
            assert first==(long)start*stride;
            var live=new LinkedHashMap<GlBufferSegment,Byte>();
            int tag=0;
            for (int count : new int[]{384, 6144, 12288, 49152, 110592, 36864}) {
                var bytes=new NativeBuffer(count*stride);
                try {
                    var input=bytes.getDirectBuffer();
                    byte value=(byte)++tag;
                    while (input.hasRemaining()) input.put(value);
                    var upload=new PendingUpload(bytes);
                    arena.upload(commands,Stream.of(upload),1.5f);
                    live.put(upload.getResult(),value);
                    if (tag==3) {
                        var firstKey=live.keySet().iterator().next();
                        firstKey.delete();
                        live.remove(firstKey);
                    }
                    var dst=storage.get(arena.getBufferObject());
                    long total=0;
                    for (var e:live.entrySet()) {
                        int pos=Math.toIntExact(e.getKey().getOffset()*stride);
                        int end=pos+Math.toIntExact(e.getKey().getLength()*stride);
                        total+=end-pos;
                        for (int i=pos;i<end;i++) assert dst[i]==e.getValue() : i;
                    }
                    assert total==arena.getDeviceUsedMemory() && total<=arena.getDeviceAllocatedMemory();
                } finally { bytes.free(); }
            }
            live.keySet().forEach(GlBufferSegment::delete);
            assert arena.isEmpty();
            arena.delete(commands);
            System.out.printf("compact=%s stride=%d initial=%d reduced=%d bytes%n",compact,stride,initial*stride,first);
        }
        assert copies>0 && NativeBuffer.getTotalAllocated()==0;
        System.out.println("Preserved segment contents across "+copies+" transfers");
    }
}
