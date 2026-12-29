import com.cybersicilian.exile_core.client.perf.FaceOrder;
import java.lang.invoke.*;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.renderer.FaceInfo;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.Direction;
import org.joml.Vector3f;

/** Compare the two woven bakeries on the same thread with the same model and sprite objects. */
public final class CheckWinding extends ClassLoader {
    private static final String BAKERY = FaceBakery.class.getName();
    private final Path directory;
    private final MethodHandle bake;
    private static final Direction[] SIDES = Direction.values();
    private static final BlockModelRotation[] ROTATIONS = BlockModelRotation.values();
    private static final ModelState GENERIC = new ModelState() {};
    private static final TextureAtlasSprite TILE = new TextureAtlasSprite(33);
    private static final BlockElementFace FACE = new BlockElementFace(null, 2, "test",
            new BlockFaceUV(new float[]{1, 2, 15, 14}, 90));
    private static final Vector3f MIN = new Vector3f(-1, 0, 3), MAX = new Vector3f(7, 9, 16);
    private static final com.sun.management.ThreadMXBean CLOCK =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final BakedQuad[] KEEP = new BakedQuad[16384];

    CheckWinding(String mode) throws Exception {
        directory = Path.of(mode);
        var type = loadClass(BAKERY);
        var signature = MethodType.methodType(BakedQuad.class, Vector3f.class, Vector3f.class, BlockElementFace.class,
                TextureAtlasSprite.class, Direction.class, ModelState.class, BlockElementRotation.class, boolean.class);
        bake = MethodHandles.publicLookup().findVirtual(type, "bakeQuad", signature)
                .bindTo(type.getConstructor().newInstance());
    }

