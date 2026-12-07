package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.CellHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.workshop.WorkshopDomains;
import com.cybersicilian.exile_core.workshop.WorkshopScanner;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The carpenter's shop's panel (#2589, {@link CarpenterShop}): the room has no table of Core's, so its panel stands on
 * its hub, Chipped's carpenter's table, a block with no block entity ({@link CellHost}: state and plate kept in the
 * chunk). The plate on the table's front shows the stations the shop serves, the shelves it lends them and how much of
 * the room's reach it fills. State is a craft laid at a station, what the shop lacks (a station, a shelf), or what it
 * lends; Recipe lists each station's last recipe, a click laying one set of it out at that station from the player and
 * every shelf of the shop ({@link RecipeRack#layOut}), as its slate's panel does. Nothing in the shop runs, so it has no
 * Settings, Upgrades or Crew; the stations keep their own panels. Found by a {@link MachineHost.Resolver} on the
 * {@code exile_core:workshop/carpenter/bench} tag, so Chipped's classes are never named.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class CarpenterShopPanel extends CellHost {
    static final String KEY = "exile_core.carpenter.panel.";
    static final TagKey<Block> HUB = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "workshop/" + CarpenterShop.DOMAIN + "/" + CarpenterShop.BENCH));
    /** A plate on the table's front, a little smaller than a machine's. */
    static final MachinePlates.Mount FRONT = new MachinePlates.Mount(0.6f, 0f, 0f);
    /** The most stations the Recipe band lists. */
    static final int LISTED = 8;
    @Nullable private Workshop.Layout room;

    private CarpenterShopPanel(Level level, BlockPos pos) { super(level, pos); }

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        e.enqueueWork(() -> MachinePanels.addHost(CarpenterShopPanel::at));
        NeoForge.EVENT_BUS.addListener(CarpenterShopPanel::broken);
    }

    /** The finder: a carpenter's table (its main half, for Chipped's two-block one) at {@code pos}. */
    static Optional<MachineHost> at(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(HUB) || !mainHalf(state)) return Optional.empty();
        return Optional.of(new CarpenterShopPanel(level, pos));
    }

    /** A two-block table names its halves by a {@code model} property; the plate stands on the {@code main} one. */
    private static boolean mainHalf(BlockState state) {
        for (Property<?> p : state.getProperties()) {
            if (p.getName().equals("model")) return valueName(state, p).equals("main");
        }
        return true;
    }

    private static <T extends Comparable<T>> String valueName(BlockState state, Property<T> p) { return p.getName(state.getValue(p)); }

    /** A table broken takes its cell's panel away, for both halves (the other half goes with it). */
    private static void broken(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !e.getState().is(HUB)) return;
        CellHost.clear(level.getChunkAt(e.getPos()), e.getPos());
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos next = e.getPos().relative(d);
            if (level.getBlockState(next).is(HUB)) CellHost.clear(level.getChunkAt(next), next);
        }
    }

    private Workshop.Layout room() {
        if (room == null) room = CarpenterShop.room(level, pos);
        return room;
    }

    /** The cells of the room holding {@code kind}, in the scan's order. */
    private List<BlockPos> cells(String kind) {
        List<BlockPos> out = new ArrayList<>();
        for (Map.Entry<Pos, Set<String>> e : room().blocks().entrySet()) {
            if (e.getValue().contains(kind)) out.add(new BlockPos(e.getKey().x(), e.getKey().y(), e.getKey().z()));
        }
        return out;
    }

    /** The grid stations the shop serves. */
    private List<CraftingStumpBlockEntity> stations() {
        List<CraftingStumpBlockEntity> out = new ArrayList<>();
        for (BlockPos p : cells(CarpenterShop.GRID)) if (level.getBlockEntity(p) instanceof CraftingStumpBlockEntity s) out.add(s);
        return out;
    }

    @Override
    public Component name() { return Component.translatable(KEY + "name"); }

    @Override
    public MachinePanel.Era era() { return MachinePanel.Era.HEARTH; }

    @Override
    protected Optional<BlockPlates.Placing> plateAt() {
        return Optional.of(BlockPlates.Placing.onSide(level.getBlockState(pos), Direction.NORTH, FRONT));
    }

    @Override
    public List<MachinePanel.Gauge> gauges() {
        List<CraftingStumpBlockEntity> stations = stations();
        int shelves = cells(WorkshopScanner.STORAGE).size(), max = WorkshopDomains.INSTANCE.get(CarpenterShop.DOMAIN).maxBlocks();
        ItemStack icon = stations.isEmpty() ? new ItemStack(Items.CRAFTING_TABLE) : new ItemStack(stations.get(0).getBlockState().getBlock());
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FILL, icon.getItem(), Math.min(1f, stations.size() / 4f), String.valueOf(stations.size()), "", KEY + "gauge.stations"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.CHEST, Math.min(1f, shelves / 8f), String.valueOf(shelves), "", KEY + "gauge.shelves"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.OAK_PLANKS, Math.min(1f, room().size() / (float) Math.max(1, max)),
                        room().size() + "/" + max, "", KEY + "gauge.room"));
    }

    @Override
    public MachinePanel.State state() {
        List<CraftingStumpBlockEntity> stations = stations();
        for (CraftingStumpBlockEntity s : stations) {
            if (!s.result().isEmpty())
                return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.laid", s.result().getHoverName()))
                        .pointing(s.getBlockPos(), s.result().copy());
        }
        if (stations.isEmpty())
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, Component.translatable(KEY + "why.no_station"))
                    .pointing(pos, new ItemStack(Items.CRAFTING_TABLE));
        int shelves = cells(WorkshopScanner.STORAGE).size();
        if (shelves == 0)
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, Component.translatable(KEY + "why.no_shelf")).pointing(pos, new ItemStack(Items.CHEST));
        return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "why.lends", shelves, stations.size()));
    }

    /** Each station's last recipe, in the stations' order; a station with none is left out. */
    private List<Listed> listed() {
        List<Listed> out = new ArrayList<>(LISTED);
        for (CraftingStumpBlockEntity s : stations()) {
            if (out.size() >= LISTED) break;
            ResourceLocation id = s.last();
            if (id == null) continue;
            level.getRecipeManager().byKey(id).ifPresent(h -> out.add(new Listed(s, id, h.value().getResultItem(level.registryAccess()).copy())));
        }
        return out;
    }

    private record Listed(CraftingStumpBlockEntity station, ResourceLocation recipe, ItemStack result) {}

    @Override
    public MachinePanel.Recipe recipe() {
        List<ItemStack> queue = listed().stream().map(Listed::result).toList();
        return queue.isEmpty() ? MachinePanel.Recipe.NONE : new MachinePanel.Recipe(queue, false);
    }

    /** A click on a station's last recipe lays one set of it out on that station's bare grid. */
    @Override
    public boolean act(ServerPlayer player, String action, String arg, int value) {
        List<Listed> listed = listed();
        if (!MachinePanels.PICK.equals(action) || value < 0 || value >= listed.size()) return false;
        Listed l = listed.get(value);
        boolean laid = l.station().gridEmpty() && RecipeRack.layOut(player, l.station(), l.recipe(), 1) > 0;
        if (!laid) Cue.no(player, l.station().getBlockPos(), Why.MISSING);
        return laid;
    }
}
