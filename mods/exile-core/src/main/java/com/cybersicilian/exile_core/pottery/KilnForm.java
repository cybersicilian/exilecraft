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
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class KilnForm implements FormedBehaviour {
    public static final String HATCH = "hatch", FIREBOX = "firebox", FLUE = "flue";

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

    /** While lit, the hatch's empty-hand use only shows the firing's progress. */
    private static boolean burning(FormedMachine machine) {
        return KeptUse.pos(machine, HATCH)
                .map(p -> machine.level().getBlockEntity(p) instanceof KilnHatchBlockEntity kiln && kiln.lit())
                .orElse(false);
    }
}
