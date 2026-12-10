package com.cybersicilian.exile_core.crime;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.CrimeActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/**
 * Grave Robbing's dead (#1501). The first take from a crypt's coffin or chest wakes its dead one time in three, less
 * the bonus: a husk in the desert, a stray in the cold, else a zombie or a skeleton, risen beside it and after you.
 * <ul>
 *   <li>20 Fresh Earth: opening a crypt's container marks (a puff of dust) every other grave within 16 blocks that
 *       still holds goods: an unopened coffin or chest, suspicious sand or gravel.</li>
 *   <li>70 Hush Now: what a robbed grave wakes stays down.</li>
 *   <li>Quiet Spade: digging or brushing in a crypt sends no vibration (sculk and wardens don't hear it).</li>
 *   <li>Witching Hour: between midnight and dawn, a crypt store's grave goods roll twice ({@link Stores#moreFinds}).</li>
 *   <li>Restless Help: at night, the dead a grave you rob wakes fight beside you for a minute, Hush Now or not.</li>
 *   <li>Let Them Lie: a crypt's spawners raise nothing while you're within 16 blocks.</li>
 * </ul>
 * Heirloom (45) waits on lost artifacts (R9) and Barrow King (99) on a crypt's master tomb (#1553).
 */
public final class Graves {
    public static final String QUIET_SPADE = "grave_robbing.quiet_spade", WITCHING_HOUR = "grave_robbing.witching_hour",
            RESTLESS_HELP = "grave_robbing.restless_help", LET_THEM_LIE = "grave_robbing.let_them_lie";
    public static final String GRAVE_GOODS = "grave_robbing.grave_goods", WAKE = "grave_robbing.chance_robbed_grave";
    public static final int FRESH_EARTH = 20, HUSH_NOW = 70;
    static final double WAKE_CHANCE = 1.0 / 3, FRESH_REACH = 16, LIE_REACH = 16;
    static final int ALLY_TICKS = 1200, MAX_MARKS = 12;
    /** On a risen dead fighting for a player: whose. Its glow is its minute; when the glow ends, it lies down. */
    static final String ALLY = "exile_restless_for";

    public Graves() {}

    static int level(ServerPlayer p) { return CrimeActs.level(p, "grave_robbing"); }

    /** Midnight to dawn, by the sun over {@code pos} (#1689). */
    public static boolean witching(ServerLevel level, BlockPos pos) {
        long t = LocalSky.tickOfDayAt(level, pos);
        return t >= 18000 && t < 23000;
    }

    // ---- waking the dead ---------------------------------------------------------------------------------------

    /** A grave robbed for the first time by {@code p}: one time in three, less the bonus, its dead wake. */
    static void robbed(ServerPlayer p, ServerLevel level, BlockPos pos) {
        double chance = WAKE_CHANCE * (1 - Mth.clamp(ExileSkills.bonus(p, WAKE), 0, 1));
        if (p.getRandom().nextDouble() < chance) wake(p, level, pos);
    }

    /** The grave's dead wake: after {@code p}, or beside them (Restless Help at night), or not at all (Hush Now). */
    public static @Nullable Mob wake(ServerPlayer p, ServerLevel level, BlockPos pos) {
        boolean helps = LocalSky.isNightAt(level, pos) && ExileSkills.has(p, RESTLESS_HELP);
        if (!helps && level(p) >= HUSH_NOW) return null;
        Mob dead = rise(level, pos);
        if (dead == null) return null;
        if (helps) ally(dead, p.getUUID());
        level.addFreshEntityWithPassengers(dead);
        if (!helps) dead.setTarget(p);
        Cue.burst(level, dead.position().add(0, 0.5, 0), SoundEvents.ROOTED_DIRT_BREAK, 1.0F, 0.6F, ParticleTypes.SMOKE, 12);
        return dead;
    }

