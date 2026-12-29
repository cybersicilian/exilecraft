package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.CampRules;
import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.StageBoard;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tells;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.CellHost;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.process.hub.HubBoard;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The textile room's panel (#2676): its hub is Chipped's loom table, a block with no block entity, so its panel state
 * and plate live in the chunk ({@link CellHost}). The plate on the table's front shows the racks in use, the best drying
 * rate among them and the jobs. The Recipe band lists what the room's shelves can be hung into (leather, rawhide, a
 * rug), a click queuing one hide ({@link TextileHub#pick}); the Jobs band shows every hide, the hub's and the hand's,
 * with each drying chip's time left and rate. A loom with work under way is kept in its level's list ({@link Busy}) and
 * ticked there, so the courier keeps carrying while nobody watches, in loaded chunks only. Found by a
 * {@link MachineHost.Resolver} on the {@code exile_core:workshop/textile/loom} tag, so Chipped's classes are never named.
 * Also registers every drying rack's look-at ({@link DryingRacks#tell}).
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class TextilePanel extends CellHost {
    static final String KEY = "exile_core.textile.panel.";
    static final TagKey<Block> HUB = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "workshop/" + TextileRoom.DOMAIN + "/" + TextileRoom.LOOM));
    /** A plate on the table's front, as the carpenter's table has. */
    static final MachinePlates.Mount FRONT = new MachinePlates.Mount(0.6f, 0f, 0f);

    private TextilePanel(Level level, BlockPos pos) { super(level, pos); }

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        e.enqueueWork(() -> {
            MachinePanels.addHost(TextilePanel::at);
            Tells.source(DryingRacks.RACKS, DryingRacks::tell);
        });
        NeoForge.EVENT_BUS.addListener(TextilePanel::broken);
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post ev) -> {
            if (ev.getLevel() instanceof ServerLevel level) tickAll(level);
        });
    }

    /** The finder: a loom table (its main half) at {@code pos}. */
    static Optional<MachineHost> at(ServerLevel level, BlockPos pos) {
        return isLoom(level, pos) ? Optional.of(new TextilePanel(level, pos)) : Optional.empty();
    }

    private static boolean isLoom(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(HUB) && CellHost.mainHalf(level.getBlockState(pos));
    }

    /** A loom broken takes its cell's panel away, both halves; its hides stay where they are. */
    private static void broken(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !e.getState().is(HUB)) return;
        CellHost.clear(level.getChunkAt(e.getPos()), e.getPos());
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos next = e.getPos().relative(d);
            if (level.getBlockState(next).is(HUB)) CellHost.clear(level.getChunkAt(next), next);
        }
    }

    /** The hub's own tag in the panel data. */
    private CompoundTag hub() {
        CompoundTag data = data();
        if (!data.contains(TextileHub.TAG, Tag.TAG_COMPOUND)) data.put(TextileHub.TAG, new CompoundTag());
        return data.getCompound(TextileHub.TAG);
    }

    private ServerLevel server() { return (ServerLevel) level; }

    // --- the ticker ----------------------------------------------------------------------------------------------

    /** Every busy loom in {@code level}, one tick each; a loom with nothing under way (or gone) leaves the list. */
    private static void tickAll(ServerLevel level) {
        Busy busy = Busy.of(level);
        if (busy.looms.isEmpty()) return;
        for (BlockPos pos : List.copyOf(busy.looms)) {
            if (!level.isLoaded(pos)) continue;
            if (!isLoom(level, pos)) {
                busy.remove(pos);
                continue;
            }
            TextilePanel host = new TextilePanel(level, pos);
            CompoundTag hub = host.hub();
            if (TextileHub.tick(level, pos, hub)) host.changed();
            if (Math.floorMod(level.getGameTime() + pos.asLong(), MachinePlates.REFRESH_TICKS) == 0) host.refreshPlate();
            if (!TextileHub.busy(hub)) busy.remove(pos);
        }
    }

    /** The looms of a level with work under way, saved with the level so a carry resumes after a restart. */
    static final class Busy extends SavedData {
        private static final String NAME = ExileCore.MODID + "_textile_hubs";
        final Set<BlockPos> looms = new LinkedHashSet<>();

        static Busy of(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Busy::new, Busy::load, null), NAME);
        }

        void add(BlockPos pos) {
            if (looms.add(pos.immutable())) setDirty();
        }

        void remove(BlockPos pos) {
            if (looms.remove(pos)) setDirty();
        }

        static Busy load(CompoundTag tag, HolderLookup.Provider provider) {
            Busy b = new Busy();
            for (Tag t : tag.getList("looms", Tag.TAG_LONG)) b.looms.add(BlockPos.of(((LongTag) t).getAsLong()));
            return b;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
            ListTag list = new ListTag();
            for (BlockPos p : looms) list.add(LongTag.valueOf(p.asLong()));
            tag.put("looms", list);
            return tag;
        }
    }

    // --- the panel -----------------------------------------------------------------------------------------------

    @Override
    public Component name() { return Component.translatable(KEY + "name"); }

    @Override
    public MachinePanel.Era era() { return MachinePanel.Era.HEARTH; }

    @Override
    protected Optional<BlockPlates.Placing> plateAt() {
        return Optional.of(BlockPlates.Placing.onSide(level.getBlockState(pos), Direction.NORTH, FRONT));
    }

    /** Racks in use of all; the best rate among the racks with a hide drying (else among all); the jobs. */
    @Override
    public List<MachinePanel.Gauge> gauges() {
        List<DryingRacks.Rack> racks = TextileHub.racks(server(), pos);
        int used = (int) racks.stream().filter(r -> !r.empty()).count();
        double best = racks.stream().filter(r -> !r.empty() && !r.wet()).mapToDouble(DryingRacks.Rack::rate).max()
                .orElse(racks.stream().filter(r -> !r.wet()).mapToDouble(DryingRacks.Rack::rate).max().orElse(0));
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FILL, DryingRacks.icon().getItem(), racks.isEmpty() ? 0f : used / (float) racks.size(),
                        used + "/" + racks.size(), "", KEY + "gauge.racks"),
                new MachinePanel.Gauge(Cue.Gauge.TIME, Items.SUNFLOWER, (float) (best / CampRules.MAX_RATE),
                        racks.isEmpty() ? "-" : DryingRacks.rateFigure(best), "", KEY + "gauge.rate"),
                HubBoard.gauge(TextileHub.entries(server(), pos, hub())));
    }

    @Override
    public MachinePanel.State state() {
        List<StageBoard.Entry<TextileHub.Hide>> entries = TextileHub.entries(server(), pos, hub());
        StageBoard.Row<TextileHub.Hide> stopped = HubBoard.firstStopped(entries);
        if (stopped != null)
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, HubBoard.why(stopped)).pointing(stopped.key().at(), stopped.key().input());
        if (TextileHub.racks(server(), pos).isEmpty())
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, Component.translatable(KEY + "why.no_rack")).pointing(pos, DryingRacks.icon());
        long drying = entries.stream().filter(e -> !e.job().finished() && !e.job().at(ProcessJob.Kind.COLLECT)).count();
        if (drying > 0) return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.drying", drying));
        return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable(KEY + "why.idle"));
    }

    /** What the shelves can be hung into now, one card per product, its count how many can start. */
    @Override
    public MachinePanel.Recipe recipe() {
        List<ItemStack> queue = new ArrayList<>();
        for (TextileHub.Pick p : TextileHub.picks(server(), pos)) queue.add(p.product().copy());
        return queue.isEmpty() ? MachinePanel.Recipe.NONE : new MachinePanel.Recipe(queue, false, true);
    }

    @Override
    public List<MachinePanel.Job> jobs() { return TextileHub.jobs(server(), pos, hub()); }

    /** A click on a card queues one hide of it; the loom joins its level's busy list. */
    @Override
    public boolean act(ServerPlayer player, String action, String arg, int value) {
        if (!MachinePanels.PICK.equals(action)) return false;
        if (!TextileHub.pick(server(), pos, hub(), value, player.getUUID())) {
            Cue.no(player, pos, Why.MISSING);
            return false;
        }
        Busy.of(server()).add(pos);
        changed();
        return true;
    }
}
