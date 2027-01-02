package com.cybersicilian.exile_core.greenhouse;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile.rules.Greenhouse;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.TransferSlot;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The formed greenhouse (#2381): it holds a climate ({@link Greenhouse}). Fuel used on the {@code stove} part burns
 * for a while; the burn is a deadline in the machine's data ({@link #BURNS_UNTIL}). The {@code vent} is a kept
 * trapdoor the player opens by hand; the {@code cistern} is a kept cauldron that waters the beds. Later rungs (Act 6
 * lamps, Act 7 sealed and clean) are judged from the house's own beds and doors ({@link GreenhouseParts}); the Act 9
 * hydroponic trays stand in its beds ({@link HydroponicLoop}).
 *
 * <p>Panel (#2582): the stove is the control part, its plate the held climate and the burn ({@link GreenhousePanel}).
 * The master tends the beds, refreshes climate readings and applies settings ({@link GreenhousePanel#apply}, every
 * {@link GreenhousePanel#CHECK_TICKS}) and keep the plate current: Hold or the redstone rule banks the stove, Vent
 * opens or shuts the roof.
 */
final class GreenhouseBehaviour implements FormedBehaviour, MachinePanelSource {
    /** Game time the stove's burn ends, in {@link FormedMachine#data()} (the renderer may draw the fire from it). */
    static final String BURNS_UNTIL = "burns_until";
    static final String STOVE = "stove", VENT = "vent", DOOR = "door";

    /** Read at rest while a player looks (cue/Tell, #2624): the stove shows how much burn it holds and asks for fuel while it has room, as a click shows. */
    @Override
    public Tell tell(FormedMachine m, String part) {
        if (!STOVE.equals(part)) return null;
        long left = Math.max(0, m.data().getLong(BURNS_UNTIL) - m.level().getGameTime());
        ItemStack charcoal = new ItemStack(net.minecraft.world.item.Items.CHARCOAL);
        Tell.Dial dial = Tell.Dial.of(Cue.Gauge.FUEL, left / (double) Greenhouse.MAX_BURN_TICKS, charcoal);
        int load = Greenhouse.fuelToFill(left, Greenhouse.burnTicks(FuelTable.energy(charcoal), beds(m)));   // the whole stoke (#2824)
        return left >= Greenhouse.MAX_BURN_TICKS ? Tell.Reading.of(dial)
                : Tell.Reading.of(dial, com.cybersicilian.exile_core.work.Step.Load.batchOf("fuel", FuelTable::burnable, load, charcoal));
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!STOVE.equals(part) || !FuelTable.burnable(stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel level)) return ItemInteractionResult.SUCCESS;
        int energy = FuelTable.energy(stack);
        long now = level.getGameTime(), until = m.data().getLong(BURNS_UNTIL);
        if (energy <= 0 || until - now >= Greenhouse.MAX_BURN_TICKS) {
            // Won't burn: the knock. Stoked full: a full fuel dial (docs/feedback.md).
            if (player instanceof ServerPlayer server) {
                if (energy <= 0) Cue.no(server, hit.getBlockPos(), Why.WRONG_TOOL);
                else Cue.glance(server, hit.getBlockPos(), Cue.Gauge.FUEL, 1.0, stack);
            }
            return ItemInteractionResult.CONSUME;
        }
        var offered = stack.copyWithCount(1);
        int before = stack.getCount();
        FuelTable.consume(player, stack);
        if (stack.getCount() < before) fire(m, offered);
        stoke(m, level, Greenhouse.stoke(now, until, Greenhouse.burnTicks(energy, beds(m))));
        level.playSound(null, m.controllerPos(), SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 1.0f, 0.9f);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (Math.floorMod(m.level().getGameTime() + m.controllerPos().asLong(), GreenhousePanel.CHECK_TICKS) == 0) GreenhousePanel.apply(m);
        if (Math.floorMod(m.level().getGameTime() + m.controllerPos().asLong(), HydroponicLoop.FEED_TICKS) == 0 && MachineSettings.running(m)) HydroponicLoop.tick(m);   // Act 9 trays (#2348)
        if (Math.floorMod(m.level().getGameTime() + m.controllerPos().asLong(), GreenhouseParts.TICKS) == 0) GreenhouseParts.tick(m);   // cistern, stove smoke
        if (m.level() instanceof ServerLevel level && MachineSettings.running(m)) GreenhouseHub.get().tick(m, level);   // the breeding hub (#2678)
    }

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        List<MachinePanel.Gauge> hub = GreenhouseHub.get().gauges(m);
        if (hub.isEmpty()) return GreenhousePanel.gauges(m);
        List<MachinePanel.Gauge> out = new java.util.ArrayList<>(GreenhousePanel.gauges(m));
        out.addAll(hub);
        return out;
    }

    /** The climate's state; while the climate is fine, a stopped breeding job says why first (#2678). */
    @Override
    public MachinePanel.State state(FormedMachine m) {
        MachinePanel.State climate = GreenhousePanel.state(m);
        if (!MachineSettings.running(m) || climate.kind() != MachinePanel.Kind.WORKING && climate.kind() != MachinePanel.Kind.IDLE) return climate;
        MachinePanel.State stopped = GreenhouseHub.get().stopped(m);
        return stopped == null ? climate : stopped;
    }

    @Override
    public MachinePanel.Recipe recipe(FormedMachine m) { return GreenhouseHub.get().recipe(m); }

    @Override
    public List<MachinePanel.Job> jobs(FormedMachine m) { return GreenhouseHub.get().jobs(m); }

    @Override
    public MachinePanel.Flow flow(FormedMachine m) { return GreenhousePanel.flow(m); }

    @Override
    public List<MachineSettings.Def> settings() { return GreenhousePanel.SETTINGS; }

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) {
        return GreenhouseHub.get().act(m, player, action, arg, value) || GreenhousePanel.act(this, m, player, action);
    }

    @Override
    public void formed(FormedMachine m) {
        if (m.level() instanceof ServerLevel level) GreenhouseIndex.get(level).put(house(m, m.data().getLong(BURNS_UNTIL)));
    }

    @Override
    public void unforming(FormedMachine m) {
        if (m.level() instanceof ServerLevel level) GreenhouseIndex.get(level).remove(m.controllerPos());
    }

    /** Sets the stove's burn on the machine and in the index. */
    private static void fire(FormedMachine m, ItemStack paid) {
        MachineActivity.emit(m, "house_fuel", 24, null, m.controllerPos(), paid, paid.getCount(), -1, 0);
        ProcessWork.commit(m, 24, new ProcessWork.Batch().add(paid), new ProcessWork.Batch(), ProcessWork.Destination.EFFECT);
    }

    static void stoke(FormedMachine m, ServerLevel level, long until) {
        m.data().putLong(BURNS_UNTIL, until);
        m.changed();
        GreenhouseIndex index = GreenhouseIndex.get(level);
        GreenhouseIndex.House h = index.of(m.controllerPos());
        index.put(h == null ? house(m, until) : h.withBurn(until));
    }

    /** The climate a house holds at {@code pos} now. */
    static RoomClimate.Reading held(ServerLevel level, GreenhouseIndex.House h, BlockPos pos) {
        boolean lit = level.getGameTime() < h.burnsUntil()
                || com.cybersicilian.exile_core.skills.FarmPerks.hotCompostNear(level, h.beds());
        return Greenhouse.hold(RoomClimates.outdoor(level, pos), lit, ventOpen(level, h), RoomClimates.sunNow(level, pos));
    }

    /** A vent is open when its trapdoor is, or when it is gone (a hole in the roof). */
    static boolean ventOpen(ServerLevel level, GreenhouseIndex.House h) {
        for (BlockPos v : h.vents()) {
            if (!level.isLoaded(v)) continue;
            BlockState s = level.getBlockState(v);
            if (!s.hasProperty(BlockStateProperties.OPEN) || s.getValue(BlockStateProperties.OPEN)) return true;
        }
        return false;
    }

    private static GreenhouseIndex.House house(FormedMachine m, long burnsUntil) {
        List<BlockPos> beds = m.layout().interior().stream().map(c -> at(m, c)).toList();
        BoundingBox box = BoundingBox.encapsulatingPositions(beds).orElseGet(() -> new BoundingBox(m.controllerPos()));
        List<BlockPos> vents = m.layout().cellsOf(VENT).stream().map(m::worldPos).toList();
        return new GreenhouseIndex.House(m.controllerPos().immutable(), box, burnsUntil, vents);
    }

    /** Bed columns the stove warms: the interior's footprint. */
    static int beds(FormedMachine m) {
        return (int) m.layout().interior().stream().mapToLong(c -> (long) c.dx() << 32 | (c.dz() & 0xFFFFFFFFL)).distinct().count();
    }

    private static BlockPos at(FormedMachine m, MultiblockPattern.Cell c) { return m.controllerPos().offset(c.dx(), c.dy(), c.dz()); }

    /** A pipe cannot return a fuel container to its owner. Accept solid fuels and consume only complete charges. */
    static IItemHandler fuel(FormedMachine m, ServerLevel level) {
        return TransferSlot.inlet(s -> FuelTable.burnable(s) && !s.hasCraftingRemainingItem() && FuelTable.energy(s) > 0,
                (offered, simulate) -> {
                    if (!MachineSettings.running(m) || m.data().getLong(GreenhousePanel.BANKED) > 0) return;
                    long now = level.getGameTime(), until = m.data().getLong(BURNS_UNTIL);
                    long left = Math.max(0, until - now);
                    long burn = Math.min(Greenhouse.MAX_BURN_TICKS, Greenhouse.burnTicks(FuelTable.energy(offered), beds(m)));
                    if (burn <= 0 || left + burn > Greenhouse.MAX_BURN_TICKS) return;
                    var paid = offered.split(1);
                    if (!simulate) {
                        fire(m, paid);
                        stoke(m, level, Greenhouse.stoke(now, until, burn));
                    }
                });
    }
}
