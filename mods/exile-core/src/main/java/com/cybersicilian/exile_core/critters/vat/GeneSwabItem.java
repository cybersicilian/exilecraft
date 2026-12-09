package com.cybersicilian.exile_core.critters.vat;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * The gene swab (#2360): wiped on living livestock or a critter it takes a genome sample ({@link Genomes#sample}),
 * which the cloning vat's gene reader reads. One swab, one sample; a used swab says whose it is. Anything else (a
 * boss, townsfolk, a monster) is a knock.
 */
public final class GeneSwabItem extends Item {
    public GeneSwabItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (stack.has(DataComponents.ENTITY_DATA)) return InteractionResult.PASS;
        if (!Genomes.clonable(target)) {
            if (player instanceof ServerPlayer sp) Cue.no(sp, target, Why.WRONG_TOOL);
            return InteractionResult.sidedSuccess(player.level().isClientSide);
        }
        if (player.level().isClientSide) return InteractionResult.SUCCESS;
        ItemStack sampled = Genomes.sample(target);
        if (sampled.isEmpty()) return InteractionResult.PASS;
        stack.shrink(1);
        if (!player.getInventory().add(sampled)) player.drop(sampled, false);
        player.level().playSound(null, target.blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.6f, 1.4f);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        Genomes.name(stack).ifPresent(lines::add);
    }
}
