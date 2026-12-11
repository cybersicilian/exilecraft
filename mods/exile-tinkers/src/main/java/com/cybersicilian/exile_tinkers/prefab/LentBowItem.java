package com.cybersicilian.exile_tinkers.prefab;

import com.cybersicilian.exile_tinkers.look.client.HeldAs;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableBowItem;

/**
 * {@link LentItem} for a bow (#1454): a Tinkers bow that lends its draw, release, held tick and drop to another mod's
 * bow, looked up by id ({@link Prefabs#HELD_AS}). It has to be a launcher itself: the source's release (vanilla
 * {@code BowItem}) draws its arrows through {@code Player.getProjectile}, which reads the stack's own item, so only a
 * {@code ProjectileWeaponItem} gets ammunition. Celestisynth's Rainfall Serenity: its beam shots and, dropped on the
 * ground, its turret stay Celestisynth's code. Without the source it is a plain Tinkers bow.
 */
public final class LentBowItem extends ModifiableBowItem {
    private final ResourceLocation sourceId;
    private Item source;

    public LentBowItem(Properties properties, ToolDefinition definition, ResourceLocation sourceId) {
        super(properties, definition);
        this.sourceId = sourceId;
    }

    /** The bow this one lends its use to, or air when its mod is absent. */
    public Item source() {
        if (source == null) {
            source = BuiltInRegistries.ITEM.getOptional(sourceId).orElse(Items.AIR);
        }
        return source;
    }

    private boolean lends() {
        return source() != Items.AIR;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!lends()) {
            return super.use(level, player, hand);
        }
        InteractionResultHolder<ItemStack> lent = source().use(level, player, hand);
        return lent.getResult() == InteractionResult.PASS ? super.use(level, player, hand) : lent;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (lends()) {
            source().onUseTick(level, entity, stack, remaining);
        } else {
            super.onUseTick(level, entity, stack, remaining);
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (lends()) {
            source().releaseUsing(stack, level, entity, timeLeft);
        } else {
            super.releaseUsing(stack, level, entity, timeLeft);
        }
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return lends() ? source().getUseDuration(stack, entity) : super.getUseDuration(stack, entity);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return lends() ? source().getUseAnimation(stack) : super.getUseAnimation(stack);
    }

    /** The source's held tick too (Rainfall Serenity keeps its draw for its model there). */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (lends()) {
            source().inventoryTick(stack, level, entity, slot, selected);
        }
    }

    /** Dropping marks the owner (Rainfall Serenity's turret is set up by whoever dropped it). */
    @Override
    public boolean onDroppedByPlayer(ItemStack stack, Player player) {
        return lends() ? source().onDroppedByPlayer(stack, player) : super.onDroppedByPlayer(stack, player);
    }

    /** On the ground the source acts (Rainfall Serenity becomes its turret, which keeps this stack and gives it back). */
    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        return lends() ? source().onEntityItemUpdate(stack, entity) : super.onEntityItemUpdate(stack, entity);
    }

    @Override
    @SuppressWarnings({"deprecation", "removal"})
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(HeldAs.extension());
    }
}
