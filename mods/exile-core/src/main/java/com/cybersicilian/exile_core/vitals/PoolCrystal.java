package com.cybersicilian.exile_core.vitals;

import com.cybersicilian.exile.rules.Attribute;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A Life, Stamina or Mana Crystal: used, it raises its pool for good, one raise of its {@link Attribute} kept by the
 * character, up to {@link Attribute#MOST}. At the most it rings dull and stays in hand, so it can still be set into
 * armour as a Tinkers modifier (Lifebound, Tireless, Starlit), or set down as a glowing block with an aura.
 */
public final class PoolCrystal extends Item {
    private final Attribute pool;

    public PoolCrystal(Attribute pool, Properties properties) {
        super(properties);
        this.pool = pool;
    }

    public Attribute pool() { return pool; }

    /** Sneak and use it on a face to set it there as a block that glows and gives its aura ({@link PlacedCrystal}). */
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || !player.isSecondaryUseActive()) return InteractionResult.PASS;
        Crystals.Kind kind = Crystals.Kind.of(pool);
        BlockPlaceContext place = new BlockPlaceContext(ctx);
        if (!place.canPlace()) return InteractionResult.FAIL;
        BlockState state = Crystals.block(kind, Crystals.Stage.CRYSTAL).getStateForPlacement(place);
        Level level = ctx.getLevel();
        if (state == null || !state.canSurvive(level, place.getClickedPos())) return InteractionResult.FAIL;
        if (!level.isClientSide) {
            level.setBlock(place.getClickedPos(), state, Block.UPDATE_ALL);
            level.playSound(null, place.getClickedPos(), SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.BLOCKS, 1f, pitch());
            ctx.getItemInHand().consume(1, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        if (!Vitals.takeIn(sp, pool)) {
            sp.playNotifySound(SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.6f, 0.5f);
            return InteractionResultHolder.fail(stack);
        }
        stack.consume(1, player);
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, pitch());
        if (level instanceof ServerLevel sl) {
            sl.sendParticles(particle(), player.getX(), player.getY() + 1, player.getZ(), 16, .3, .6, .3, .03);
        }
        return InteractionResultHolder.consume(stack);
    }

    private float pitch() {
        return switch (pool) {
            case VITALITY -> 0.6f;
            case STAMINA -> 1.0f;
            case FOCUS -> 0.8f;
        };
    }

    private net.minecraft.core.particles.SimpleParticleType particle() {
        return switch (pool) {
            case VITALITY -> ParticleTypes.HEART;
            case STAMINA -> ParticleTypes.CLOUD;
            case FOCUS -> ParticleTypes.END_ROD;
        };
    }
}