    /** The dead that fit the place, standing beside {@code pos}; null when there's no room. */
    static @Nullable Mob rise(ServerLevel level, BlockPos pos) {
        Holder<Biome> biome = level.getBiome(pos);
        EntityType<? extends Mob> type = biome.is(Tags.Biomes.IS_DESERT) ? EntityType.HUSK
                : biome.is(Tags.Biomes.IS_COLD) || biome.is(Tags.Biomes.IS_SNOWY) ? EntityType.STRAY
                : level.random.nextBoolean() ? EntityType.ZOMBIE : EntityType.SKELETON;
        for (BlockPos at : List.of(pos.above(), pos.north(), pos.south(), pos.east(), pos.west())) {
            if (!level.noCollision(type.getSpawnAABB(at.getX() + 0.5, at.getY(), at.getZ() + 0.5))) continue;
            Mob mob = type.create(level);
            if (mob == null) return null;
            mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360F, 0F);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.TRIGGERED, null);
            return mob;
        }
        return null;
    }

    /** Restless Help: the risen dead hunts monsters, not players, and glows for its minute. */
    static void ally(Mob dead, UUID with) {
        dead.getPersistentData().putUUID(ALLY, with);
        dead.addEffect(new MobEffectInstance(MobEffects.GLOWING, ALLY_TICKS, 0, false, false));
        dead.setPersistenceRequired();
        fightsFor(dead);
    }

    private static void fightsFor(Mob dead) {
        dead.targetSelector.removeAllGoals(g -> true);
        dead.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(dead, Monster.class, 10, true, false,
                t -> !t.getPersistentData().contains(ALLY)));
        dead.setTarget(null);
    }

    public static boolean ally(Mob mob) { return mob.getPersistentData().hasUUID(ALLY); }

    /** Goals aren't saved: an ally loaded again fights for its player again, or lies down if its minute is over. */
    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof Mob m) || !ally(m) || !e.loadedFromDisk()) return;
        if (m.hasEffect(MobEffects.GLOWING)) fightsFor(m);
        else e.setCanceled(true);
    }

    /** Its minute is up: it crumbles back into the earth. */
    @SubscribeEvent
    public void onGlowEnds(MobEffectEvent.Expired e) {
        if (!(e.getEntity() instanceof Mob m) || !ally(m) || e.getEffectInstance() == null
                || !e.getEffectInstance().is(MobEffects.GLOWING) || !(m.level() instanceof ServerLevel level)) return;
        Cue.burst(level, m.position().add(0, 0.5, 0), SoundEvents.ROOTED_DIRT_BREAK, 1.0F, 0.8F, ParticleTypes.SMOKE, 12);
        m.discard();
    }

    // ---- Fresh Earth -------------------------------------------------------------------------------------------

    /** A crypt container opened: from 20, the other graves near that still hold goods are marked. */
    static void opened(ServerPlayer p, ServerLevel level, BlockPos from) {
        if (level(p) >= FRESH_EARTH) freshEarth(p, level, from);
    }

    /** Marks the graves within reach of {@code from} that still hold goods; returns how many. */
    public static int freshEarth(ServerPlayer p, ServerLevel level, BlockPos from) {
        int n = 0;
        ChunkPos c = new ChunkPos(from);
        for (int cx = c.x - 1; cx <= c.x + 1; cx++) {
            for (int cz = c.z - 1; cz <= c.z + 1; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    BlockPos at = be.getBlockPos();
                    if (at.equals(from) || !at.closerThan(from, FRESH_REACH) || !holdsGoods(be, p) || !CrimeActs.inCrypt(level, at)) continue;
                    Cue.mark(p, at);
                    if (++n >= MAX_MARKS) return n;
                }
            }
        }
        return n;
    }

    static boolean holdsGoods(BlockEntity be, ServerPlayer p) {
        if (be instanceof BrushableBlockEntity) return true;
        if (be instanceof RandomizableContainer r && r.getLootTable() != null) return true;
        return be instanceof Container c && !c.isEmpty() && !Stores.takenBy(be, p);
    }

    // ---- Quiet Spade and Let Them Lie --------------------------------------------------------------------------

    /** Quiet Spade: a break or a brush in a crypt makes no vibration. */
    @SubscribeEvent
    public void onVibration(VanillaGameEvent e) {
        if (!(e.getCause() instanceof ServerPlayer p) || !(e.getLevel() instanceof ServerLevel level)) return;
        Holder<GameEvent> ev = e.getVanillaEvent();
        if (!ev.is(GameEvent.BLOCK_DESTROY.key()) && !ev.is(GameEvent.BLOCK_CHANGE.key())) return;
        if (ExileSkills.has(p, QUIET_SPADE) && CrimeActs.inCrypt(level, BlockPos.containing(e.getEventPosition()))) e.setCanceled(true);
    }

    /** Let Them Lie: a crypt's spawner raises nothing while one of its holders is near. */
    @SubscribeEvent
    public void onSpawnerSpawn(FinalizeSpawnEvent e) {
        if (e.getSpawnType() != MobSpawnType.SPAWNER) return;
        ServerLevel level = e.getLevel().getLevel();
        Vec3 at = new Vec3(e.getX(), e.getY(), e.getZ());
        boolean lying = level.players().stream().anyMatch(pl -> pl.position().closerThan(at, LIE_REACH)
                && ExileSkills.has(pl, LET_THEM_LIE));
        if (lying && CrimeActs.inCrypt(level, BlockPos.containing(at))) e.setSpawnCancelled(true);
    }
}
