package com.cybersicilian.exile_wilderness.world.atlas;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * The atlas: a book of maps. Drop a filled map onto it in your inventory to bind it in; drop paper or blank maps on it
 * for the sheets it starts new maps on. Carried (best in its own Curios slot), it draws the map you're on, starts the
 * next one when you walk off the edge, and is the minimap (see {@link AtlasTicker}). Used, it opens on all its maps.
 */
public class AtlasItem extends Item {
    public AtlasItem(Properties properties) {
        super(properties.stacksTo(1).component(Atlases.CONTENTS.get(), AtlasContents.EMPTY));
    }

    /** Opens the atlas: its maps stitched across an open book ({@code client.AtlasScreen}). */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack atlas = player.getItemInHand(hand);
        if (level.isClientSide) {
            com.cybersicilian.exile_wilderness.client.AtlasScreen.open(hand); // client only: never loaded on a server
        } else {
            level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 0.9f);
        }
        return InteractionResultHolder.sidedSuccess(atlas, level.isClientSide);
    }

    public static AtlasContents contents(ItemStack atlas) {
        return atlas.getOrDefault(Atlases.CONTENTS.get(), AtlasContents.EMPTY);
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack atlas, ItemStack other, Slot slot, ClickAction action, Player player,
                                            SlotAccess carried) {
        if (action != ClickAction.PRIMARY || other.isEmpty() || !slot.allowModification(player)) {
            return false;
        }
        boolean ours = other.is(Items.PAPER) || other.is(Items.MAP) || other.getItem() instanceof MapItem;
        if (!ours) {
            return false;
        }
        if (player.level().isClientSide) {
            return true; // the server binds it in (only it knows where a map lies) and syncs the result
        }
        AtlasContents was = contents(atlas);
        AtlasContents now = was;
        if (other.is(Items.PAPER) || other.is(Items.MAP)) {
            int room = AtlasContents.MAX_PAPER - was.paper();
            int take = Math.min(room, other.getCount());
            now = was.withPaper(take);
            other.shrink(take);
        } else if (other.getItem() instanceof MapItem) {
            MapId id = other.get(DataComponents.MAP_ID);
            MapItemSavedData data = id == null ? null : MapItem.getSavedData(id, player.level());
            if (data != null) {
                now = was.with(new AtlasContents.Sheet(id.id(), data.centerX, data.centerZ, data.scale,
                        data.dimension.location().toString()));
                if (now != was) {
                    other.shrink(1);
                }
            }
        }
        if (now != was) {
            atlas.set(Atlases.CONTENTS.get(), now);
            player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1.0f);
        }
        return true;
    }

    @Override
    public void appendHoverText(ItemStack atlas, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        AtlasContents c = contents(atlas);
        lines.add(Component.translatable("item.exile_wilderness.atlas.contents", c.maps().size(), c.paper())
                .withStyle(ChatFormatting.GRAY));
    }
}
