package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile.rules.pottery.KilnRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.KeptUse;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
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
 * the fire while it burns. The rest of the shell is frame.
 *
 * <p>Panel (#2582): the wall over the hatch (a 1x1 kiln's firebox) carries the plate, with pieces, fuel and the
 * firing on it ({@link KilnPanel}). Hold, or the redstone rule, shuts the damper: the firing waits and funnels stop.
 * The Record counts the pieces each firing brings out.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class KilnForm implements FormedBehaviour, MachinePanelSource {
    public static final String HATCH = "hatch", FIREBOX = "firebox", FLUE = "flue";
    /** How often the damper follows the settings and a finished firing is counted. */
    static final int CHECK_TICKS = 20;
    static final String WAS_FIRED = "was_fired";

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        KilnForm behaviour = new KilnForm();
        for (int n = 1; n <= KilnRules.MAX_INNER; n++) {
            FormBehaviours.register(id("kiln_" + n), behaviour);
            if (n % 2 == 0) FormBehaviours.register(id("kiln_" + n + "_mirrored"), behaviour);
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
        if (Math.floorMod(machine.level().getGameTime() + machine.controllerPos().asLong(), CHECK_TICKS) != 0) return;
        KilnPanel.hatch(machine).ifPresent(kiln -> {
            kiln.damp(!MachineSettings.running(machine));
            CompoundTag data = machine.data();
            if (kiln.fired() == data.getBoolean(WAS_FIRED)) return;
            data.putBoolean(WAS_FIRED, kiln.fired());
            if (kiln.fired()) MachineRecord.add(machine, kiln.pieceCount());
            machine.changed();
        });
    }

    @Override
    public void unforming(FormedMachine machine) {
        KilnPanel.hatch(machine).ifPresent(kiln -> kiln.damp(false));   // unformed, the hatch fires by hand again
    }

    // ---- Panel and plate (#2582; KilnPanel) ---------------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine machine) { return KilnPanel.gauges(machine); }

    @Override
    public MachinePanel.State state(FormedMachine machine) { return KilnPanel.state(machine); }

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
