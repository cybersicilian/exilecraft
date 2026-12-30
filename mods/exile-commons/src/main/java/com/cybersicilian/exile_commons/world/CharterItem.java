package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

/**
 * Placing a charter establishes a town; renaming the item first names it. A new town comes with its Wayside Statue
 * (Paragliders' goddess statue, #653), set down beside the charter for the founder to raise in the square: four Spirit
 * Orbs buy a heart there. Villages that become towns have theirs already.
 */
public final class CharterItem extends BlockItem {
    static final ResourceLocation WAYSIDE_STATUE = ResourceLocation.fromNamespaceAndPath("paraglider", "goddess_statue");

    public CharterItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        if (context.getLevel() instanceof ServerLevel level) {
            SettlementData data = SettlementData.get(level.getServer());
            if (data.nearest(level, context.getClickedPos(), SettlementData.TOWN_RADIUS * 2.0).isPresent()) {
                if (context.getPlayer() instanceof net.minecraft.server.level.ServerPlayer sp) Cue.no(sp, context.getClickedPos(), Why.PLACE);   // a town is already near
                return InteractionResult.FAIL;
            }
            Component customName = context.getItemInHand().get(DataComponents.CUSTOM_NAME);
            InteractionResult result = super.place(context);
            if (result.consumesAction()) {
                String name = customName != null ? customName.getString()
                        : context.getPlayer() != null ? Characters.name(context.getPlayer()) + "'s Town" : "Town";
                SettlementData.Town town = data.found(level, context.getClickedPos(), name);
                if (town != null && context.getPlayer() != null) {   // its charterer's company seats here (#2309)
                    town.charteredBy = Characters.id(context.getPlayer());
                    if (net.neoforged.fml.ModList.get().isLoaded("exile_command"))
                        town.settlement.crew.direct(true, town.settlement.crew.revision());
                    data.setDirty();
                }
                Cue.done(level, context.getClickedPos());   // founded: the hall's charter stands
                Item statue = BuiltInRegistries.ITEM.get(WAYSIDE_STATUE);
                if (statue != Items.AIR) Block.popResource(level, context.getClickedPos().above(), new ItemStack(statue));
            }
            return result;
        }
        return super.place(context);
    }
}
