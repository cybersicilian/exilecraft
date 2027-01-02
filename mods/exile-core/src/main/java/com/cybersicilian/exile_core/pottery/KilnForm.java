package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.multiblock.form.ThermalFlow;
import com.cybersicilian.exile_core.multiblock.form.Fittings;
import com.cybersicilian.exile.rules.pottery.KilnRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedGlow;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.KeptUse;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile.rules.StageBoard;
import com.cybersicilian.exile_core.process.hub.HubBoard;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * The formed built kiln (#2305, docs/multiblocks.md): {@code exile_core:kiln_<n>} from
 * tools/multiblocks/gen_kiln_bloomery.py. The hatch is kept, so it loads, fires and gives back pieces as it always did;
 * the other parts hand their verb to it. The firebox (the floor) takes fuel and the igniter; the flue (the roof) reads
 * the fire while it burns. The rest of the shell is frame, drawn as its own bricks, which glow while the hatch fires
 * ({@link FormedGlow}). Tested by {@code KilnFormGameTest}.
 *
 * <p>Panel (#2582): the wall over the hatch (a 1x1 kiln's firebox) carries the plate, with pieces, fuel and the
 * firing on it ({@link KilnPanel}). Hold, or the redstone rule, shuts the damper: the firing waits and funnels stop.
 * The Record counts the pieces each firing brings out.
 *
 * <p>Kiln yard (#2673, {@link KilnYard}): the plate is the yard's hub. Its courier carries unfired pieces from the
 * yard's containers, then fuel, kindling and an igniter, lights it as a hand would and carries the fired pieces back
 * out; the Jobs band shows every piece's stage. The Yard setting picks full loads, fire now, or by hand.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class KilnForm implements FormedBehaviour, MachinePanelSource {
    // The kept handler performs the live recipe check during insertion.
    @Override public boolean acceptsFeed(FormedMachine machine,ItemStack stack) {
        return true;
    }


    public static final String HATCH = "hatch", FIREBOX = "firebox", FLUE = "flue";
    /** How often to resolve the exhaust and send visible smoke. */
    static final int CHECK_TICKS = 20;

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        KilnForm behaviour = new KilnForm();
        for (int n = 1; n <= KilnRules.MAX_INNER; n++) {
            FormBehaviours.register(id("kiln_" + n), behaviour);
            FormedGlow.register(id("kiln_" + n));   // the bricks glow while the hatch fires
            if (n % 2 == 0) {
                FormBehaviours.register(id("kiln_" + n + "_mirrored"), behaviour);
                FormedGlow.register(id("kiln_" + n + "_mirrored"));
            }
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path);
    }

    @Override
    public ItemInteractionResult use(FormedMachine machine, String part, Player player, InteractionHand hand, ItemStack stack,
                                     BlockHitResult hit) {
        if (FIREBOX.equals(part) && KilnHearths.drill(stack)) {
            // A drill's draw needs both sides from the start, and the formed cell answers the client at once: it
            // points at the hatch, which the drill lights by its draw (KilnHearths, #2551).
            if (player instanceof ServerPlayer sp) KeptUse.pos(machine, HATCH).ifPresent(p -> Cue.mark(sp, p));
            return ItemInteractionResult.CONSUME;
        }
        return switch (part) {
            case FIREBOX -> !FormService.isTool(stack) && (stack.is(PotteryRegistry.IGNITERS) || FuelTable.burnable(stack))
                    ? KeptUse.item(machine, HATCH, player, hand, stack, hit)
                    : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            case FLUE -> stack.isEmpty() && burning(machine)
                    ? KeptUse.hand(machine, HATCH, player, hit)
                    : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            default -> ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        };
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine machine) {
        if (!(machine.level() instanceof ServerLevel sl)) return;
        if (KeptUse.pos(machine,HATCH).filter(sl::hasChunkAt).isEmpty()) {
            ThermalFlow.missing(machine);
            return;
        }
        var kept = KilnPanel.hatch(machine);
        if (kept.isEmpty()) {
            ThermalFlow.missing(machine);
            return;
        }
        var kiln = kept.get();
        boolean running = MachineSettings.running(machine);
        boolean toggle = kiln.damp(!running);
        if (running) {
            KilnYard.Mode mode = yardMode(machine);
            if (KilnYard.tick(sl,kiln,machine.data(),mode)) machine.changed();
            else if (KilnYard.carrying(machine.data()) && machine instanceof net.minecraft.world.level.block.entity.BlockEntity master)
                master.setChanged(); // persist the in-flight position without syncing an entire panel each tick
            if (mode == KilnYard.Mode.NOW && kiln.lit())
                MachineSettings.set(machine,KilnYard.SETTING,KilnYard.Mode.FULL.ordinal());
        }
        long now = sl.getGameTime() + machine.controllerPos().asLong();
        if (toggle || Math.floorMod(now,4)==0) sample(machine, kiln);
        if (Math.floorMod(now, CHECK_TICKS) != 0) return;
        kiln.route(Fittings.fitted(machine, "exhaust").orElse(null));
        var outlet = kiln.exhaust(kiln.getBlockPos());
        if (kiln.lit() && !kiln.damped() && !outlet.equals(kiln.getBlockPos())
                && (sl.canSeeSky(outlet) || !com.cybersicilian.exile_core.food.campfire.Flues.vented(sl, kiln.getBlockPos())))
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    outlet.getX() + .5, outlet.getY() + .05, outlet.getZ() + .5, 2, .08, .1, .08, .012);
    }

    private static void sample(FormedMachine machine, KilnHatchBlockEntity kiln) {
        var q = new CompoundTag();
        q.putString("kind","kiln");
        q.putBoolean("lit",kiln.lit());
        q.putBoolean("held",kiln.damped());
        q.putBoolean("fired",kiln.fired());
        q.putInt("capacity",kiln.room());
        q.putInt("count",kiln.pieceCount());
        q.putInt("fuel",kiln.energy());
        q.putInt("kindling",kiln.kindling());
        q.putInt("total",kiln.burnTotal());
        q.putInt("left",kiln.burnLeft());
        q.putString("status",kiln.damped() ? "held" : kiln.lit() ? "firing" : kiln.fired() ? "fired"
                : kiln.pieces().isEmpty() ? "empty" : "loaded");
        ThermalFlow.read(machine,kiln,q);
    }

    @Override
    public void unforming(FormedMachine machine) {
        if (machine.level() instanceof ServerLevel server)
            KilnYard.release(server,machine.data(),machine.controllerPos());
        KilnPanel.hatch(machine).ifPresent(kiln -> { kiln.route(null); kiln.damp(false); });   // unformed, the hatch fires by hand again
    }

    // ---- Panel and plate (#2582; KilnPanel) ---------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine machine) { return KilnPanel.gauges(machine); }

    /** A piece the yard can't move on (no fuel, chests full, waiting for a full load) says so first (#2673). */
    @Override
    public MachinePanel.State state(FormedMachine machine) {
        if (machine.level() instanceof ServerLevel sl && MachineSettings.running(machine) && yardMode(machine) != KilnYard.Mode.HAND) {
            StageBoard.Row<KilnYard.Piece> stopped = KilnPanel.hatch(machine)
                    .map(k -> KilnYard.firstStopped(sl, k, machine.data(), yardMode(machine))).orElse(null);
            if (stopped != null) return MachinePanel.State.of(MachinePanel.Kind.STARVED, HubBoard.why(stopped))
                    .pointing(stopped.key().at(), ItemStack.EMPTY);
        }
        return KilnPanel.state(machine);
    }

    /** The kiln yard's Jobs band: a row per piece, carried in, fired, carried out, done (#2673). */
    @Override
    public List<MachinePanel.Job> jobs(FormedMachine machine) {
        if (!(machine.level() instanceof ServerLevel sl)) return List.of();
        return KilnPanel.hatch(machine).map(k -> KilnYard.jobs(sl, k, machine.data(), yardMode(machine))).orElse(List.of());
    }

    static KilnYard.Mode yardMode(FormedMachine machine) { return KilnYard.mode(MachineSettings.get(machine, KilnYard.SETTING)); }

    @Override
    public MachinePanel.Flow flow(FormedMachine machine) { return KilnPanel.flow(machine); }

    @Override
    public MachinePanel.Recipe recipe(FormedMachine machine) { return KilnPanel.recipe(machine); }

    @Override
    public List<MachineSettings.Def> settings() { return KilnPanel.SETTINGS; }

    @Override
    public boolean act(FormedMachine machine, ServerPlayer player, String action, String arg, int value) {
        return KilnPanel.act(machine, player, action, arg, value);
    }

    /** While lit, the hatch's empty-hand use only shows the firing's progress. */
    private static boolean burning(FormedMachine machine) {
        return KeptUse.pos(machine, HATCH)
                .map(p -> machine.level().getBlockEntity(p) instanceof KilnHatchBlockEntity kiln && kiln.lit())
                .orElse(false);
    }
}
