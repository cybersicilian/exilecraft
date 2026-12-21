package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialManager;

/**
 * The Act 8 mining tier (#929, #860): blocks in {@code #exile_tinkers:needs_tier_8_tool} (platinum, titanium and
 * ilmenite, spodumene, uranium and radrock uranium) yield only to a Tinkers tool with a head in the material tag
 * {@code #exile_tinkers:tier_8_heads} (Enderite, #1073). Any other tool mines them as vanilla's wrong tier does: slowly
 * and with no drops, because {@code Player.hasCorrectToolForDrops} (and so the break speed) runs through
 * {@link PlayerEvent.HarvestCheck}. Both tags are data, so the pack moves the line without code.
 */
public final class TierEight {
    public static final TagKey<Block> BLOCKS = TagKey.create(Registries.BLOCK, ExileTinkers.id("needs_tier_8_tool"));
    public static final TagKey<IMaterial> HEADS = MaterialManager.getTag(ExileTinkers.id("tier_8_heads"));

    public static final TagKey<Block> TIER_SEVEN_BLOCKS = TagKey.create(Registries.BLOCK, ExileTinkers.id("needs_tier_7_tool"));
    public static final TagKey<IMaterial> TIER_SEVEN_HEADS = MaterialManager.getTag(ExileTinkers.id("tier_7_heads"));

    private TierEight() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(TierEight::onHarvestCheck);
    }

    /** True when a tool may harvest the block: any tool for a block outside the tier, a tier-8 head for one inside. */
    public static boolean canHarvest(BlockState state, ItemStack tool) {
        return (!state.is(BLOCKS) || HeadMaterials.anyHeadIn(tool, HEADS))
                && (!state.is(TIER_SEVEN_BLOCKS) || HeadMaterials.anyHeadIn(tool, TIER_SEVEN_HEADS));
    }

    private static void onHarvestCheck(PlayerEvent.HarvestCheck event) {
        if (event.canHarvest() && !canHarvest(event.getTargetBlock(), event.getEntity().getMainHandItem())) {
            event.setCanHarvest(false);
        }
    }
}