    @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        boolean builder = name.equals("net.minecraft.client.resources.model.SimpleBakedModel$Builder");
        if (!builder && !name.equals("CompareBakes$Runner") && !name.equals(BAKERY) && !name.startsWith(BAKERY+"$"))
            return super.loadClass(name, resolve);
        synchronized (getClassLoadingLock(name)) {
            var type = findLoadedClass(name);
            if (type == null) {
                String file = name.replace('.', '/')+".class";
                try (var source = name.equals(BAKERY) || builder ? Files.newInputStream(directory.resolve(file))
                        : getSystemResourceAsStream(file)) {
                    byte[] data = source.readAllBytes();
                    type = defineClass(name, data, 0, data.length);
                } catch (java.io.IOException e) { throw new ClassNotFoundException(name, e); }
            }
            if (resolve) resolveClass(type);
            return type;
        }
    }

    private BakedQuad face(Vector3f a, Vector3f b, Direction side, ModelState rotation) throws Throwable {
        return (BakedQuad)bake.invokeExact(a, b, FACE, TILE, side, rotation, (BlockElementRotation)null, true);
    }

    private static void verify(CheckWinding stock, CheckWinding order) throws Throwable {
        var controls = new ArrayList<ModelState>(List.of(ROTATIONS));
        controls.add(GENERIC);
        var boxes = List.of(MIN, MAX, new Vector3f(-0f,0f,0f), new Vector3f(1e-6f,1e-6f,1e-6f),
                new Vector3f(19999f,-19999f,100f), new Vector3f(0.5f), new Vector3f(0.500001f));
        int count = 0;
        for (var transform : controls) for (var side : SIDES) for (var a : boxes) for (var b : boxes) {
            var uv = FACE.uv().uvs.clone();
            var first = stock.face(a,b,side,transform);
            assert Arrays.equals(uv,FACE.uv().uvs);
            var next = order.face(a,b,side,transform);
            assert Arrays.equals(uv,FACE.uv().uvs);
            assert first != next && first.getVertices() != next.getVertices();
            assert Arrays.equals(first.getVertices(),next.getVertices());
            assert first.getDirection()==next.getDirection() && first.getTintIndex()==next.getTintIndex();
            assert first.getSprite()==next.getSprite() && first.isShade()==next.isShade();
            assert first.hasAmbientOcclusion()==next.hasAmbientOcclusion();
            count++;
        }
        System.out.println("CHECK full bake pairs="+count);
    }

    private static void edges() throws Throwable {
        var sort = MethodHandles.privateLookupIn(FaceBakery.class,MethodHandles.lookup()).findVirtual(
                FaceBakery.class,"recalculateWinding",MethodType.methodType(void.class,int[].class,Direction.class))
                .bindTo(new FaceBakery());
        var random = new Random(3709);
        int hits=0, total=0;
        float[] limits={0f,-0f,1e-6f,1e-5f,Math.nextDown(1e-5f),Float.NaN,Float.NEGATIVE_INFINITY,
                Float.POSITIVE_INFINITY,-1000f,1000f,999f,-999f,Float.MIN_VALUE,1f};
        for (var side : SIDES) {
            int accepted=0;
            for (int i=0;i<16384;i++) {
                int[] v=new int[32];
                for(int j=0;j<v.length;j++) v[j]=random.nextInt();
                float lo=i%2==0 ? 0f : -random.nextFloat()*10;
                float hi=i%4<2 ? 1f : limits[random.nextInt(limits.length)];
                var info=FaceInfo.fromFacing(side);
                for(int j=0;j<4;j++) {
                    var p=info.getVertexInfo(j);
                    v[8*j]=Float.floatToRawIntBits(p.xFace==FaceInfo.Constants.MIN_X?lo:hi);
                    v[8*j+1]=Float.floatToRawIntBits(p.yFace==FaceInfo.Constants.MIN_Y?lo:hi);
                    v[8*j+2]=Float.floatToRawIntBits(p.zFace==FaceInfo.Constants.MIN_Z?lo:hi);
                }
                if ((i&4)!=0) v[8*random.nextInt(4)+random.nextInt(3)]=Float.floatToRawIntBits(
                        limits[random.nextInt(limits.length)]);
                if (FaceOrder.canonical(v,side)) {
                    int[] expected=v.clone();
                    sort.invokeExact(expected,side);
                    assert Arrays.equals(v,expected) : side+" "+Arrays.toString(v);
                    accepted++;
                }
                total++;
            }
            assert accepted>=4096 && accepted<12288;
            hits+=accepted;
        }
        assert !FaceOrder.canonical(new int[31],Direction.UP);
        assert !FaceOrder.canonical(null,Direction.UP) && !FaceOrder.canonical(new int[32],null);
        System.out.printf("EDGES candidates=%d skipped=%d%n",total,hits);
    }

    private void batch(int mode) throws Throwable {
        net.minecraft.client.resources.model.SimpleBakedModel.Builder builder=null;
        for(int i=0;i<KEEP.length;i++) {
            if ((i&31)==0) builder=new net.minecraft.client.resources.model.SimpleBakedModel.Builder(
                    true,true,true,null,null);
            ModelState state = mode==0 ? ROTATIONS[0] : mode==1 ? ROTATIONS[(i/6)%ROTATIONS.length] : GENERIC;
            KEEP[i]=face(MIN,MAX,SIDES[i%6],state);
            builder.addUnculledFace(KEEP[i]);
        }
    }

    public static void main(String[] args) throws Throwable {
        var pair=new CheckWinding[]{new CheckWinding("stock"),new CheckWinding("order")};
        edges();
        verify(pair[0],pair[1]);
        for(int mode=0;mode<3;mode++) {
            var cpu=new long[2][9];
            var bytes=new long[2][9];
            for(int pass=-5;pass<9;pass++) for(int i=0;i<2;i++) {
                int which=(pass+i)&1;
                long start=CLOCK.getCurrentThreadCpuTime(), before=CLOCK.getCurrentThreadAllocatedBytes();
                pair[which].batch(mode);
                if(pass<0) continue;
                cpu[which][pass]=CLOCK.getCurrentThreadCpuTime()-start;
                bytes[which][pass]=CLOCK.getCurrentThreadAllocatedBytes()-before;
            }
            for(int i=0;i<2;i++) {
                Arrays.sort(cpu[i]);
                Arrays.sort(bytes[i]);
            }
            System.out.printf(Locale.ROOT,"TIMING builder=%s mode=%d faces=%d cpuMs=%.3f/%.3f bytesPerFace=%d/%d%n",
                    args[0],mode,KEEP.length,cpu[0][4]/1e6,cpu[1][4]/1e6,bytes[0][4]/KEEP.length,bytes[1][4]/KEEP.length);
        }
    }
}
