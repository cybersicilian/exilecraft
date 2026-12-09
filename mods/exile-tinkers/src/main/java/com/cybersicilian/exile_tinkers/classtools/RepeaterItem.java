package com.cybersicilian.exile_tinkers.classtools;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.modifiers.hook.ranged.BowAmmoModifierHook;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableCrossbowItem;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The repeater crossbow (#2488): one long draw fills a magazine as well as the bolt in the groove, and each shot after
 * that racks the next bolt from your ammo at once, {@link #CYCLE_TICKS} apart, until the magazine is spent. Then it
 * must be drawn again, slower than a crossbow (its definition halves draw speed). A burst you have to plan for, where
 * the crossbow is one heavy shot and the bow a steady rate: no other launcher fires {@link #MAGAZINE} + 1 times on
 * one draw. Bolts come from the ammo slot and bag the way a crossbow's do (Tinkers' ammo hook), so Wireless resupply
 * (Act 7, the same act) keeps it fed.
 */
public final class RepeaterItem extends ModifiableCrossbowItem {
    /** Bolts a draw racks after the first. */
    public static final int MAGAZINE = 4;
    /** Ticks between racked shots. */
    static final int CYCLE_TICKS = 5;
    /** Bolts left in the magazine, in the tool's persistent data. */
    public static final ResourceLocation KEY_MAGAZINE = ExileTinkers.id("magazine");

    public RepeaterItem(Properties properties, ToolDefinition definition) {
        super(properties, definition);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean loaded = loaded(ToolStack.from(stack));
        InteractionResultHolder<ItemStack> result = super.use(level, player, hand);
        if (loaded && !level.isClientSide && rack(ToolStack.from(stack), stack, player, getSupportedHeldProjectiles())) {
            player.getCooldowns().addCooldown(this, CYCLE_TICKS);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_LOADING_END,
                    SoundSource.PLAYERS, 0.6F, 1.6F);
        }
        return result;
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity living, int timeLeft) {
        boolean before = loaded(ToolStack.from(stack));
        super.releaseUsing(stack, level, living, timeLeft);
        ToolStack tool = ToolStack.from(stack);
        if (!before && loaded(tool)) {
            tool.getPersistentData().putInt(KEY_MAGAZINE, MAGAZINE);   // a full draw fills the magazine
        }
    }

    /** Whether a bolt sits in the groove. */
    static boolean loaded(ToolStack tool) {
        return tool.getPersistentData().contains(KEY_CROSSBOW_AMMO, Tag.TAG_COMPOUND);
    }

    /**
     * After a shot: racks the next bolt from the magazine if one is left and the player has ammo. Returns whether a bolt
     * was racked; an empty magazine or no ammo leaves the repeater to be drawn again.
     */
    static boolean rack(ToolStack tool, ItemStack stack, Player player, Predicate<ItemStack> ammo) {
        int left = tool.getPersistentData().getInt(KEY_MAGAZINE);
        if (left <= 0 || tool.isBroken() || loaded(tool)) {
            return false;
        }
        ItemStack bolt = BowAmmoModifierHook.consumeAmmo(tool, stack, player, player, ammo);
        if (bolt.isEmpty()) {
            tool.getPersistentData().putInt(KEY_MAGAZINE, 0);
            return false;
        }
        tool.getPersistentData().put(KEY_CROSSBOW_AMMO, bolt.save(player.level().registryAccess(), new CompoundTag()));
        tool.getPersistentData().putInt(KEY_MAGAZINE, left - 1);
        return true;
    }
}
