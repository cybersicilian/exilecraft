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

/** Keep a directed breach separate from an undermining blast or tripped mine. */
public final class SapperPerks {
    public static final String BREACH = "siegecraft.breaching_charge", DEFUSE = "siegecraft.defuse", UNDERMINE = "siegecraft.undermine";
    /** Undermine: how far above the charge something must stand, and the most that fall. */
    static final int UNDER = 4, MOST = 256;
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
        if (charge.tripped()) return;
        switch (charge.kind().burst) {
            case HEAVE, SHATTER, FRAG -> {}
            default -> { return; }
        }
        BlockPos at = charge.blockPosition();
        if (has(p, BREACH) && againstWall(level, at) && !(has(p, UNDERMINE)
                && charge.boreDirection() == Direction.UP && under(level, at))) {
            breach(level, p, at, charge.boreDirection(), e);
        } else if (has(p, UNDERMINE) && under(level, at)) {
            undermine(level, p, e.getAffectedBlocks());
        }
    }

    /** Whether a door stands at or beside the charge, or a solid block beside it. */
    static boolean againstWall(ServerLevel level, BlockPos at) {
        if (level.getBlockState(at).is(BlockTags.DOORS)) return true;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockState s = level.getBlockState(at.relative(d));
            if (door(s) || s.isFaceSturdy(level, at.relative(d), d.getOpposite())) return true;
        }
        return false;
    }

    private static boolean protectedBlock(ServerLevel level, ServerPlayer p, BlockPos pos) {
        return !level.hasChunkAt(pos) || !PerkAction.allowed(p, pos) || level.getBlockEntity(pos) != null
                || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(level, pos, p);
    }

    private static boolean door(BlockState s) {
        return s.is(BlockTags.DOORS) || s.is(BlockTags.TRAPDOORS) || s.is(BlockTags.FENCE_GATES);
    }

    private static void breach(ServerLevel level, ServerPlayer p, BlockPos at, Direction facing, ExplosionEvent.Detonate e) {
        // Choose the struck face, preferring an actual door. Only the aperture takes the blast.
        BlockPos opening = door(level.getBlockState(at)) ? at : null;
        if (opening == null && facing.getAxis().isHorizontal()
                && level.getBlockState(at.relative(facing)).isFaceSturdy(level, at.relative(facing), facing.getOpposite()))
            opening = at.relative(facing);
        for (var side : Direction.Plane.HORIZONTAL) {
            var pos = at.relative(side);
            var state = level.getBlockState(pos);
            if (door(state)) { opening = pos; break; }
            if (opening == null && state.isFaceSturdy(level, pos, side.getOpposite())) opening = pos;
        }
        if (opening == null) return;
        e.getAffectedEntities().clear();
        BlockPos foot = opening;
        if (door(level.getBlockState(foot)) && door(level.getBlockState(foot.below()))) foot = foot.below();
        var aperture = Set.of(foot, foot.above());
        e.getAffectedBlocks().removeIf(pos -> !aperture.contains(pos) || protectedBlock(level, p, pos));
        for (var pos : aperture) {
            if (protectedBlock(level, p, pos)) continue;
            var state = level.getBlockState(pos);
            float hardness = state.getDestroySpeed(level, pos);
            if (hardness < 0 || hardness > 5 || !state.getFluidState().isEmpty()) continue;
            if (door(state) || state.isSolidRender(level, pos)) {
                e.getAffectedBlocks().remove(pos);
                p.gameMode.destroyBlock(pos);
            }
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

    /** Follow the wall up and around corners while adjacent spans have lost their support. */
    private static void undermine(ServerLevel level, ServerPlayer p, List<BlockPos> broken) {
        Set<BlockPos> going = new HashSet<>();
        for (var b : broken) if (!level.getBlockState(b).isAir() && !protectedBlock(level,p,b)) going.add(b);
        var pending = new java.util.ArrayDeque<>(going);
        int limit = going.size() + MOST;
        while (!pending.isEmpty() && going.size() < limit) {
            var base = pending.remove();
            for (var side : Direction.values()) {
                if (side == Direction.DOWN || going.size() >= limit) continue;
                var pos = base.relative(side);
                if (going.contains(pos) || !level.hasChunkAt(pos)) continue;
                var s = level.getBlockState(pos);
                if (s.isAir() || !s.getFluidState().isEmpty() || !s.isSolid() || protectedBlock(level,p,pos)) continue;
                float hardness = s.getDestroySpeed(level, pos);
                if (hardness < 0 || hardness > FALLS_UP_TO) continue;
                boolean exposed = false;
                for (Direction face : Direction.Plane.HORIZONTAL) {
                    var adjacent = pos.relative(face);
                    if (level.hasChunkAt(adjacent) && level.getBlockState(adjacent).isAir()) {
                        exposed = true;
                        break;
                    }
                }
                if (!exposed) continue;
                if (side != Direction.UP && !going.contains(pos.below())
                        && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) continue;
                var check = new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(level, pos, s, p);
                if (NeoForge.EVENT_BUS.post(check).isCanceled() || !level.getBlockState(pos).equals(s)) continue;
                FallingBlockEntity.fall(level, pos, s);
                going.add(pos);
                pending.add(pos);
            }
        }
    }

    public interface Fuse {
        void exile$defuse();
    }

    /** Defuse. */
    private static void onUse(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.getMainHandItem().isEmpty()) return;
        Entity bomb = e.getTarget();
        if (bomb instanceof PrimedTnt tnt && !tnt.isRemoved() && has(p, DEFUSE)) {
            tnt.discard();
            ItemStack back = ChargeMarks.snuffed();
            if (!p.getInventory().add(back)) p.drop(back, false);
        } else if (bomb instanceof Creeper creeper && (creeper.getSwellDir() > 0 || creeper.isIgnited()) && has(p, DEFUSE)) {
            ((Fuse) creeper).exile$defuse();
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
