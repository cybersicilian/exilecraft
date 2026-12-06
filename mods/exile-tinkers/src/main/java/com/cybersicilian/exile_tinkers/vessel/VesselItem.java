package com.cybersicilian.exile_tinkers.vessel;

import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_core.spellcraft.deck.DeckLaying;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.item.ModifiableItem;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * A wand or a staff (#736): a Tinkers tool that casts its deck. Use plays the next cast with the stats its parts give
 * ({@link Vessels#stats}); right-click a card onto it in the inventory, near an Arcana bench, to lay it (Exile Core's
 * {@link DeckLaying}). A broken vessel does not cast.
 */
public final class VesselItem extends ModifiableItem {
    private final boolean staff;

    public VesselItem(Properties props, ToolDefinition definition, boolean staff) {
        super(props, definition);
        this.staff = staff;
    }

    public boolean staff() { return staff; }

    /** This vessel's casting stats, from its parts. */
    public Vessel.Stats stats(ItemStack stack) { return Vessels.stats(stack, staff); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (ToolStack.from(stack).isBroken()) return InteractionResultHolder.fail(stack);
        return DeckRuntime.use(player, hand, stats(stack));
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack other, Slot slot, ClickAction action,
                                            Player player, SlotAccess cursor) {
        if (DeckLaying.click(stack, stats(stack), other, slot, action, player, cursor, true)) return true;
        return super.overrideOtherStackedOnMe(stack, other, slot, action, player, cursor);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        Vessel.Stats s = stats(stack);
        DeckLaying.tooltip(stack, s, lines);
        lines.add(Component.translatable("item.exile_tinkers.vessel.timing",
                String.format("%.2f", s.shaft().castDelay() / 20f), String.format("%.2f", s.binding().recharge() / 20f),
                Math.round(s.binding().burn() * 100)).withStyle(ChatFormatting.DARK_AQUA));
        super.appendHoverText(stack, ctx, lines, flag);
    }
}
