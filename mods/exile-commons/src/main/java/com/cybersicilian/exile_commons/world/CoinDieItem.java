package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.economy.Forgery;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

/**
 * A Coin Die. Hold base-metal ingots in the off hand and use the die on an anvil to strike them into forged coins
 * that pass for real ({@link Forgery}): one ingot a strike, sneak for the whole stack. Which coin comes out is the
 * ingot's ({@code forgery.blanks} in the economy data); the smith's Smithing level gates it and sets the quality.
 */
public class CoinDieItem extends Item {
    /** Smithing XP per ingot struck. */
    static final double XP_PER_INGOT = 4.0;

    public CoinDieItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!ctx.getLevel().getBlockState(ctx.getClickedPos()).is(BlockTags.ANVIL) || ctx.getHand() != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!(ctx.getPlayer() instanceof ServerPlayer player)) return InteractionResult.SUCCESS;
        ItemStack ingots = player.getOffhandItem();
        Optional<Forgery.Blank> blank = blankFor(ingots);
        if (blank.isEmpty()) {
            // no blank for these ingots in the off hand: a ghost of each blank the die takes, in turn, over the anvil
            Cue.want(player, ctx.getClickedPos(), EconomyData.blanks().values().stream()
                    .flatMap(b -> java.util.Arrays.stream(Cue.of(ingotTag(b))).limit(1)).toArray(ItemStack[]::new));
            return InteractionResult.FAIL;
        }
        Forgery.Blank b = blank.get();
        int smithing = ExileSkills.level(player, Skill.SMITHING);
        Optional<Integer> quality = Forgery.quality(EconomyData.forgery(), b, smithing);
        if (quality.isEmpty()) {
            Cue.no(player, ctx.getClickedPos());   // Smithing too low for this coin (the tooltip says the level)
            return InteractionResult.FAIL;
        }
        ItemStack die = ctx.getItemInHand();
        int strikes = player.isShiftKeyDown() ? Math.min(ingots.getCount(), die.getMaxDamage() - die.getDamageValue()) : 1;
        ItemStack coins = new ItemStack(CommonsRegistries.coin(b.kind()));
        coins.set(CommonsRegistries.FORGED.get(), quality.get());
        int made = strikes * b.coinsPerIngot();
        ingots.shrink(strikes);
        while (made > 0) {
            ItemStack out = coins.copyWithCount(Math.min(made, coins.getMaxStackSize()));
            made -= out.getCount();
            if (!player.getInventory().add(out)) player.drop(out, false);
        }
        die.hurtAndBreak(strikes, player, EquipmentSlot.MAINHAND);
        ExileXp.award(player, Skill.SMITHING, XP_PER_INGOT * strikes);
        player.serverLevel().playSound(null, ctx.getClickedPos(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.5F, 1.6F);
        return InteractionResult.CONSUME;
    }

    static Optional<Forgery.Blank> blankFor(ItemStack ingots) {
        if (ingots.isEmpty()) return Optional.empty();
        return EconomyData.blanks().values().stream()
                .filter(b -> ingots.is(ingotTag(b)))
                .findFirst();
    }

    static TagKey<Item> ingotTag(Forgery.Blank b) {
        return TagKey.create(Registries.ITEM, ResourceLocation.parse(b.ingotTag()));
    }

    static Component kindName(Forgery.Blank b) {
        return CommonsRegistries.coin(b.kind()).getDescription();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.exile_commons.coin_die.tip").withStyle(net.minecraft.ChatFormatting.GRAY));
        tooltip.add(Component.translatable("message.exile_commons.forgery.no_blank").withStyle(net.minecraft.ChatFormatting.GRAY));
        for (Forgery.Blank b : EconomyData.blanks().values()) {
            tooltip.add(Component.translatable("message.exile_commons.forgery.too_low", b.minSmithing(), kindName(b))
                    .withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        }
    }
}
