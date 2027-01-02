package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.compat.FormedBeams;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.hints.HintTip;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.multiblock.service.ServiceWork;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * The formed rift stabilizer (#2378; docs/progression/acts/act-10-reaches.md § The door): Act 10's door to the Reaches.
 * Four crying-obsidian anchors and an iron lintel frame a window ({@code exile/multiblocks/rift_stabilizer.json}); a
 * rift standing in the window ({@code #exile_frontier:rifts}, #2377) is held open, and a use on the plate sends the
 * player through it to the rift's Reach ({@link Reach#behind}, {@link ReachTravel#enter}). Each crossing pays
 * {@link #CROSS_FE} from the port's beam charge, which an Enderic Laser fills ({@link FormedBeams}). With no rift in
 * the window the stabilizer stands ready and says so; it never makes a rift of its own.
 */
public final class RiftStabilizer implements FormedBehaviour, MachinePanelSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "rift_stabilizer");
    static final String PLATE = "plate";
    /** What a crossing costs: a minute of one fully fed laser. */
    static final long CROSS_FE = 1_200L * LaserPower.LASER_FE_PER_TICK;
    /** The charge the port holds: ten crossings. */
    static final long CHARGE_FE = 10 * CROSS_FE;
    static final String HINT = "exile_frontier:rift_stabilizer";
    static final RiftStabilizer INSTANCE = new RiftStabilizer();

    private RiftStabilizer() {}

    @EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) {
            FormBehaviours.register(ID, INSTANCE);
            FormedBeams.accept(ID, CHARGE_FE);
        }
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level) || !(m instanceof BlockEntity be)
                || Math.floorMod(level.getGameTime() + m.controllerPos().asLong(), 20) != 0) return;
        var target = window(m, level);
        if (report(m, level, target, be, ServiceWork.cost(m, CROSS_FE))) m.changed();
    }

    /** The anchors can settle only around a real, unambiguous natural opening. */
    private static boolean report(FormedMachine m, ServerLevel level, Window target, BlockEntity be, long cost) {
        var sample = new net.minecraft.nbt.CompoundTag();
        long charge = BeamCharge.get(be);
        sample.putLong("charge", charge);
        sample.putLong("limit", CHARGE_FE);
        sample.putLong("cost", cost);
        String status = target.reason();
        if (target.reach() != null) {
            sample.putString("reach", target.reach().id);
            sample.putLong("window", MachineActivity.local(m, target.opening()).asLong());
            status = level.getServer().getLevel(target.reach().dimension) == null ? "no_level"
                    : charge < cost ? "no_beam" : "ready";
        }
        sample.putString("status", status);
        boolean ready = "ready".equals(status);
        boolean changed = MachineActivity.sample(m, sample);
        if (ready != m.data().getBoolean("gate_ready")) {
            m.data().putBoolean("gate_ready", ready);
            changed = true;
        }
        return changed;
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!PLATE.equals(part) || hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel level) || !(player instanceof ServerPlayer sp)) return ItemInteractionResult.SUCCESS;
        if (sp.isSpectator()) return ItemInteractionResult.CONSUME;
        if (sp.isShiftKeyDown() && stack.isEmpty() && sp.getOffhandItem().isEmpty()) {
            Cue.read(sp, reading(m, level, sp));
            return ItemInteractionResult.CONSUME;
        }
        Window target = window(m, level);
        long cost = ServiceWork.cost(m, CROSS_FE);
        if (m instanceof BlockEntity port && report(m, level, target, port, cost)) m.changed();
        if (target.reach() == null) {
            Cue.no(sp, hit.getBlockPos(), Why.MISSING);
            ExileHints.fire(sp, "exile_frontier:reach_guide", "window", HintTip.Where.of(level.getBlockState(hit.getBlockPos()), hit.getBlockPos()));
            return ItemInteractionResult.CONSUME;
        }
        // A real crossing is held even before the first beam charge arrives.
        ExileHints.fire(sp, HINT, "formed");
        if (!(m instanceof BlockEntity be) || !BeamCharge.covers(be, cost)) {
            Cue.no(sp, m.controllerPos(), Why.EMPTY);
            return ItemInteractionResult.CONSUME;
        }
        if (ReachTravel.enter(sp, target.reach())) {
            com.cybersicilian.exile_core.progress.OperatorCredit.award(sp, ID.toString());
            BeamCharge.drain(be, cost);
            m.data().putLong("work_motion_until", level.getGameTime() + 40);
            MachineActivity.emit(m, "rift_cross", 40, target.opening(), null, ItemStack.EMPTY, 1, -1, cost);
            report(m, level, target, be, cost);
            m.changed();
        } else {
            Cue.no(sp, hit.getBlockPos(), Why.PLACE);
            ExileHints.fire(sp, "exile_frontier:reach_guide", "blocked", HintTip.Where.of(level.getBlockState(hit.getBlockPos()), hit.getBlockPos()));
        }
        return ItemInteractionResult.CONSUME;
    }

    /** A deliberate, non-consuming reading; the crossing always resolves the window again. */
    static List<Component> reading(FormedMachine m, ServerLevel level, ServerPlayer player) {
        var lines = new ArrayList<Component>();
        Window window = window(m, level);
        if (window.reach() == null) {
            lines.add(Component.translatable("exile_frontier.stabilizer.window_" + window.reason()));
        } else {
            Reach destination = window.reach();
            lines.add(Component.translatable("exile_frontier.stabilizer.bound",
                    Component.translatable("exile_frontier.stabilizer.reach." + destination.id)));
            if (!(m instanceof BlockEntity be) || !BeamCharge.covers(be, ServiceWork.cost(m, CROSS_FE))) {
                lines.add(Component.translatable("exile_frontier.stabilizer.charge"));
            }
            ReachTravel.Entry entry = ReachTravel.preflight(player, destination, false);
            if (entry != ReachTravel.Entry.READY) {
                lines.add(Component.translatable("exile_frontier.stabilizer." + entry.name().toLowerCase(java.util.Locale.ROOT)));
            } else {
                ServerLevel to = player.server.getLevel(destination.dimension);
                ReachLanding.Inspection landing = ReachLanding.inspect(to, player.getDimensions(Pose.STANDING));
                lines.add(Component.translatable("exile_frontier.stabilizer.landing_" + landing.name().toLowerCase(java.util.Locale.ROOT)));
            }
        }
        return List.copyOf(lines);
    }

    /**
     * The loaded, rotated window must contain one stable opening and otherwise air. A pocket elsewhere in
     * the machine or across the wall cannot divert a crossing. Do not guess when a data pack names two Reaches.
     */
    record Window(Reach reach, String reason, BlockPos opening) {}

    static Optional<Reach> rift(FormedMachine m, ServerLevel level) {
        return Optional.ofNullable(window(m, level).reach());
    }

    private static Window window(FormedMachine m, ServerLevel level) {
        Reach found = null;
        BlockPos opening = null;
        String problem = null;
        for (var cell : m.layout().kept()) {
            if (cell.key() != 'W') continue;
            BlockPos pos = m.worldPos(cell);
            if (!LoadedBlockGrid.ready(level, pos)) return new Window(null, "unloaded", null);
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            if (found != null) problem = "multiple";
            if (state.hasProperty(RiftBlock.BRIEF) && state.getValue(RiftBlock.BRIEF)) problem = "brief";
            Reach next = Reach.single(state).orElse(null);
            if (next == null) problem = "ambiguous";
            if (found == null) { found = next; opening = pos.immutable(); }
        }
        if (problem != null) return new Window(null, problem, null);
        return found == null ? new Window(null, "empty", null) : new Window(found, null, opening);
    }

    /** At rest the plate and port read the charge, as crossings left. */
    @Override
    public Tell tell(FormedMachine m, String part) {
        if (!(m instanceof BlockEntity be)) return null;
        float share = Math.min(1f, BeamCharge.get(be) / (float) CHARGE_FE);
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FUEL, share));
    }

    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        long charge = m instanceof BlockEntity be ? BeamCharge.get(be) : 0;
        return List.of(PanelReadings.gauge(Cue.Gauge.FUEL, Items.END_CRYSTAL, charge, CHARGE_FE, "fe", "beam"),
                PanelReadings.gauge(Cue.Gauge.PROGRESS, Items.ENDER_PEARL, charge / ServiceWork.cost(m, CROSS_FE),
                        CHARGE_FE / ServiceWork.cost(m, CROSS_FE), "", "crossings"));
    }

    @Override public MachinePanel.State state(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return PanelReadings.state(MachinePanel.Kind.IDLE, "window");
        var target = window(m, level);
        if (target.reach() == null) return MachinePanel.State.of(MachinePanel.Kind.BLOCKED,
                Component.translatable("exile_frontier.stabilizer.window_" + target.reason()))
                .pointing(PanelReadings.at(m, PLATE), ItemStack.EMPTY);
        if (level.getServer().getLevel(target.reach().dimension) == null)
            return MachinePanel.State.of(MachinePanel.Kind.BLOCKED, Component.translatable("exile_frontier.stabilizer.no_level"));
        long cost = ServiceWork.cost(m, CROSS_FE);
        if (!(m instanceof BlockEntity be) || !BeamCharge.covers(be, cost))
            return PanelReadings.need(m, "port", Items.AIR, "charge", cost);
        return MachinePanel.State.of(MachinePanel.Kind.IDLE, Component.translatable("exile_frontier.stabilizer.bound",
                Component.translatable("exile_frontier.stabilizer.reach." + target.reach().id)))
                .pointing(PanelReadings.at(m, PLATE), ItemStack.EMPTY);
    }
}
