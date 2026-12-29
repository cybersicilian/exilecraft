package com.cybersicilian.exile_core.vanity;

import com.cybersicilian.exile_core.cue.Cue;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * A garment for a vanity place ({@link Clothes}). Using one wears it there, changing places with what was worn. Its
 * cloth is the colour of the dye it was dyed with ({@code base_color}, as a cloak's is), or its own; a second cloth, where
 * it has one, likewise ({@link Clothes#SECOND_COLOUR}).
 */
public final class ClothesItem extends Item implements Equipable {
    private final Clothes.Piece piece;

    public ClothesItem(Clothes.Piece piece, Properties props) {
        super(props);
        this.piece = piece;
    }

    public Clothes.Piece piece() { return piece; }

    @Nullable
    public static DyeColor dye(ItemStack s) { return s.get(DataComponents.BASE_COLOR); }

    /** The colour a stack's cloth is (0xRRGGBB). */
    public int colour(ItemStack s) {
        DyeColor c = dye(s);
        return c == null ? piece.natural() : c.getTextureDiffuseColor() & 0xFFFFFF;
    }

    /** The dye a stack's second cloth was dyed with, or null. */
    @Nullable
    public static DyeColor secondDye(ItemStack s) { return s.get(Clothes.SECOND_COLOUR.get()); }

    /** The colour a stack's second cloth is (0xRRGGBB); its own when undyed. */
    public int second(ItemStack s) {
        DyeColor c = secondDye(s);
        return c == null ? piece.secondNatural() : c.getTextureDiffuseColor() & 0xFFFFFF;
    }

    /** Its armour slot; a piece for a place armour has no slot for (face, neck, waist, hands) is held, never put on as armour. */
    @Override
    public EquipmentSlot getEquipmentSlot() { return piece.place().over != null ? piece.place().over : EquipmentSlot.MAINHAND; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!Vanity.fits(piece.place(), held, player)) return InteractionResultHolder.fail(held);
        if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.sidedSuccess(held, true);
        ItemStack before = Vanity.wear(p, piece.place(), held.copyWithCount(1));
        Cue.done(p.serverLevel(), p.blockPosition());
        return InteractionResultHolder.consume(before);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        DyeColor c = dye(stack), c2 = secondDye(stack);
        if (c != null) lines.add(Component.translatable("color.minecraft." + c.getName()).withStyle(ChatFormatting.GRAY));
        if (c2 != null) lines.add(Component.translatable("exile_core.vanity.second_colour",
                Component.translatable("color.minecraft." + c2.getName())).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("exile_core.vanity.clothes_hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
