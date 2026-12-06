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
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * The atlas: a book of maps that fills itself. Carried (best in its own Curios slot), it draws the map you're on, starts
 * the next one when you walk off the edge, and is the minimap (see {@link AtlasTicker}); nothing needs feeding to it.
 * Filled maps you carry loose go into it by themselves (not those in hand, nor locked ones); the rest are bound from
 * the strip on its open pages ({@code client.AtlasBinding}), or by dropping one on it in your inventory. Used, it
 * opens on all its maps.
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
        if (!(other.getItem() instanceof MapItem)) {
            return false;
        }
        if (player.level().isClientSide) {
            return true; // the server binds it in (only it knows where a map lies) and syncs the result
        }
        if (bind(atlas, List.of(other), player.level())) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1.0f);
        }
        return true;
    }

    /**
     * Binds into the atlas one copy of each of these filled maps it doesn't hold yet, taking it from its stack (the
     * drop on the atlas, the atlas's own Bind strip, and the carried atlas gathering loose maps all come here). True
     * if any went in. Server side: only the server knows where a map lies.
     */
    public static boolean bind(ItemStack atlas, List<ItemStack> maps, Level level) {
        AtlasContents was = contents(atlas);
        AtlasContents now = was;
        for (ItemStack map : maps) {
            MapId id = map.get(DataComponents.MAP_ID);
            MapItemSavedData data = id == null || now.full() ? null : MapItem.getSavedData(id, level);
            if (data == null || now.has(id.id())) {
                continue;
            }
            now = now.with(new AtlasContents.Sheet(id.id(), data.centerX, data.centerZ, data.scale,
                    data.dimension.location().toString()));
            map.shrink(1);
        }
        if (now == was) {
            return false;
        }
        atlas.set(Atlases.CONTENTS.get(), now);
        return true;
    }

    @Override
    public void appendHoverText(ItemStack atlas, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        AtlasContents c = contents(atlas);
        lines.add(Component.translatable("item.exile_wilderness.atlas.contents", c.maps().size())
                .withStyle(ChatFormatting.GRAY));
    }
}
