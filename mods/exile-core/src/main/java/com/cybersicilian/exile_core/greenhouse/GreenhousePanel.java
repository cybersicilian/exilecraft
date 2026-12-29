package com.cybersicilian.exile_core.greenhouse;

import com.cybersicilian.exile.rules.Greenhouse;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The formed greenhouse's panel and plate (#2582): the climate it holds over the beds (warmth and humidity) and the
 * stove's burn on the plate; the stove's fuel in Flow, where a right-click stokes it with the main-hand fuel. Settings:
 * Run/Hold and redstone bank the stove (its burn kept, the fire out) and light it again with what was banked; Vent
 * opens or shuts the roof's trapdoors. The cistern's water is the fourth gauge; dry beds with the cistern empty read
 * starved, pointing at it. {@link #apply} makes the settings true in the world; the stove's plate is the
 * control part. Server side.
 */
final class GreenhousePanel {
    static final String KEY = "exile_core.greenhouse.panel.";
    /** The roof vent from the panel: shut (0) or open (1). A hand on the trapdoor still works; the panel follows it. */
    static final MachineSettings.Def VENT = new MachineSettings.Def("vent", Items.OAK_TRAPDOOR, KEY + "vent", 2);
    static final List<MachineSettings.Def> SETTINGS = List.of(MachineSettings.RUN, MachineSettings.REDSTONE, VENT);
    /** Burn ticks kept while the stove is banked, and the vent option last put into the world. */
    static final String BANKED = "banked", VENT_SET = "vent_set";
    /** How often the settings are made true in the world. */
    static final int CHECK_TICKS = 10;
    /** The warmth dial's span, °C: frost at its foot, too hot near its top. */
    private static final double DIAL_LOW = -10, DIAL_HIGH = 35;
    /** The trays' water dial reads full at this many mB: a Create fluid tank's 8 buckets. */
    private static final int TANK_SCALE_MB = 8000;

    private GreenhousePanel() {}

    /** Banks or relights the stove by Run/Hold and redstone, and moves the vents when the Vent setting changed. */
    static void apply(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        CompoundTag data = m.data();
        long now = level.getGameTime(), until = data.getLong(GreenhouseBehaviour.BURNS_UNTIL), banked = data.getLong(BANKED);
        boolean running = MachineSettings.running(m);
        if (!running && until > now) {
            data.putLong(BANKED, banked + until - now);
            GreenhouseBehaviour.stoke(m, level, now);
        } else if (running && banked > 0) {
            data.remove(BANKED);
            GreenhouseBehaviour.stoke(m, level, now + banked);
            level.playSound(null, m.controllerPos(), SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 1.0f, 0.9f);
        }
        GreenhouseIndex.House h = GreenhouseIndex.get(level).of(m.controllerPos());
        if (h == null) return;
        int want = MachineSettings.get(m, VENT);
        if (!data.contains(VENT_SET)) {   // first look: the setting takes the vents as they stand
            want = GreenhouseBehaviour.ventOpen(level, h) ? 1 : 0;
            MachineSettings.set(m, VENT, want);
        } else if (data.getInt(VENT_SET) != want) {
            for (BlockPos v : h.vents()) {
                if (!level.isLoaded(v)) continue;
                BlockState s = level.getBlockState(v);
                if (!s.hasProperty(BlockStateProperties.OPEN)) continue;
                level.setBlock(v, s.setValue(BlockStateProperties.OPEN, want == 1), Block.UPDATE_ALL);
                level.playSound(null, v, want == 1 ? SoundEvents.WOODEN_TRAPDOOR_OPEN : SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1f, 1f);
            }
        } else {
            return;
        }
        data.putInt(VENT_SET, want);
        m.changed();
    }

    /** The climate's gauges, then the hydroponic loop's where trays stand in the beds (#2609). */
    static List<MachinePanel.Gauge> gauges(FormedMachine m) {
        List<MachinePanel.Gauge> climate = climateGauges(m);
        if (!(m.level() instanceof ServerLevel level)) return climate;
        HydroponicLoop.Reading loop = HydroponicLoop.read(m, level);
        if (loop.trays() == 0) return climate;
        List<MachinePanel.Gauge> out = new ArrayList<>(climate);
        out.add(new MachinePanel.Gauge(Cue.Gauge.LIFE, HydroponicTrays.TRAY_ITEM.get(), loop.dosed() / (float) loop.trays(),
                loop.dosed() + "/" + loop.trays(), "", KEY + "gauge.trays"));
        out.add(new MachinePanel.Gauge(Cue.Gauge.WATER, Items.WATER_BUCKET, Math.min(1f, loop.waterMb() / (float) TANK_SCALE_MB),
                Integer.toString(loop.waterMb()), "exile_core.machine.unit.mb", KEY + "gauge.tray_water"));
        out.add(new MachinePanel.Gauge(Cue.Gauge.FILL, Items.BONE_MEAL, Math.min(1f, loop.fertiliser() / 64f),
                Integer.toString(loop.fertiliser()), "", KEY + "gauge.fertiliser"));
        return out;
    }

    private static List<MachinePanel.Gauge> climateGauges(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return List.of();
        GreenhouseIndex.House h = GreenhouseIndex.get(level).of(m.controllerPos());
        if (h == null) return List.of();
        RoomClimate.Reading r = GreenhouseBehaviour.held(level, h, beds(h));
        long left = Math.max(0, h.burnsUntil() - level.getGameTime());
        float warmth = (float) Math.max(0, Math.min(1, (r.tempC() - DIAL_LOW) / (DIAL_HIGH - DIAL_LOW)));
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.HEAT, Items.TORCH, warmth, Long.toString(Math.round(r.tempC())),
                        "exile_core.machine.unit.celsius", KEY + "gauge.warmth"),
                new MachinePanel.Gauge(Cue.Gauge.WATER, Items.WATER_BUCKET, (float) Math.max(0, Math.min(1, r.humidity())),
                        Math.round(r.humidity() * 100) + "%", "", KEY + "gauge.humidity"),
                new MachinePanel.Gauge(Cue.Gauge.FUEL, Items.CHARCOAL, Math.min(1f, left / (float) Greenhouse.MAX_BURN_TICKS),
                        left > 0 ? Tell.Figure.time((int) left) : "-", "", KEY + "gauge.burn"),
                new MachinePanel.Gauge(Cue.Gauge.WATER, Items.CAULDRON, GreenhouseParts.cisternShare(m),
                        Math.round(GreenhouseParts.cisternShare(m) * 100) + "%", "", KEY + "gauge.cistern"));
    }

    static MachinePanel.State state(FormedMachine m) {
        if (!MachineSettings.running(m)) return MachineSettings.stopped(m);
        if (!(m.level() instanceof ServerLevel level)) return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable("exile_core.machine.why.unknown"));
        GreenhouseIndex.House h = GreenhouseIndex.get(level).of(m.controllerPos());
        if (h == null) return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable("exile_core.machine.why.unknown"));
        RoomClimate.Reading r = GreenhouseBehaviour.held(level, h, beds(h));
        BlockPos vent = h.vents().isEmpty() ? m.controllerPos() : h.vents().get(0);
        boolean lit = level.getGameTime() < h.burnsUntil();
        RoomClimate.Warmth warmth = r.warmth();
        if (warmth == RoomClimate.Warmth.HOT) return MachinePanel.State.of(MachinePanel.Kind.HOT, why("hot")).pointing(vent, ItemStack.EMPTY);
        if (m.data().getBoolean(GreenhouseParts.THIRSTY)) {
            BlockPos cistern = GreenhouseParts.cell(m, GreenhouseParts.CISTERN).orElse(m.controllerPos());
            return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("cistern")).pointing(cistern, new ItemStack(Items.WATER_BUCKET));
        }
        MachinePanel.State trays = trayState(m, level);
        if (trays != null) return trays;
        if (Greenhouse.outOfSeason(r)) return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("warm"));
        if (GreenhouseBehaviour.ventOpen(level, h)) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("vent")).pointing(vent, ItemStack.EMPTY);
        if (!lit) return MachinePanel.State.of(MachinePanel.Kind.STARVED, why("stove")).pointing(m.controllerPos(), new ItemStack(Items.CHARCOAL));
        return MachinePanel.State.of(MachinePanel.Kind.WORKING, why("warming"));
    }

    static MachinePanel.Flow flow(FormedMachine m) {
        long until = m.data().getLong(GreenhouseBehaviour.BURNS_UNTIL), banked = m.data().getLong(BANKED);
        long left = Math.max(0, until - m.level().getGameTime()) + banked;
        MachinePanel.Buffer stove = new MachinePanel.Buffer(ItemStack.EMPTY, Math.min(1f, left / (float) Greenhouse.MAX_BURN_TICKS), Cue.Gauge.FUEL.tint, false,
                Component.translatable(KEY + "flow.stove", left > 0 ? Tell.Figure.time((int) Math.min(Integer.MAX_VALUE, left)) : "-"));
        return new MachinePanel.Flow(List.of(stove), 0f, List.of())
                .controls(MachinePanel.Buffer.PUT, 0);
    }

    /** A right-click on the stove's buffer stokes it with the main-hand fuel, as using the fuel on the stove does. */
    static boolean act(GreenhouseBehaviour behaviour, FormedMachine m, ServerPlayer player, String action) {
        if (!MachinePanels.PUT.equals(action)) return false;
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) return false;
        BlockPos stove = m.controllerPos();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(stove), Direction.UP, stove, false);
        return behaviour.use(m, GreenhouseBehaviour.STOVE, player, InteractionHand.MAIN_HAND, held, hit) == ItemInteractionResult.SUCCESS;
    }

    /**
     * What keeps the hydroponic trays from being fed (#2609), pointing at the part to fix: the house not sealed in
     * vacuum (its door), no water in the beds, no fertiliser. Null with no trays or nothing lacking.
     */
    @Nullable
    private static MachinePanel.State trayState(FormedMachine m, ServerLevel level) {
        HydroponicLoop.Reading loop = HydroponicLoop.read(m, level);
        if (loop.trays() == 0) return null;
        BlockPos at = m.layout().cellsOf(GreenhouseBehaviour.DOOR).stream().findFirst().map(m::worldPos).orElse(m.controllerPos());
        return switch (loop.want()) {
            case NONE -> null;
            case SEAL -> MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("trays_seal")).pointing(at, ItemStack.EMPTY);
            case WATER -> MachinePanel.State.of(MachinePanel.Kind.STARVED, why("trays_water")).pointing(m.controllerPos(), new ItemStack(Items.WATER_BUCKET));
            case FERTILISER -> MachinePanel.State.of(MachinePanel.Kind.STARVED, why("trays_fertiliser")).pointing(m.controllerPos(), new ItemStack(Items.BONE_MEAL));
        };
    }

    /** The middle of the beds, where the held climate is read. */
    private static BlockPos beds(GreenhouseIndex.House h) {
        return h.beds().getCenter();
    }

    private static Component why(String id) {
        return Component.translatable(KEY + "why." + id);
    }
}
