package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.multiblock.service.ServiceEye;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.progress.CutItems;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Retrofit a running third-party assembly. The controller is a reference point only.
 * Its mod retains every internal block, recipe, permission and formation check. */
public final class RetrofitPlans {
    private RetrofitPlans() {}
    private static final String NS = "exile_rails";
    public static final char ANCHOR = 'C';
    private record Row(String key, ResourceLocation block, MultiblockDefinition def) {
        boolean offered() {
            return !CutItems.cut(new ItemStack(BuiltInRegistries.BLOCK.get(block)));
        }
    }
    private static volatile Map<ResourceLocation,Row> rows = Map.of();

    public static boolean post(ResourceLocation id) {
        return is(id) && id.getPath().endsWith(ServicePosts.SUFFIX);
    }

    public static String family(ResourceLocation id,String fallback) {
        var row=rows.get(id);
        var layout=row==null?null:NativeFrames.get(row.key()+"/0");
        return layout==null?fallback:layout.drawing().block();
    }

    public static boolean is(ResourceLocation id) { return NS.equals(id.getNamespace()); }

    public static void reload(ResourceManager manager) {
        // The ledger is the gate, including deliberate cuts. Unlisted host IDs stay out of the book.
        Map<String,Integer> acts = new HashMap<>();
        Map<String,Integer> posts = new HashMap<>();
        var entries=manager.listResources("exile/progression",k->k.getNamespace().equals("exile_core")
                && k.getPath().endsWith(".json"));
        for (var ledger:entries.entrySet()) try (var reader=ledger.getValue().openAsReader()) {
            boolean late=ledger.getKey().getPath().equals("exile/progression/late-tech.json");
            var records=JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("entries");
            if (records==null) continue;
            for (var element:records) {
                var row=element.getAsJsonObject();
                if (!row.has("act") || !row.has("change") || !row.has("id")) continue;
                String id=row.get("id").getAsString(), change=row.get("change").getAsString();
                int act=row.get("act").getAsInt();
                if (late && act>=0 && Set.of("gate","keep").contains(change)) acts.put(id,act);
                int reached=act>=0 && Set.of("gate","keep","recipe").contains(change) ? act:-1;
                posts.merge(id,reached,(a,b)->a<0 || b<0 ? -1:Math.max(a,b));
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("Unable to read machine progression",e);
        }
        var next = new TreeMap<ResourceLocation,Row>();
        for (var layout : NativeFrames.layouts().values()) {
            if (layout.turn() != 0 || layout.key().startsWith("legacy/")) continue;
            var drawing = layout.drawing();
            if (!FrameBenefits.external(drawing.block())) continue;
            var act = (layout.service()?posts:acts).get(drawing.block());
            if (layout.service() && StationPanel.RBMK.equals(drawing.block())) {
                if (!net.neoforged.fml.ModList.get().isLoaded("hbm")) continue;
                act=posts.get("hbm:rbmk_console");
            }
            // A built environment has no inventory item. Require both the frame
            // and its service fittings at the designated construction tier.
            if (act==null && layout.service() && StationPanel.room(drawing.block()) && !StationPanel.exteriorMarker(drawing.block()))
                act=posts.get("exile_core:"+drawing.plan().minimum_grade()+"_machine_frame");
            if (act == null || act < 0) continue;
            var plan = drawing.plan();
            if (layout.service()) {
                String frame="exile_core:"+plan.minimum_grade()+"_machine_frame";
                int floor=posts.getOrDefault(frame,-1);
                if (floor<0) continue;
                act=Math.max(act,floor);
            }
            String name = layout.key().substring(0,layout.key().lastIndexOf('/'));
            if (!name.startsWith(drawing.block()+"/") || !name.endsWith("/"+drawing.orientation())
                    || !plan.controller().equals("C") || !plan.frame().equals("F")) continue;
            var ref = ResourceLocation.fromNamespaceAndPath(NS,name.replace(':','/'));
            var frames = plan.grades().stream().map(g -> BlockMatcher.parse("exile_core:"+g+"_machine_frame")).toList();
            var stock=new HashMap<Character,List<BlockMatcher>>();
            String anchor=layout.service()?drawing.site().anchor():drawing.block();
            stock.put(ANCHOR,List.of(BlockMatcher.parse(anchor)));
            stock.put('F',frames);
            var pattern = new MultiblockPattern(plan.layers(), ANCHOR,Map.copyOf(stock),Set.of(),List.of());
            var def = new MultiblockDefinition(ref,pattern,100,new JsonObject(),MultiblockDefinition.UpgradeSpec.DEFAULT,act);
            if (next.put(ref,new Row(name,ResourceLocation.parse(anchor),def)) != null)
                throw new IllegalArgumentException("Duplicate native frame drawing "+ref);
        }
        rows = java.util.Collections.unmodifiableMap(next);
    }

    static boolean offered(NativeFrames.Layout layout) {
        String key=layout.key();
        String path=key.substring(0,key.lastIndexOf('/')).replace(':','/');
        return definition(ResourceLocation.fromNamespaceAndPath(NS,path)).isPresent();
    }

    static boolean allows(ResourceLocation id, com.cybersicilian.exile.rules.multiblock.form.InterfacePlan.Offset cell,
                          Direction side, FrameSocket.Role role) {
        var row = rows.get(id);
        var layout = row == null ? null : NativeFrames.get(row.key()+"/0");
        return layout != null && layout.allows(new BlockPos(cell.x(),cell.y(),cell.z()),side,role);
    }

    static com.cybersicilian.exile.rules.multiblock.form.InterfacePlan profile(ResourceLocation id) {
        var row = rows.get(id);
        var layout = row == null ? null : NativeFrames.get(row.key()+"/0");
        return layout == null ? null : layout.drawing().plan();
    }

    public static Optional<MultiblockDefinition> definition(ResourceLocation id) {
        return Optional.ofNullable(rows.get(id)).filter(Row::offered).map(Row::def);
    }

    public static List<MultiblockDefinition> available(int reached) {
        return rows.values().stream().filter(r -> r.def().act() <= reached && r.offered()).map(Row::def).toList();
    }

    /** Resolve the entered turn and the assembled block again. Never request a chunk. */
    public static boolean ready(ServerPlayer player, ResourceLocation id, BlockPos root, Direction facing) {
        var row = rows.get(id);
        var world = player.serverLevel();
        if (row == null || !row.offered() || !world.hasChunkAt(root) || !facing.getAxis().isHorizontal()) return false;
        int turn = Math.floorMod(facing.get2DDataValue() - Direction.NORTH.get2DDataValue(),4);
        var layout = NativeFrames.get(row.key()+"/"+turn);
        return layout != null && layout.anchor(world,root)
                && (!layout.service() || ServicePosts.permitted(player,root,layout)
                    && StationPanel.valid(world,root,layout));
    }

    public static String facingName(ResourceLocation id) {
        return id.getPath().substring(id.getPath().lastIndexOf('/')+1);
    }

    public static Direction facing(FrameGuide guide, BlockState state) {
        return facing(guide,state,Direction.NORTH);
    }

    public static boolean oriented(ResourceLocation id,char symbol,BlockState state,Direction facing) {
        return !post(id) || symbol!='E' || ServiceEye.target(state)==facing;
    }

    public static BlockState place(ResourceLocation id,char symbol,BlockState state,Direction facing) {
        if (!post(id) || symbol!='E') return state;
        return ServiceEye.point(state,facing);
    }

    public static Direction facing(FrameGuide guide, BlockState state,Direction approach) {
        var anchor = guide.palette().get(ANCHOR);
        if (anchor == null || !BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(anchor.chosen())) return null;
        Direction face = state.hasProperty(BlockStateProperties.FACING) ? state.getValue(BlockStateProperties.FACING)
                : state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : null;
        if (post(guide.id())) return approach!=null && approach.getAxis().isHorizontal()?approach:null;
        var mode = facingName(guide.id());
        if (mode.equals("horizontal")) return face != null && face.getAxis().isHorizontal() ? face : null;
        return mode.equals(face == null ? "none" : face.getName()) ? Direction.NORTH : null;
    }

    public static BlockPos offset(FrameGuide guide, Direction facing) {
        for (int y=0; y<guide.height(); y++) for (int z=0; z<guide.depth(); z++) {
            int x = guide.layers().get(y).get(z).indexOf(ANCHOR);
            if (x >= 0) return guide.position(BlockPos.ZERO,facing,x,y,z);
        }
        throw new IllegalArgumentException("Missing assembly anchor");
    }
}
