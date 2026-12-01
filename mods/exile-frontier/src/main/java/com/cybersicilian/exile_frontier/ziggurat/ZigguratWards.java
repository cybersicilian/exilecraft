package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile.rules.ziggurat.ZigguratPlan;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * A floor's wards (docs/ziggurat.md): crystal obelisks raised when the floor wakes, each afflicting anyone within
 * eight blocks every two seconds until it is shattered. A strike (or an arrow) cracks a ward once; at its floor's
 * count it shatters.
 */
public final class ZigguratWards {
    static final double REACH = 8.0;
    /** A grave ward raises a minion every this many pulses, while fewer than three of its raising live. */
    private static final int GRAVE_EVERY = 5, GRAVE_CAP = 3;

    private ZigguratWards() {
    }

    /**
     * Raises a floor's wards at random standable spots away from the landing and the Egress Stone, never on a parkour
     * floor's sinking sand, where nobody could stand to strike them.
     */
    static void place(ServerLevel level, Ziggurat zg, int floor) {
        zg.wards.clear();
        List<ZigguratPlan.Ward> kinds = ZigguratPlan.wardsAt(floor);
        BlockPos landing = ZigguratMonsters.landing(zg, floor);
        BlockState ward = ZigguratRegistry.ZIGGURAT_WARD.get().defaultBlockState();
        for (int i = 0; i < ZigguratPlan.wards(floor); i++) {
            BlockPos p = ZigguratMonsters.spot(level, zg, floor, landing, 5);
            if (p == null || p.distManhattan(zg.egress(floor)) < 4
                    || level.getBlockState(p.below()).is(ZigguratRegistry.SINKING_SAND.get())) {
                continue;
            }
            level.setBlockAndUpdate(p, ward);
            zg.wards.add(new Ziggurat.WardSpot(p.immutable(), kinds.get(level.random.nextInt(kinds.size()))));
        }
    }

    /** True while the ward at this spot still stands. */
    static boolean standing(ServerLevel level, Ziggurat.WardSpot w) {
        return level.getBlockState(w.pos()).is(ZigguratRegistry.ZIGGURAT_WARD.get());
    }

    /** One pulse of every standing ward on the floor in play. */
    static void pulse(ServerLevel level, Ziggurat zg, long time) {
        int floor = zg.run.reached();
        for (Ziggurat.WardSpot w : zg.wards) {
            if (!standing(level, w)) {
                continue;
            }
            BlockPos p = w.pos();
            ringOf(level, p);
            if (w.kind() == ZigguratPlan.Ward.GRAVE) {
                if ((time / 40) % GRAVE_EVERY == 0 && nearParty(level, zg, p, 16)
                        && ZigguratMonsters.alive(level, zg, floor) < ZigguratPlan.monsters(floor, zg.party.size()) + GRAVE_CAP) {
                    ZigguratMonsters.raise(level, zg, floor, p);
                    level.playSound(null, p, SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.HOSTILE, 0.8F, 0.5F);
                }
                continue;
            }
            for (ServerPlayer pl : level.players()) {
                if (pl.isCreative() || pl.isSpectator() || pl.distanceToSqr(p.getCenter()) > REACH * REACH) {
                    continue;
                }
                switch (w.kind()) {
                    case SEARING -> {
                        pl.igniteForSeconds(3.0F);
                        level.sendParticles(ParticleTypes.FLAME, pl.getX(), pl.getY() + 1, pl.getZ(), 10, 0.3, 0.6, 0.3, 0.02);
                    }
                    case SHROUD -> {
                        pl.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0));
                        pl.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
                    }
                    case LEADEN -> {
                        pl.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                        pl.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 80, 1));
                    }
                    case HEX -> pl.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
                    default -> {
                    }
                }
            }
        }
    }

    /** A faint ring of glints at a ward's reach, so you can see where its power ends. */
    private static void ringOf(ServerLevel level, BlockPos p) {
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8;
            level.sendParticles(ZigguratRegistry.GLINT.get(), p.getX() + 0.5 + Math.cos(a) * REACH, p.getY() + 0.3,
                    p.getZ() + 0.5 + Math.sin(a) * REACH, 1, 0, 0, 0, 0);
        }
    }

    private static boolean nearParty(ServerLevel level, Ziggurat zg, BlockPos p, double r) {
        for (ServerPlayer pl : level.players()) {
            if (zg.party.contains(pl.getUUID()) && pl.distanceToSqr(p.getCenter()) < r * r) {
                return true;
            }
        }
        return false;
    }

    /** One strike on a ward: it cracks, and shatters at its floor's count. */
    static void strike(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!s.is(ZigguratRegistry.ZIGGURAT_WARD.get())) {
            return;
        }
        ZigguratData data = ZigguratData.get(level.getServer());
        Ziggurat zg = data.at(pos).orElse(null);
        int floor = zg == null ? 0 : zg.roomFloor(pos);
        int need = floor == 0 ? 1 : ZigguratPlan.wardHits(floor);
        int hits = s.getValue(WardBlock.HITS) + 1;
        if (hits >= need) {
            level.removeBlock(pos, false);
            level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1.5F, 0.6F);
            level.sendParticles(ZigguratRegistry.GLINT.get(), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    40, 0.6, 0.8, 0.6, 0.15);
            if (zg != null) {
                data.changed();
            }
        } else {
            level.setBlockAndUpdate(pos, s.setValue(WardBlock.HITS, Math.min(7, hits)));
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 1.2F, 0.6F + hits * 0.1F);
        }
    }

    @SubscribeEvent
    public static void struck(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START
                || !event.getLevel().getBlockState(event.getPos()).is(ZigguratRegistry.ZIGGURAT_WARD.get())
                || event.getEntity().isCreative()) {
            return;
        }
        event.setCanceled(true);
        if (event.getLevel() instanceof ServerLevel level) {
            strike(level, event.getPos());
        }
    }

    @SubscribeEvent
    public static void shot(ProjectileImpactEvent event) {
        HitResult hit = event.getRayTraceResult();
        if (hit.getType() == HitResult.Type.BLOCK && event.getProjectile().level() instanceof ServerLevel level) {
            strike(level, ((BlockHitResult) hit).getBlockPos());
        }
    }
}
