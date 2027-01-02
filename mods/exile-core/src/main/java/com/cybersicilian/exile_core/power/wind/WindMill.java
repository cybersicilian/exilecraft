package com.cybersicilian.exile_core.power.wind;

import com.cybersicilian.exile_core.multiblock.form.Bays;
import com.cybersicilian.exile_core.multiblock.form.Fittings;
import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * The legacy formed tower windmill (docs/windmills.md). Ordinary Create bearings remain independent. The
 * tower ({@code exile/multiblocks/windmill.json}) keeps Create's windmill bearing in its cap as the windshaft; the
 * sails are the mill's own model on it, turning while it works. Its verb: set the cloth to the wind. Reefed gives
 * {@link #REEFED_RPM}, full {@link #FULL_RPM}, furled stops it; rain blows {@link #RAIN} times as hard, a thunderstorm
 * {@link #STORM} times, and a storm in full cloth tears it back to reefed. The sails need open sky over the windshaft
 * and a clear disc {@link #SWEEP} blocks round it in front of the cap; Run/Hold on the panel is the brake. The speed
 * reaches Create through {@link WindShafts}: Create's own stress figure for the bearing times this speed. Speed
 * upgrades against the tower (the rule every multiblock follows, docs/plans/multiblock-upgrades.md) turn the sails
 * faster, ceiling and all, by the same reciprocal a job's time shrinks by; the other upgrade stats have nothing to act
 * on in a mill (no fuel, no store, one windshaft).
 */
public final class WindMill implements FormedBehaviour, MachinePanelSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "windmill");
    static final String WINDSHAFT = "windshaft", PLATE = "plate", CAP = "cap";
    static final String RPM = "rpm", PERIOD = "period";
    static final String KEY = "exile_core.windmill.panel.";
    static final float REEFED_RPM = 4f, FULL_RPM = 8f, RAIN = 1.5f, STORM = 2f, TOP_RPM = 16f;
    /** The sails' reach from the windshaft, in blocks: the model's 24 pixels at scale 3. */
    static final double SWEEP = 4.5;
    static final int CHECK_TICKS = 20;
    /** The cloth on the sails: reefed (0, the default), full (1) or furled (2). */
    static final MachineSettings.Def CLOTH = new MachineSettings.Def("cloth", Items.WHITE_WOOL, KEY + "cloth", 3);
    static final int REEFED = 0, FULL = 1, FURLED = 2;
    static final List<MachineSettings.Def> SETTINGS = List.of(CLOTH, MachineSettings.RUN, MachineSettings.REDSTONE);
    static final WindMill INSTANCE = new WindMill();

    private WindMill() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) { FormBehaviours.register(ID, INSTANCE); }
    }

    /** Why the sails stand still, or null while the wind may turn them. */
    enum Halt { BRAKE, SHAFT, SKY, SWEEP, FURLED }

    /** One look at the mill: its speed, the wind, and what stops it (with where, for the panel's pointer). */
    record Reading(float rpm, float wind, @Nullable Halt halt, @Nullable BlockPos at) {}

    /** The windshaft cell, where Create's bearing is kept. */
    static Optional<BlockPos> shaft(FormedMachine m) {
        for (FormLayout.PartCell c : m.layout().kept()) if (WINDSHAFT.equals(c.part())) return Optional.of(m.worldPos(c));
        return Optional.empty();
    }

    /** The way the mill faces: the pattern's south, turned with the machine. */
    static Direction front(FormedMachine m) {
        Direction d = Direction.SOUTH;
        for (int i = 0; i < Math.floorMod(m.rotation(), 4); i++) d = d.getClockWise();
        return d;
    }

    /** How hard the wind blows on sails under open sky: 1 calm, {@link #RAIN} in rain, {@link #STORM} in a storm. */
    static float wind(Level level, BlockPos hub) {
        if (!level.canSeeSky(hub)) return 0f;
        return Sky.thunderingNear(level, hub) ? STORM : Sky.rainingNear(level, hub) ? RAIN : 1f;
    }

    /** The first block standing in the sails' disc in front of the windshaft, or null when it is clear. */
    @Nullable
    static BlockPos sweepBlocked(Level level, BlockPos shaft, Direction front) {
        return sweepBlocked(level, shaft, front, SWEEP);
    }

    private static BlockPos sweepBlocked(Level level, BlockPos shaft, Direction front, double radius) {
        BlockPos hub = shaft.relative(front);
        Direction side = front.getClockWise();
        int r = (int) Math.ceil(radius);
        for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) {
            if (a * a + b * b > radius * radius) continue;
            BlockPos p = hub.relative(side, a).above(b);
            if (!level.isLoaded(p)) return p;
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && !s.canBeReplaced()) return p;
        }
        return null;
    }

    static Reading read(FormedMachine m) {
        Level level = m.level();
        BlockPos shaft = shaft(m).orElse(null);
        Direction front = front(m);
        if (shaft == null) return new Reading(0, 0, Halt.SHAFT, m.controllerPos());
        BlockState s = level.getBlockState(shaft);
        if (!s.hasProperty(BlockStateProperties.FACING) || s.getValue(BlockStateProperties.FACING) != front) return new Reading(0, 0, Halt.SHAFT, shaft);
        float wind = wind(level, shaft.relative(front).above());
        if (!MachineSettings.running(m)) return new Reading(0, wind, Halt.BRAKE, null);
        var brake = Fittings.fitted(m, "brake").orElse(null);
        if (brake != null && level.getBlockState(brake.at()).getOptionalValue(BlockStateProperties.POWERED).orElse(false))
            return new Reading(0, wind, Halt.BRAKE, brake.at());
        if (wind <= 0) return new Reading(0, 0, Halt.SKY, shaft);
        int frames = Bays.count(m);
        BlockPos blocked = sweepBlocked(level, shaft, front, SWEEP + frames);
        if (blocked != null) return new Reading(0, wind, Halt.SWEEP, blocked);
        int cloth = MachineSettings.get(m, CLOTH);
        if (cloth == FURLED) return new Reading(0, wind, Halt.FURLED, null);
        float faster = (float) (1 / upgrades(m).workTime());   // speed upgrades: 1 bare, 2 at +100% speed
        faster *= (1 + frames * .25f) * (1 + Bays.count(m, "tower") * .1f);
        float rpm = Math.min(TOP_RPM * faster, (cloth == FULL ? FULL_RPM : REEFED_RPM) * wind * faster);
        return new Reading(rpm, wind, null, null);
    }

    /** The upgrades on the tower; none off the server (the panel reads them there). */
    static UpgradeStats upgrades(FormedMachine m) { return MachinePanels.upgrades(m).stats(); }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        if (Math.floorMod(level.getGameTime() + m.controllerPos().asLong(), CHECK_TICKS) != 0) return;
        if (Sky.thunderingNear(level, m.controllerPos()) && MachineSettings.get(m, CLOTH) == FULL && read(m).halt() == null) {
            MachineSettings.set(m, CLOTH, REEFED);   // a storm in full cloth tears it back to reefed
            level.playSound(null, shaft(m).orElse(m.controllerPos()), SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 1.2f, 0.6f);
        }
        Reading r = read(m);
        shaft(m).ifPresent(p -> {
            WindShafts.set(level, p, r.rpm());
            // An operator can take over an already running mill.
            if (r.rpm() > 0) com.cybersicilian.exile_core.progress.OperatorCredit.produced(m);
        });
        float was = m.data().getFloat(RPM);
        float scale = (float) ((SWEEP + Bays.count(m)) / SWEEP);
        boolean changed = WindMotion.sample(m, r);
        if (!changed && was == r.rpm() && scale == m.data().getFloat("signature_scale")) return;
        m.data().putFloat("signature_scale", scale);
        m.data().putFloat(RPM, r.rpm());
        m.data().putInt(PERIOD, r.rpm() > 0 ? Math.round(1200f / r.rpm()) : 0);   // ticks a turn of the sails
        if (was == 0 && r.rpm() > 0) MachineRecord.add(m, 1);
        m.changed();
    }

    @Override
    public void formed(FormedMachine m) {
        m.data().putFloat(RPM, 0f);
        m.data().putInt(PERIOD, 0);
    }

    @Override
    public void unforming(FormedMachine m) {
        shaft(m).ifPresent(p -> WindShafts.clear(m.level(), p));
        m.data().remove(RPM);
        m.data().remove(PERIOD);
        m.data().remove("sail_pose");
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** At rest the plate and the cap show how fast the sails turn. */
    @Override
    public Tell tell(FormedMachine m, String part) {
        if (!PLATE.equals(part) && !CAP.equals(part)) return null;
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FILL, m.data().getFloat(RPM) / TOP_RPM, new ItemStack(Items.WHITE_WOOL)));
    }

    // ---- Panel and plate -----------------------------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        Reading r = read(m);
        String wind = r.wind() <= 0 ? "still" : r.wind() >= STORM ? "storm" : r.wind() >= RAIN ? "rain" : "calm";
        return List.of(
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.WHITE_WOOL, r.rpm() / TOP_RPM, Integer.toString(Math.round(r.rpm())),
                        KEY + "unit.rpm", KEY + "gauge.sails"),
                new MachinePanel.Gauge(Cue.Gauge.FILL, Items.FEATHER, r.wind() / STORM, Component.translatable(KEY + "wind." + wind).getString(),
                        "", KEY + "gauge.wind"));
    }

    @Override
    public MachinePanel.State state(FormedMachine m) {
        Reading r = read(m);
        if (r.halt() == null)
            return MachinePanel.State.of(MachinePanel.Kind.WORKING, Component.translatable(KEY + "why.turning", Math.round(r.rpm())));
        return switch (r.halt()) {
            case BRAKE -> r.at() == null ? MachineSettings.stopped(m)
                    : MachinePanel.State.of(MachinePanel.Kind.IDLE, why("brake")).pointing(r.at(), ItemStack.EMPTY);
            case FURLED -> MachinePanel.State.of(MachinePanel.Kind.IDLE, why("furled"));
            case SHAFT -> MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("shaft")).pointing(r.at(), ItemStack.EMPTY);
            case SKY -> MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("sky")).pointing(r.at(), ItemStack.EMPTY);
            case SWEEP -> MachinePanel.State.of(MachinePanel.Kind.BLOCKED, why("sweep")).pointing(r.at(), ItemStack.EMPTY);
        };
    }

    @Override
    public List<MachineSettings.Def> settings() { return SETTINGS; }

    @Override
    public Optional<BlockPos> workCell(FormedMachine m) { return Optional.empty(); }   // the wind works it, not hands

    @Override
    public boolean act(FormedMachine m, ServerPlayer player, String action, String arg, int value) { return false; }

    private static Component why(String id) { return Component.translatable(KEY + "why." + id); }
}
