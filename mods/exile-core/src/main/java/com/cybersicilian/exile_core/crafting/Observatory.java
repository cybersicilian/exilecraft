package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.multiblock.service.ServiceWork;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * The formed observatory (#2303, {@code exile/multiblocks/observatory.json}): the Arcana bench's tier 4, Act 7. A stone
 * plinth with a telescope standing on it and an orrery beside it. The Arcana bench against the plinth counts it as its
 * top tier part (arcana.json's {@code "formed"}), with the ritual brazier and the open sky over the bench besides; the
 * night and moon workings themselves stay {@link SkyWorkings}', refused at the bench with the {@code TIME} mark by day.
 *
 * <ul>
 *   <li><b>Telescope</b>: an empty hand asks whether the night workings can come off now: a {@link Why#MISSING} mark
 *       when the sky over the telescope is shut, a {@link Why#TIME} mark by day, else a glance at the night sky.</li>
 *   <li><b>Orrery</b>: an empty hand reads the moon's phase (a full moon full, a new moon empty).</li>
 * </ul>
 * Unformed, the bench's room works as tier 3.
 */
public final class Observatory implements FormedBehaviour, MachinePanelSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "observatory");
    public static final String TELESCOPE = "telescope", ORRERY = "orrery", PLINTH = "plinth";
    static final Observatory INSTANCE = new Observatory();

    private Observatory() {}

    /** Registers itself on the mod bus, so {@code ExileCore} needs no line for it. */
    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent e) { FormBehaviours.register(ID, INSTANCE); }
    }

    /** The telescope's cell, where the sky is read. */
    static Optional<BlockPos> telescope(FormedMachine m) {
        return m.layout().cellsOf(TELESCOPE).stream().findFirst().map(m::worldPos);
    }

    /**
     * Why a night working can't come off at the observatory now, or empty when it can: {@link Why#MISSING} when the
     * telescope sees no sky, {@link Why#TIME} when it is day over it.
     */
    public static Optional<Why> refusal(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return Optional.empty();
        Optional<BlockPos> scope = telescope(m);
        if (scope.isEmpty() || !level.isLoaded(scope.get()) || !level.canSeeSky(scope.get().above())) return Optional.of(Why.MISSING);
        return LocalSky.nightAt(level, scope.get()) ? Optional.empty() : Optional.of(Why.TIME);
    }

    /** The moon's fullness as a share: 1 at a full moon (phase 0), 0 at a new moon (phase 4). */
    static double moon(int phase) {
        int p = Math.floorMod(phase, 8);
        return 1.0 - Math.min(p, 8 - p) / 4.0;
    }

    @Override
    public Tell tell(FormedMachine m, String part) {
        if (!ORRERY.equals(part)) return null;
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.TIME, moon(m.level().getMoonPhase()), new ItemStack(Items.CLOCK)));
    }

    @Override
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        boolean reads = TELESCOPE.equals(part) || ORRERY.equals(part);
        if (reads && stack.is(Items.PAPER)) {
            if (player instanceof ServerPlayer reader) SkyPlate.begin(m, reader, hand, part, hit.getBlockPos());
            return ItemInteractionResult.SUCCESS;
        }
        if (!reads || !stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(player instanceof ServerPlayer sp)) return ItemInteractionResult.SUCCESS;
        BlockPos at = hit.getBlockPos();
        if (ORRERY.equals(part)) {
            Cue.glance(sp, at, Cue.Gauge.TIME, moon(m.level().getMoonPhase()), new ItemStack(Items.CLOCK));
            return ItemInteractionResult.CONSUME;
        }
        Optional<Why> why = refusal(m);
        if (why.isPresent()) Cue.no(sp, at, why.get());
        else {
            Cue.glance(sp, at, Cue.Gauge.TIME, 1.0, new ItemStack(Items.SPYGLASS));
            com.cybersicilian.exile_core.progress.OperatorCredit.award(sp, ID.toString());
        }
        return ItemInteractionResult.CONSUME;
    }

    @Override public boolean ticks() { return true; }
    @Override public void serverTick(FormedMachine m) {
        ServiceWork.sampleSky(m);
        SkyPlate.tick(m);
    }

    @Override public void unforming(FormedMachine m) { SkyPlate.clear(m); }

    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        long phase = Math.round(100 * moon(m.level().getMoonPhase()));
        return List.of(PanelReadings.gauge(Cue.Gauge.TIME, Items.CLOCK, phase, 100, "percent", "moon"));
    }

    @Override public MachinePanel.State state(FormedMachine m) {
        var reason = refusal(m).orElse(null);
        if (reason == Why.MISSING) return PanelReadings.state(MachinePanel.Kind.BLOCKED, "roof")
                .pointing(PanelReadings.at(m, TELESCOPE).above(), ItemStack.EMPTY);
        return reason == Why.TIME ? PanelReadings.state(MachinePanel.Kind.IDLE, "night")
                : PanelReadings.state(MachinePanel.Kind.WORKING, "sky");
    }
}
