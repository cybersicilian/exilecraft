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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.common.ItemAbility;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.item.ModifiableItem;

/**
 * A prefab weapon that lends its use to another mod's item (#1470): a Tinkers tool for its materials, grade, slots,
 * durability and blows, drawn as the source item ({@link HeldAs}), whose right-click, use ticks, release, held tick,
 * on-hit effect and abilities (a shield's block) are the source item's own code, run on this stack. The source names
 * no class here: it is looked up by id ({@link Prefabs#HELD_AS}), and a source that isn't registered lends nothing, so
 * the piece is a plain Tinkers weapon. The source's mod must treat this stack as its weapon where it checks the held
 * item (Monster Expansion: the tag {@code monsterexpansion:wielded_as/<weapon>}, its {@code item/MonsterWeapons}).
 * Cooldowns stay on the source item, as the source's code sets and reads them there.
 */
public final class LentItem extends ModifiableItem {
    private final ResourceLocation sourceId;
    private Item source;

    public LentItem(Properties properties, ToolDefinition definition, ResourceLocation sourceId) {
        super(properties, definition);
        this.sourceId = sourceId;
    }

    /** The item this one lends its use to, or air when its mod is absent. */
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
        if (player.getCooldowns().isOnCooldown(source())) {
            return InteractionResultHolder.fail(player.getItemInHand(hand));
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
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        return lends() ? source().finishUsingItem(stack, level, entity) : super.finishUsingItem(stack, level, entity);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return lends() ? source().getUseDuration(stack, entity) : super.getUseDuration(stack, entity);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return lends() ? source().getUseAnimation(stack) : super.getUseAnimation(stack);
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        return super.canPerformAction(stack, ability) || lends() && source().canPerformAction(stack, ability);
    }

    /** The source's held tick too (Monster Expansion's action weapons run their parry and dash from it). */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (lends()) {
            source().inventoryTick(stack, level, entity, slot, selected);
        }
    }

    /** The source's on-hit effect (the Rimescourge's Frostvein) on a copy, so the blow wears the tool once, not twice. */
    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (lends()) {
            source().hurtEnemy(stack.copy(), target, attacker);
        }
        return true;
    }

    @Override
    @SuppressWarnings({"deprecation", "removal"})
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(HeldAs.extension());
    }
}
