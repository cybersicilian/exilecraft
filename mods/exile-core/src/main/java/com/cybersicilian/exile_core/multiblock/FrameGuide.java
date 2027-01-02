package com.cybersicilian.exile_core.multiblock;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.plan.BlockPlan;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormTable;
import com.cybersicilian.exile_core.multiblock.form.FrameDrawings;
import com.cybersicilian.exile_core.multiblock.form.MountBook;
import com.cybersicilian.exile_core.multiblock.form.RetrofitPlans;
import com.cybersicilian.exile.rules.multiblock.plan.StockPalette;
import com.cybersicilian.exile_core.multiblock.service.YardArchive;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.progress.Acts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Read-only projection of a server pattern. Send one choice per symbol, not a block state per voxel.
 * Keep air and interchangeable materials so a hand builder can leave openings and use substitutes. */
public record FrameGuide(ResourceLocation id, String family, int act, boolean formed, boolean complete,
                         List<List<String>> layers, Map<Character, Material> palette) {
    public record Material(String chosen, List<BlockMatcher> options) {}

    public int width() { return layers.getFirst().getFirst().length(); }
    public int depth() { return layers.getFirst().size(); }
    public int height() { return layers.size(); }

    /** Same front-edge centre and even-width rounding as MineTorio Blueprint.corner, for all four facings. */
    public BlockPos position(BlockPos at, Direction facing, int x, int y, int z) {
        int behind = depth() - 1 - z, middle = (width() - 1) / 2;
        return switch (facing) {
            case EAST -> at.offset(behind, y, x - middle);
            case SOUTH -> at.offset(width() - 1 - x - middle, y, behind);
            case WEST -> at.offset(-behind, y, width() - 1 - x - middle);
            default -> at.offset(x - middle, y, -behind);
        };
    }

    public static FrameGuide of(MultiblockDefinition def, BlockPlan plan) {
        var pattern = def.pattern();
        // BlockPlan trims unused edges, e.g. the space for the separate anvil at the trip-hammer forge.
        List<List<String>> layers = pattern.layers();
        if (layers.size() != plan.sizeY() || layers.getFirst().size() != plan.sizeZ()
                || layers.getFirst().getFirst().length() != plan.sizeX()) {
            var bounds = pattern.bounds(0);
            outer: for (int y = 0; y < layers.size(); y++) for (int z = 0; z < layers.get(y).size(); z++) {
                int x = layers.get(y).get(z).indexOf(pattern.controller());
                if (x < 0) continue;
                int left = x + bounds.minX(), back = z + bounds.minZ(), bottom = y + bounds.minY();
                layers = layers.subList(bottom, bottom + plan.sizeY()).stream()
                        .map(rows -> rows.subList(back, back + plan.sizeZ()).stream()
                                .map(row -> row.substring(left, left + plan.sizeX())).toList()).toList();
                break outer;
            }
        }
        var id = FrameDrawings.original(def.id());
        var form = FormTable.INSTANCE.get(id);
        String group = form.map(f -> f.group()).filter(g -> !g.isBlank()).orElse(id.getPath());
        Map<Character, String> chosen = new HashMap<>();
        var drawing = StockPalette.draw(layers, pattern.keys().keySet(), plan, chosen);
        Map<Character, Material> palette = new HashMap<>();
        pattern.keys().forEach((key, options) -> {
            List<BlockMatcher> all = new ArrayList<>(options);
            if (pattern.addonSlots().contains(key)) pattern.addons().forEach(a -> all.addAll(a.matchers()));
            palette.put(key, new Material(chosen.getOrDefault(key, ""), List.copyOf(all)));
        });
        ConstructionPlans.controllerBlock(def).ifPresent(block ->
                palette.putIfAbsent(pattern.controller(), new Material(block, List.of(BlockMatcher.parse(block)))));
        drawing.aliases().forEach((glyph, original) ->
                palette.put(glyph, new Material(chosen.get(glyph), palette.get(original).options())));
        if (RetrofitPlans.is(id)) group = RetrofitPlans.family(id,palette.get(RetrofitPlans.ANCHOR).chosen());
        return new FrameGuide(def.id(), group, def.act(), form.isPresent(), plan.complete(), drawing.layers(), Map.copyOf(palette));
    }

    public record Ask() implements CustomPacketPayload {
        static final Type<Ask> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "guide_ask"));
        static final StreamCodec<FriendlyByteBuf, Ask> CODEC = StreamCodec.unit(new Ask());
        @Override public Type<Ask> type() { return TYPE; }
    }

    public record Listing(List<FrameGuide> rows) implements CustomPacketPayload {
        static final Type<Listing> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "guide_list"));
        public static final StreamCodec<FriendlyByteBuf, Listing> CODEC = StreamCodec.of(
                (buf, msg) -> buf.writeCollection(msg.rows(), FrameGuide::write),
                buf -> new Listing(buf.readList(FrameGuide::read)));
        @Override public Type<Listing> type() { return TYPE; }
    }

    public static volatile Consumer<List<FrameGuide>> onList = rows -> {};

    static void init(IEventBus bus) {
        YardArchive.init(bus);
        MountBook.init(bus);
        bus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Ask.TYPE, Ask.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) {
                        var designs = listing(player, ToClient.canReceive(player,MountBook.TYPE));
                        if (ToClient.send(player, designs)) {
                            YardArchive.offer(player, designs);
                            MountBook.offer(player, designs);
                        }
                    }
                }))
                .playToClient(Listing.TYPE, Listing.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> onList.accept(msg.rows()))));
    }

    public static Listing listing(ServerPlayer player) {
        return listing(player,true);
    }

    private static Listing listing(ServerPlayer player, boolean modular) {
        int reached = Acts.of(player);
        var bag = ConstructionPlans.carried(player);
        List<FrameGuide> rows = new ArrayList<>();
        for (ResourceLocation id : MultiblockTable.INSTANCE.ids()) {
            if (com.cybersicilian.exile_core.power.wind.WindMill.ID.equals(id)) continue;
            var def = MultiblockTable.INSTANCE.get(id).orElseThrow();
            if (def.act() > reached) continue;
            rows.add(of(def, ConstructionPlans.resolve(def, b -> bag.getOrDefault(b, 0))));
            if (modular) FrameDrawings.alternative(def).ifPresent(variant ->
                    rows.add(of(variant, ConstructionPlans.resolve(variant, b -> bag.getOrDefault(b, 0)))));
        }
        if (modular) for (var rail : RetrofitPlans.available(reached))
            rows.add(of(rail, ConstructionPlans.resolve(rail, b -> bag.getOrDefault(b, 0))));
        return new Listing(rows);
    }

    private static void write(FriendlyByteBuf buf, FrameGuide row) {
        buf.writeResourceLocation(row.id);
        buf.writeUtf(row.family);
        buf.writeVarInt(row.act);
        buf.writeBoolean(row.formed);
        buf.writeBoolean(row.complete);
        buf.writeCollection(row.layers, (b, layer) -> b.writeCollection(layer, (r, s) -> r.writeUtf(s)));
        buf.writeMap(row.palette, (b, key) -> b.writeChar(key), (b, material) -> {
            b.writeUtf(material.chosen);
            b.writeCollection(material.options, (m, option) -> {
                m.writeEnum(option.kind());
                m.writeUtf(option.value());
            });
        });
    }

    private static FrameGuide read(FriendlyByteBuf buf) {
        return new FrameGuide(buf.readResourceLocation(), buf.readUtf(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean(),
                buf.readList(b -> b.readList(r -> r.readUtf())),
                buf.readMap(b -> b.readChar(), b -> new Material(b.readUtf(),
                        b.readList(m -> new BlockMatcher(m.readEnum(BlockMatcher.Kind.class), m.readUtf())))));
    }
}
