package com.cybersicilian.exile_frontier.boss.thrummother;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Uncapping Knife (docs/bosses/04-thrummother.md § Summon, #2580): a brass sheet, a stick and a Starglass shard. Held
 * on the Sealed Royal Comb for {@link #USE} ticks it cuts the cap; the comb hums 60 ticks and she crawls out
 * ({@link ThrumChamberBlocks.SealedComb#uncap}). Looking away stops the cut. The knife is kept: she can be woken again.
 */
public final class UncappingKnifeItem extends Item {
    static final int USE = 40;

    public UncappingKnifeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        BlockState state = ctx.getLevel().getBlockState(ctx.getClickedPos());
        if (player == null || !(state.getBlock() instanceof ThrumChamberBlocks.SealedComb)
                || state.getValue(ThrumChamberBlocks.SealedComb.STAGE) != 0) {
            return InteractionResult.PASS;
        }
        player.startUsingItem(ctx.getHand());
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return USE;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BRUSH;
    }

    /** Every few ticks the knife scrapes wax; looking off the comb stops the cut. */
    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
        BlockHitResult hit = comb(user);
        if (hit == null) {
            user.releaseUsingItem();
            return;
        }
        if (level instanceof ServerLevel server && left % 8 == 0) {
            Vec3 at = hit.getLocation();
            server.sendParticles(ThrumRig.WAX_DUST, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.02);
            ThrumRig.sound(server, at, "uncap", 0.8F, 0.9F + level.random.nextFloat() * 0.2F);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        BlockHitResult hit = comb(user);
        if (hit != null && level instanceof ServerLevel server) ThrumChamberBlocks.SealedComb.uncap(server, hit.getBlockPos());
        return stack;
    }

    /** The sealed comb the user is looking at, in reach, or null. */
    private static @Nullable BlockHitResult comb(LivingEntity user) {
        double reach = user instanceof Player p ? p.blockInteractionRange() : 4.5;
        HitResult hit = user.pick(reach, 0.0F, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) return null;
        BlockState state = user.level().getBlockState(block.getBlockPos());
        return state.getBlock() instanceof ThrumChamberBlocks.SealedComb && state.getValue(ThrumChamberBlocks.SealedComb.STAGE) == 0
                ? block : null;
    }
}
