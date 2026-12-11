package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.mixin.BlockEntityTypeAccess;
import com.mojang.logging.LogUtils;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.slf4j.Logger;

/**
 * The clay cooking pot, the Act 0 form of Farmer's Delight's cooking pot (#2910; Ian, 2026-12-11: "Is the Act 0 form
 * of Farmer's Delight's pot"). Fired in a pit kiln, it is Farmer's Delight's own pot block made of clay: the same block
 * entity, so every cooking-pot recipe, used by hand ({@code CookingPotHandUseMixin}) over the fire under it (a lit
 * campfire at Act 0, through the pot's own heat tags). The cast-iron pot (Act 1) is made around one (its recipe).
 *
 * <p>Built by name, as the other Farmer's Delight hooks are, so there is no compile dependency; without the mod the
 * clay pot is a plain block. The pot's block entity type is joined once every mod has registered (capabilities time),
 * and Farmer's Delight's capability registration is run again so the clay pot gets the pot's item handlers too (a
 * repeat provider for its own pot is harmless: the first non-null one answers).
 */
public final class ClayPot {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String POT_BLOCK = "vectorwing.farmersdelight.common.block.CookingPotBlock";
    private static final String POT_ENTITY = "vectorwing.farmersdelight.common.block.entity.CookingPotBlockEntity";
    private static final ResourceLocation POT_TYPE = ResourceLocation.fromNamespaceAndPath("farmersdelight", "cooking_pot");

    private ClayPot() {}

    /** Farmer's Delight's pot block with {@code props}, or a plain block without the mod. */
    static Block block(BlockBehaviour.Properties props) {
        try {
            return (Block) Class.forName(POT_BLOCK).getConstructor(BlockBehaviour.Properties.class).newInstance(props);
        } catch (ReflectiveOperationException | LinkageError e) {
            LOG.info("Farmer's Delight not found: the clay cooking pot is a plain block");
            return new Block(props);
        }
    }

    /** Lets the pot's block entity type take the clay pot, then gives the clay pot the pot's item handlers. */
    static void capabilities(RegisterCapabilitiesEvent event) {
        BlockEntityType<?> type = BuiltInRegistries.BLOCK_ENTITY_TYPE.get(POT_TYPE);
        Block pot = PotteryRegistry.CLAY_COOKING_POT_BLOCK.get();
        if (type == null || !(pot instanceof EntityBlock)) return;
        BlockEntityTypeAccess access = (BlockEntityTypeAccess) type;
        if (!access.exile$validBlocks().contains(pot)) {
            Set<Block> blocks = new HashSet<>(access.exile$validBlocks());
            blocks.add(pot);
            access.exile$setValidBlocks(Set.copyOf(blocks));
        }
        try {
            Class.forName(POT_ENTITY).getMethod("registerCapabilities", RegisterCapabilitiesEvent.class).invoke(null, event);
        } catch (ReflectiveOperationException | LinkageError e) {
            LOG.warn("Clay cooking pot: Farmer's Delight's pot capabilities not found; hand use and pipes miss it", e);
        }
    }
}
