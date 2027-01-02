package com.cybersicilian.exile_tinkers.vessel;

import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_core.spellcraft.deck.CastHandling;
import com.cybersicilian.exile_core.spellcraft.deck.DeckLaying;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.item.ModifiableItem;

/**
 * A wand or a staff (#736): a Tinkers tool that casts its deck. Use plays the next cast with the stats its parts give
 * ({@link Vessels#stats}); right-click a card onto it in the inventory, near an Arcana bench, to lay it (Exile Core's
 * {@link DeckLaying}). A staff charges while held (#2399) and needs both hands (#2460). A broken vessel does not cast.
 */
public final class VesselItem extends ModifiableItem implements com.cybersicilian.exile_core.spellcraft.deck.VesselHolder {
    private final boolean staff;

    public VesselItem(Properties props, ToolDefinition definition, boolean staff) {
        super(props, definition);
        this.staff = staff;
    }

    public boolean staff() { return staff; }

    /** This vessel's casting stats, from its parts. */
    @Override
    public Vessel.Stats stats(ItemStack stack) { return Vessels.stats(stack, staff); }

    @Override public void checkFutureDraws(ItemStack stack) {
        WandFittings.read(stack).ifPresent(parts->WandFittings.write(stack,parts));
    }
    @Override public Frame frame(ItemStack stack) { return WandFittings.frame(stack,staff); }
    @Override public List<ItemStack> cuts(ItemStack stack) { return FittingPlans.cuts(stack); }
    @Override public List<Fitting> fittings() { return WandFittings.catalogue(); }

    /** A staff is held in two hands (#2460): it neither casts nor draws while the other hand holds anything. */
    static boolean bothHandsFree(Player player, InteractionHand hand) {
        InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        return player.getItemInHand(other).isEmpty();
    }

    /** How long a staff may be held drawn: as a bow, longer than anyone holds it. */
    static final int HOLD = 72000;

    /** Draw a two-handed staff and listen for each charge. Crouch-use cuts the deck immediately. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (Vessels.readTool(stack).isBroken()) return InteractionResultHolder.fail(stack);
        if (staff && !bothHandsFree(player, hand)) {
            if (player instanceof ServerPlayer sp) com.cybersicilian.exile_core.cue.Cue.no(sp, Why.WRONG_TOOL);
            return InteractionResultHolder.fail(stack);
        }
        if (!staff || player.isShiftKeyDown()) return CastHandling.wand(player, hand, stats(stack));
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.fail(stack);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return staff ? HOLD : CastHandling.TAP;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return staff ? UseAnim.BOW : super.getUseAnimation(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int left) {
        super.onUseTick(level, entity, stack, left);
        if (staff && entity instanceof ServerPlayer p && bothHandsFree(p, p.getUsedItemHand())
                && !Vessels.readTool(stack).isBroken()) CastHandling.pulse(p, HOLD - left);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (!staff) {
            CastHandling.tap(stack, entity, timeLeft);
            return;
        }
        if (!(entity instanceof ServerPlayer p) || Vessels.readTool(stack).isBroken()) return;
        if (!bothHandsFree(p, p.getUsedItemHand())) return;
        CastHandling.release(p, stats(stack), HOLD-timeLeft);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!staff && entity instanceof ServerPlayer p && !Vessels.readTool(stack).isBroken())
            DeckRuntime.use(p,p.getUsedItemHand(),stats(stack));
        return stack;
    }

    /** A found vessel is dealt its deck on its first tick in a player's inventory (#2403). */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (entity instanceof ServerPlayer p && stack.has(Vessels.FOUND_DECK.get())) Vessels.rollDeck(stack, p);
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
        if (staff) lines.add(Component.literal("Hold for three chimes. Release after the low tone for a beam.")
                .withStyle(ChatFormatting.GRAY));
        if (staff) lines.add(Component.literal("Crouch during the draw and release on the fourth beat to play the deck.")
                .withStyle(ChatFormatting.GRAY));
        var fittings=frame(stack);
        var cap=fittings.limits();
        lines.add(Component.literal("◇ Circle "+cap.power()+" · Complexity "+cap.complexity()+" · Parallel "+cap.parallel())
                .withStyle(ChatFormatting.AQUA));
        if (!fittings.valid()) lines.add(Component.literal("Unreadable fittings").withStyle(ChatFormatting.RED));
        else {
            lines.add(Component.literal("◈ Sockets "+fittings.build().sockets()+"/"+cap.sockets())
                    .withStyle(ChatFormatting.GOLD));
            for (var part:fittings.build().parts()) lines.add(Component.literal("  "+part.label())
                    .withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("item.exile_tinkers.vessel.timing",
                String.format("%.2f", s.shaft().castDelay() / 20f), String.format("%.2f", s.binding().recharge() / 20f),
                Math.round(s.binding().burn() * 100)).withStyle(ChatFormatting.DARK_AQUA));
        super.appendHoverText(stack, ctx, lines, flag);
    }
}
