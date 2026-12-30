package com.cybersicilian.exile_core.crime;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.skills.ExileSkills;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Arson 45's Firebomb (#1552): a bottle of ethanol with a rag, lit as it's thrown. It breaks on whatever it hits and
 * sets the ground round it alight, a 3x3 that {@value #RADIUS_BONUS} widens (+30% at Arson 99); what stands in it
 * burns. The fire is judged as Arson's lighting is ({@link Arson#setAlight}) where it breaks, for the thrower, and
 * every fire it sets is a place the claim mods may refuse ({@code Blasts.place}). The recipe's Arson 45 gate is the
 * unlock (ledger, explosives.csv).
 */
public final class Firebomb extends ThrowableItemProjectile {
    public static final String RADIUS_BONUS = "arson.firebomb_radius";
    /** Covers a 3x3 (its corners lie 1.41 out); the bonus grows it past that. */
    static final double RADIUS = 1.5;
    static final int BURN_SECONDS = 6;

    public Firebomb(EntityType<? extends Firebomb> type, Level level) {
        super(type, level);
    }

    public Firebomb(Level level, LivingEntity thrower) {
        super(CrimeItems.THROWN_FIREBOMB.get(), thrower, level);
    }

    @Override
    protected Item getDefaultItem() {
        return CrimeItems.FIREBOMB.get();
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel level)) return;
        BlockPos at = hit instanceof BlockHitResult b ? b.getBlockPos().relative(b.getDirection()) : BlockPos.containing(hit.getLocation());
        BlockPos struck = hit instanceof BlockHitResult b ? b.getBlockPos() : at.below();
        burst(level, getOwner(), at, struck);
        discard();
    }

    /** The radius a thrower's firebomb burns: 1.5 blocks, widened by the bonus. */
    public static double radius(@Nullable Entity thrower) {
        double bonus = thrower instanceof ServerPlayer p ? Mth.clamp(ExileSkills.bonus(p, RADIUS_BONUS), 0, 1) : 0;
        return RADIUS * (1 + bonus);
    }

    /**
     * The bottle breaks at {@code at} (the open cell it reached; {@code struck} the block it hit): fire in every open
     * cell within the radius that can hold it, a step up or down included, and what stands there alight. Returns how
     * many fires it set.
     */
    public static int burst(ServerLevel level, @Nullable Entity thrower, BlockPos at, BlockPos struck) {
        double r = radius(thrower);
        int reach = Mth.ceil(r), set = 0;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (dx * dx + dz * dz > r * r) continue;
                for (int dy : new int[] {0, -1, 1}) {
                    BlockPos cell = at.offset(dx, dy, dz);
                    if (!level.getBlockState(cell).isAir() || !BaseFireBlock.canBePlacedAt(level, cell, Direction.UP)) continue;
                    if (com.cybersicilian.exile_core.explosive.Blasts.place(level, thrower, cell, BaseFireBlock.getState(level, cell))) {
                        if (thrower instanceof ServerPlayer player) FireSpread.start(player, level, struck, cell);
                        set++;
                    }
                    break;
                }
            }
        }
        Vec3 c = Vec3.atBottomCenterOf(at);
        for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, new AABB(at).inflate(r, 1, r), LivingEntity::isAlive)) {
            if (v.position().distanceToSqr(c.x, v.getY(), c.z) <= r * r) v.igniteForSeconds(BURN_SECONDS);
        }
        level.playSound(null, at, SoundEvents.GLASS_BREAK, SoundSource.NEUTRAL, 1.0F, 0.9F);
        Cue.burst(level, c.add(0, 0.3, 0), SoundEvents.FIRECHARGE_USE, 0.8F, 0.8F, ParticleTypes.FLAME, 40);
        if (set > 0 && thrower instanceof ServerPlayer p) Arson.setAlight(p, level, struck);
        return set;
    }

    /** The firebomb as carried: the use key lights the rag and throws it. */
    public static final class Bottle extends Item {
        public Bottle(Properties props) {
            super(props);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SPLASH_POTION_THROW, SoundSource.PLAYERS,
                    0.6F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
            if (!level.isClientSide) {
                Firebomb bomb = new Firebomb(level, player);
                bomb.setItem(stack);
                bomb.shootFromRotation(player, player.getXRot(), player.getYRot(), -20.0F, 0.6F, 1.0F);
                level.addFreshEntity(bomb);
            }
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.consume(1, player);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
    }
}
