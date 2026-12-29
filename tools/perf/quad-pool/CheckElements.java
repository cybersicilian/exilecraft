import com.cybersicilian.exile_core.client.perf.ElementFaces;
import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import java.lang.ref.WeakReference;
import java.util.function.Function;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.neoforged.neoforge.client.model.ElementsModel;
import net.neoforged.neoforge.client.model.IModelBuilder;
import net.neoforged.neoforge.client.model.geometry.BlockGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.core.Direction;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class CheckElements {
    static void pins(boolean enabled) {
        String flag = "exilecraft.experiment.elementFaces";
        String hook = "com.cybersicilian.exile_core.mixin.compat.neoforge.ElementFacesMixin";
        var versions = Map.of("everycomp", "1.21-2.11.62", "sodium", "0.8.13+mc1.21.1", "moreculling", "1.0.11", "the_sift", "2.0.6",
                "handcrafted", "4.0.3", "neoforge", "21.1.267", "ferritecore", "7.0.3");
        var mods = new HashMap<String, ModFileInfo>();
        versions.forEach((id, v) -> mods.put(id, new ModFileInfo(List.of(CheckOptimizationOptions.mod(id, v)))));
        LoadingModList.installed = mods;
        var plugin = new CompatMixinPlugin();
        for (int i = 0; i < 8; i++) {
            System.setProperty("exilecraft.compact", Boolean.toString((i & 1) != 0));
            System.setProperty("exilecraft.experiment.shared", Boolean.toString((i & 2) != 0));
            System.setProperty(flag, Boolean.toString((i & 4) != 0));
            assert plugin.shouldApplyMixin("target", hook) == ((i & 3) != 0 && (i & 4) != 0);
            for (String id : versions.keySet()) {
                var old = mods.remove(id);
                assert !plugin.shouldApplyMixin("target", hook);
                mods.put(id, new ModFileInfo(List.of(CheckOptimizationOptions.mod(id, "0.1"))));
                assert !plugin.shouldApplyMixin("target", hook);
                mods.put(id, old);
            }
        }
        System.clearProperty("exilecraft.experiment.shared");
        System.setProperty(flag, Boolean.toString(enabled));
    }

    private static final class Checks {
        private final FaceBakery bakery = new FaceBakery();
        private final ElementFaces cache;
        private final ElementFaces.Bake original = (p,f,s,d,state) ->
                bakery.bakeQuad(p.from,p.to,f,s,d,state,p.rotation,p.shade);

        Checks(ElementFaces cache) { this.cache = cache; }

        private static BlockElement part(BlockElementRotation rotation, int tint, boolean shade) {
            var face = new BlockElementFace(null,tint,"#tile",new BlockFaceUV(new float[]{1,2,14,15},90));
            return new BlockElement(new Vector3f(0,1,2),new Vector3f(16,14,13),
                    Map.of(Direction.NORTH, face),rotation,shade);
        }

        private BakedQuad bake(BlockElement p, TextureAtlasSprite s) {
            return cache.bake(p,p.faces.get(Direction.NORTH),s,Direction.NORTH,BlockModelRotation.X0_Y0,original);
        }

        private static void same(BakedQuad expected, BakedQuad actual) {
            assert Arrays.equals(expected.getVertices(),actual.getVertices());
            assert expected.getSprite()==actual.getSprite() && expected.getDirection()==actual.getDirection();
            assert expected.isShade()==actual.isShade() && expected.getTintIndex()==actual.getTintIndex()
                    && expected.hasAmbientOcclusion()==actual.hasAmbientOcclusion();
        }

        private WeakReference<?>[] controls() throws Exception {
            var s = new TextureAtlasSprite(12);
            var p = part(null,-1,true);
            var f = p.faces.get(Direction.NORTH);
            var q = bake(p,s);
            assert q == bake(part(null,-1,true),s);
            assert q != bake(p,new TextureAtlasSprite(12));
            assert q != bake(part(null,2,true),s) && q != bake(part(null,-1,false),s);
            assert q != cache.bake(p,f,s,Direction.SOUTH,BlockModelRotation.X0_Y0,original);
            for (var state : BlockModelRotation.values()) if (state!=BlockModelRotation.X0_Y0) {
                var a = cache.bake(p,f,s,Direction.NORTH,state,original);
                same(original.apply(p,f,s,Direction.NORTH,state),a);
                assert a != cache.bake(p,f,s,Direction.NORTH,state,original);
            }
            var rot = new BlockElementRotation(new Vector3f(0.25f),Direction.Axis.Y,22.5f,true);
            var rotated = part(rot,-1,true);
            var r = bake(rotated,s);
            assert r == bake(rotated,s);
            rot.origin().x = 1;
            assert r != bake(rotated,s);
            var euler = BlockElementRotation.class.getDeclaredField("theSift$euler");
            euler.setAccessible(true);
            euler.set(rot,new Quaternionf().rotateX(0.5f));
            var custom = bake(rotated,s);
            assert custom != bake(rotated,s);
            same(original.apply(rotated,rotated.faces.get(Direction.NORTH),s,Direction.NORTH,BlockModelRotation.X0_Y0),custom);
            q = bake(p,s);
            p.from.x = -0.0f;
            assert q != bake(p,s);
            for (int i=0;i<4;i++) {
                q = bake(p,s);
                f.uv().uvs[i] += 0.25f;
                assert q != bake(p,s);
                same(original.apply(p,f,s,Direction.NORTH,BlockModelRotation.X0_Y0),bake(p,s));
            }
            q = bake(p,s);
            q.getVertices()[25] ^= 1;
            assert q != bake(p,s);
            for (String name : List.of("flags","normal","normalFace","moreculling$hasTranslucency")) {
                q = bake(p,s);
                var field = BakedQuad.class.getDeclaredField(name);
                field.setAccessible(true);
                if (field.getType()==byte.class) field.setByte(q, (byte)(field.getByte(q)^1));
                else if (field.getType()==int.class) field.setInt(q,field.getInt(q)^1);
                else if (field.getType()==Boolean.class) field.set(q,field.get(q)==null?true:null);
                else field.set(q,field.get(q)==null?field.getType().getEnumConstants()[0]:null);
                assert q != bake(p,s) : name;
            }
            var changed = new BlockElementFace(null,-1,"#tile",f.uv(),
                    new net.neoforged.neoforge.client.model.ExtraFaceData(-1,1,2,false),f.parent());
            var bypass = cache.bake(p,changed,s,Direction.NORTH,BlockModelRotation.X0_Y0,(a,b,c,d,e)->{
                assert b==changed;
                return custom;
            });
            assert bypass == custom;
            var first = bake(p,s);
            return new WeakReference<?>[]{new WeakReference<>(first),new WeakReference<>(s)};
        }

        private void concurrent() throws Exception {
            var p = part(null,-1,true);
            var s = new TextureAtlasSprite(11);
            var q = original.apply(p,p.faces.get(Direction.NORTH),s,Direction.NORTH,BlockModelRotation.X0_Y0);
            try (var threads = Executors.newFixedThreadPool(3)) {
                var tasks = new ArrayList<Future<?>>();
                for (int i=0;i<3;i++) tasks.add(threads.submit(()->{
                    for (int j=0;j<512;j++) same(q,bake(p,s));
                }));
                for (var task:tasks) task.get();
            }
            assert Arrays.equals(p.faces.get(Direction.NORTH).uv().uvs,new float[]{1,2,14,15});
        }
    }

    private static Object value(Object o, String name) throws Exception {
        var field = o.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(o);
    }

    private static void site(boolean enabled) throws Exception {
        var owner = BlockModel.class.getConstructor().newInstance();
        var context = new BlockGeometryBakingContext(owner);
        var call = ElementsModel.class.getDeclaredMethod("addQuads", IGeometryBakingContext.class,
                IModelBuilder.class, ModelBaker.class, Function.class, ModelState.class);
        call.setAccessible(true);
        record Case(String name, String texture, boolean eligible) {}
        for (var test : List.of(new Case("handcrafted:block/chair", "everycomp:block/hc/wood", true),
                new Case("other:block/chair", "handcrafted:block/table/sheet/red", false),
                new Case("handcrafted:item/chair", "handcrafted:block/table/sheet/red", false),
                new Case("everycomp:block/hc/bench", "handcrafted:block/bench/cushion/red", false),
                new Case("everycomp:block/hc/table", "handcrafted:block/table/sheet/red", true),
                new Case("everycomp:block/hc/bed", "handcrafted:block/fancy_bed/sheets/red", false),
                new Case("everycomp:block/hc/bed", "handcrafted:block/fancy_bed/cushion/red", true),
                new Case("everycomp:block/hc/table", "other:block/table/sheet/red", false),
                new Case("everycomp:block/hc/bench", "everycomp:block/hc/wood", false),
                new Case("everycomp:block/other/table", "handcrafted:block/table/sheet/red", false))) {
            var sprite = new TextureAtlasSprite(7, test.texture());
            Function<Material,TextureAtlasSprite> tiles = material -> sprite;
            String name = test.name();
            owner.name = name;
            for (boolean culled : new boolean[]{true,false}) {
                var face = new BlockElementFace(culled ? Direction.NORTH : null, -1, "#0",
                        new BlockFaceUV(new float[]{1,2,14,15},90));
                var p = new BlockElement(new Vector3f(0,1,2),new Vector3f(16,14,13),
                        Map.of(Direction.NORTH,face),null,true);
                var model = new ElementsModel(List.of(p,p,p));
                var builder = IModelBuilder.of(true,true,true,null,null,sprite,null);
                call.invoke(model,context,builder,null,tiles,BlockModelRotation.X0_Y0);
                var inner = value(builder,"builder");
                var faces = culled ? (List<?>) ((Map<?,?>)value(inner,"culledFaces")).get(Direction.NORTH)
                        : (List<?>) value(inner,"unculledFaces");
                assert faces.size() == 3;
                assert (faces.get(1) == faces.get(2)) == (enabled && test.eligible());
                var collector = new ArrayList<BakedQuad>();
                call.invoke(model,context,IModelBuilder.collecting(collector),null,tiles,BlockModelRotation.X0_Y0);
                assert collector.size()==3 && collector.get(1)!=collector.get(2);
                Checks.same((BakedQuad) faces.get(2), collector.get(2));
            }
        }
        System.out.println("PASS ElementsModel.addQuads enabled="+enabled+" both lists, stock builder, collectors and namespace");
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 2) {
            site(Boolean.parseBoolean(args[1]));
            return;
        }
        var cache = ElementFaces.bind();
        if (args.length != 0) {
            assert cache == null;
            return;
        }
        assert cache != null;
        assert !ElementFaces.accepts(null, new TextureAtlasSprite(7));
        var checks = new Checks(cache);
        var refs = checks.controls();
        for (int i=0;i<5 && (refs[0].get()!=null || refs[1].get()!=null);i++) System.gc();
        assert refs[0].get()==null && refs[1].get()==null;
        checks.concurrent();
        var entry = ElementFaces.class.getDeclaredField("slots");
        entry.setAccessible(true);
        var slots = (java.util.concurrent.atomic.AtomicReferenceArray<?>)entry.get(cache);
        for (int i=0;i<slots.length();i++) if (slots.get(i)!=null) {
            System.out.printf("INDEX slots=%d entry=%d vertices=%d%n",slots.length(),Sizes.size(slots.get(i)),Sizes.size(new int[32]));
            break;
        }
        System.out.println("PASS scope, changed inputs, rotations, Euler override, vertex and cache mutation, collection and concurrent bakes");
    }
}
