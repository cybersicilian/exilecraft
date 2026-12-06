package com.cybersicilian.exile_core.smelting;

import com.cybersicilian.exile.rules.pottery.BlastRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.KeptUse;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * The formed bloomery, Exile Core's blast furnace (#2306, docs/multiblocks.md): {@code exile_core:bloomery_<h>} from
 * tools/multiblocks/gen_kiln_bloomery.py. The hearth is kept as the taphole, so it smelts, heats and taps as it always
 * did; the other parts hand their verb to it. The bellows ring (the shaft's lowest walls) takes the bellows; the throat
 * (its top ring) takes the charge, ore or fuel, as if dropped down the shaft. The rest of the shaft is frame.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class BloomeryForm implements FormedBehaviour {
    public static final String TAPHOLE = "taphole", BELLOWS = "bellows", THROAT = "throat";

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        BloomeryForm behaviour = new BloomeryForm();
        for (int h = BlastRules.MIN_HEIGHT; h <= BlastRules.MAX_HEIGHT; h++)
            FormBehaviours.register(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bloomery_" + h), behaviour);
    }

    @Override
    public ItemInteractionResult use(FormedMachine machine, String part, Player player, InteractionHand hand, ItemStack stack,
                                     BlockHitResult hit) {
        boolean bellows = stack.is(AlchemyRegistry.BELLOWS.get());
        boolean passes = switch (part) {
            case BELLOWS -> !bellows;
            case THROAT -> bellows || stack.isEmpty();
            default -> true;
        };
        // The hearth itself passes anything that isn't a charge, so you can still build against the shaft.
        return passes ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
                : KeptUse.item(machine, TAPHOLE, player, hand, stack, hit);
    }
}
