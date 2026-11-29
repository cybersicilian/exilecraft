package com.cybersicilian.exile_core.food.campfire;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile.rules.CampRules;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.Cooking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * The bow drill (Design tab, By hand: lighting a fire is a verb). Campfires are placed cold. Hold use on one and
 * draw the bow for a couple of seconds: smoke curls from the hearth, and at the end the tinder catches or it doesn't.
 * The chance grows with Cooking (the campfire is the first kitchen); damp air halves it, and rain on an open fire
 * makes it hopeless. Each draw spends a few calories and wears the cord.
 */
public final class BowDrillItem extends Item {
    /** One full draw, in ticks. */
    public static final int DRAW_TICKS = 50;
    /** Calories one draw spends. */
    public static final double DRAW_CALORIES = 5.0;

    public BowDrillItem(Properties props) { super(props); }

    static boolean lightable(BlockState state) {
        return state.is(BlockTags.CAMPFIRES) && CampfireBlock.canLight(state);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || !lightable(ctx.getLevel().getBlockState(ctx.getClickedPos()))) return InteractionResult.PASS;
        player.startUsingItem(ctx.getHand());
        return InteractionResult.CONSUME;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.CUSTOM; }   // sawing hands: food/client/BowDrillClient

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) { return DRAW_TICKS; }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!(entity instanceof Player player)) return;
        BlockPos pos = target(level, player);
        if (pos == null) {
            player.releaseUsingItem();
            return;
        }
        if (level instanceof ServerLevel server) {
            drawEffects(server, pos, 1.0 - remaining / (double) DRAW_TICKS, remaining);
            if (remaining % 10 == 0) {
                level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.PLAYERS, 0.4f, 1.6f + level.random.nextFloat() * 0.2f);
            }
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (level.isClientSide() || !(entity instanceof ServerPlayer player)) return stack;
        BlockPos pos = target(level, player);
        if (pos == null) return stack;
        if (!player.isCreative()) {
            if (ExileXp.of(player).calories().empty()) {
                Cue.spent(player);
                return stack;
            }
            ExileXp.of(player).calories().drain(DRAW_CALORIES);
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
        }
        boolean wet = level.isRaining() && level.getBiome(pos).value().hasPrecipitation();
        boolean open = level.canSeeSky(pos.above());
        double chance = player.isCreative() ? 1.0 : CampRules.bowDrillChance(Cooking.baseLevel(player), wet, open);
        if (player.getRandom().nextDouble() < chance) {
            BlockState state = level.getBlockState(pos);
            level.setBlock(pos, state.setValue(CampfireBlock.LIT, true), Block.UPDATE_ALL_IMMEDIATE);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
            level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6f, 1.2f);
        } else if (level instanceof ServerLevel server) {
            // no catch: the ember winks out in a thin curl of smoke (in the rain it hisses out)
            server.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 6, 0.08, 0.05, 0.08, 0.01);
            level.playSound(null, pos, wet && open ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.WOOD_HIT, SoundSource.BLOCKS,
                    wet && open ? 0.5f : 0.4f, wet && open ? 1.6f : 0.7f);
        }
        return stack;
    }

    /**
     * The draw's smoke and embers, sent from the server so everyone nearby sees the hearth build: a thin wisp at the
     * start, thickening smoke past halfway, then glowing embers and a first flicker in the last few strokes.
     */
    private static void drawEffects(ServerLevel level, BlockPos pos, double strength, int remaining) {
        if (remaining % 2 != 0) return;
        RandomSource r = level.random;
        double x = pos.getX() + 0.5, y = pos.getY() + 0.3, z = pos.getZ() + 0.5;
        int puffs = 1 + (int) (strength * 3);
        for (int i = 0; i < puffs; i++) {
            // count 0: the three "spread" values are the particle's velocity
            level.sendParticles(strength > 0.6 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE,
                    x + (r.nextDouble() - 0.5) * 0.25, y, z + (r.nextDouble() - 0.5) * 0.25, 0,
                    (r.nextDouble() - 0.5) * 0.01, 0.02 + 0.05 * strength, (r.nextDouble() - 0.5) * 0.01, 1.0);
        }
        if (strength > 0.45 && r.nextDouble() < strength) {
            level.sendParticles(ParticleTypes.SMALL_FLAME, x + (r.nextDouble() - 0.5) * 0.15, y - 0.05,
                    z + (r.nextDouble() - 0.5) * 0.15, 0, (r.nextDouble() - 0.5) * 0.02, 0.02 + 0.02 * r.nextDouble(),
                    (r.nextDouble() - 0.5) * 0.02, 1.0);
        }
        if (strength > 0.8 && remaining % 6 == 0) {
            level.sendParticles(ParticleTypes.LAVA, x, y, z, 1, 0.05, 0.0, 0.05, 0.0);
        }
    }

    /** The cold campfire the player is drilling, or null when they looked away. */
    private static BlockPos target(Level level, Player player) {
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        return lightable(level.getBlockState(hit.getBlockPos())) ? hit.getBlockPos() : null;
    }
}
