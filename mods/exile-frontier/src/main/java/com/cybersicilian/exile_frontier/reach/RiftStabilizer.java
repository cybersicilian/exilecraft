package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.compat.FormedBeams;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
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
public final class RiftStabilizer implements FormedBehaviour {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "rift_stabilizer");
    static final String PLATE = "plate";
    /** What a crossing costs: a minute of one fully fed laser. */
    static final long CROSS_FE = 1_200L * LaserPower.LASER_FE_PER_TICK;
    /** The charge the port holds: ten crossings. */
    static final long CHARGE_FE = 10 * CROSS_FE;
    /** How far round the controller the window is looked for (the frame is 7 wide and 6 high). */
    static final int SCAN = 6, SCAN_DOWN = 5;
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
    public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit) {
        if (!PLATE.equals(part) || hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(m.level() instanceof ServerLevel level) || !(player instanceof ServerPlayer sp)) return ItemInteractionResult.SUCCESS;
        ExileHints.fire(sp, HINT, "formed");
        Optional<Reach> reach = rift(m, level);
        if (reach.isEmpty()) {
            Cue.no(sp, hit.getBlockPos(), Why.MISSING);
            sp.displayClientMessage(Component.translatable("exile_frontier.rift_stabilizer.no_rift"), true);
            return ItemInteractionResult.CONSUME;
        }
        if (!(m instanceof BlockEntity be) || !BeamCharge.covers(be, CROSS_FE)) {
            Cue.no(sp, m.controllerPos(), Why.EMPTY);
            return ItemInteractionResult.CONSUME;
        }
        if (ReachTravel.enter(sp, reach.get())) BeamCharge.drain(be, CROSS_FE);
        return ItemInteractionResult.CONSUME;
    }

    /** The Reach behind the rift in the window, if one stands there. */
    static Optional<Reach> rift(FormedMachine m, ServerLevel level) {
        BlockPos c = m.controllerPos();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-SCAN, -SCAN_DOWN, -SCAN), c.offset(SCAN, 0, SCAN))) {
            Optional<Reach> r = Reach.behind(level.getBlockState(p));
            if (r.isPresent()) return r;
        }
        return Optional.empty();
    }

    /** At rest the plate and port read the charge, as crossings left. */
    @Override
    public Tell tell(FormedMachine m, String part) {
        if (!(m instanceof BlockEntity be)) return null;
        float share = Math.min(1f, BeamCharge.get(be) / (float) CHARGE_FE);
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FUEL, share));
    }
}
