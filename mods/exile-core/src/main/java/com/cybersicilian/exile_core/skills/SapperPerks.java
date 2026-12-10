package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.explosive.ThrownCharge;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * Siegecraft's Sapper perks on charges (#2421; the charges are {@code explosive/}, Fuse Lore and Mines live there):
 * <ul>
 *   <li><b>Breaching Charge</b>: a charge of yours that goes off against a door or a wall (a solid block beside it)
 *       blows the door off its hinges, harms nothing inside but hostiles, and leaves containers whole.</li>
 *   <li><b>Defuse</b>: use an empty hand on someone else's lit TNT to pull its fuse and keep it, or on a hissing
 *       creeper to stop it swelling and make it forget you for a moment. (Anyone already snuffs a lit charge.)</li>
 *   <li><b>Undermine</b>: a charge of yours that goes off under something brings down what stood on the blocks it
 *       broke: each column above the crater falls, up to {@link #COLUMN} blocks high.</li>
 * </ul>
 */
public final class SapperPerks {
    public static final String BREACH = "siegecraft.breaching_charge", DEFUSE = "siegecraft.defuse", UNDERMINE = "siegecraft.undermine";
    /** Undermine: how high a column comes down, how far above the charge something must stand, and the most that fall. */
    static final int COLUMN = 12, UNDER = 4, MOST = 256;
    /** Undermine leaves what no black powder cuts (harder than deepslate) standing. */
    static final float FALLS_UP_TO = 3.0F;
    static final int FORGETS = 60;

    private SapperPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(SapperPerks::onBlast);
        NeoForge.EVENT_BUS.addListener(SapperPerks::onUse);
    }

    private static boolean has(ServerPlayer p, String perk) { return NicheActs.real(p) && ExileSkills.has(p, perk); }

    private static void onBlast(ExplosionEvent.Detonate e) {
        if (!(e.getExplosion().getDirectSourceEntity() instanceof ThrownCharge charge) || !(charge.getOwner() instanceof ServerPlayer p)
                || !(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos at = charge.blockPosition();
        if (has(p, UNDERMINE) && under(level, at)) undermine(level, e.getAffectedBlocks());
        if (has(p, BREACH) && againstWall(level, at)) breach(level, p, at, e);
    }

    /** Whether a door stands at or beside the charge, or a solid block beside it. */
    static boolean againstWall(ServerLevel level, BlockPos at) {
        if (level.getBlockState(at).is(BlockTags.DOORS)) return true;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockState s = level.getBlockState(at.relative(d));
            if (s.is(BlockTags.DOORS) || s.isFaceSturdy(level, at.relative(d), d.getOpposite())) return true;
        }
        return false;
    }

    private static void breach(ServerLevel level, ServerPlayer p, BlockPos at, ExplosionEvent.Detonate e) {
        e.getAffectedEntities().removeIf(x -> !(x instanceof Enemy));
        e.getAffectedBlocks().removeIf(pos -> level.getBlockEntity(pos) != null);
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
            BlockState s = level.getBlockState(pos);
            if (s.is(BlockTags.DOORS) || s.is(BlockTags.TRAPDOORS) || s.is(BlockTags.FENCE_GATES)) level.destroyBlock(pos.immutable(), true, p);
        }
    }

    /** Whether something stands over the charge: a solid block within {@link #UNDER} above it. */
    static boolean under(ServerLevel level, BlockPos at) {
        for (int y = 1; y <= UNDER; y++) {
            BlockPos up = at.above(y);
            if (level.getBlockState(up).isFaceSturdy(level, up, Direction.DOWN)) return true;
        }
        return false;
    }

    /** Each column standing on a block the blast breaks comes down, as falling blocks. */
    private static void undermine(ServerLevel level, List<BlockPos> broken) {
        Set<BlockPos> going = new HashSet<>(broken);
        int fell = 0;
        for (BlockPos base : broken) {
            for (int y = 1; y <= COLUMN && fell < MOST; y++) {
                BlockPos up = base.above(y);
                if (going.contains(up)) continue;
                BlockState s = level.getBlockState(up);
                float hard = s.getDestroySpeed(level, up);
                if (s.isAir() || !s.getFluidState().isEmpty() || hard < 0 || hard > FALLS_UP_TO || level.getBlockEntity(up) != null) break;
                FallingBlockEntity.fall(level, up, s);
                going.add(up);
                fell++;
            }
        }
    }

    /** Defuse. */
    private static void onUse(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.getMainHandItem().isEmpty()) return;
        Entity bomb = e.getTarget();
        if (bomb instanceof PrimedTnt tnt && tnt.getOwner() != p && has(p, DEFUSE)) {
            tnt.discard();
            ItemStack back = new ItemStack(Items.TNT);
            if (!p.getInventory().add(back)) p.drop(back, false);
        } else if (bomb instanceof Creeper creeper && creeper.getSwellDir() > 0 && !creeper.isIgnited() && has(p, DEFUSE)) {
            creeper.setSwellDir(-1);
            creeper.setTarget(null);
            creeper.getNavigation().stop();
            creeper.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, FORGETS, 3), p);
        } else {
            return;
        }
        p.serverLevel().sendParticles(ParticleTypes.SMOKE, bomb.getX(), bomb.getY() + 0.5, bomb.getZ(), 8, 0.2, 0.2, 0.2, 0.01);
        p.level().playSound(null, bomb.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6F, 1.4F);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }
}
