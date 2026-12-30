package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.weather.Forecast;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.explosive.ThrownCharge;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Perks that work by themselves, read on the player's tick (#3461). Each is shown to the holder alone:
 * <ul>
 *   <li><b>Smell Rain</b> ({@code storm_chasing.smell_rain}): outdoors, a minute or two before rain you hear it and
 *       feel the first drops, though the sky is clear.</li>
 *   <li><b>Count the Seconds</b> ({@code storm_chasing.count_the_seconds}): a lightning strike in sight shows how far
 *       off it fell on a dial, and a near one is marked.</li>
 *   <li><b>One Eye Open</b> ({@code getting_ambushed.one_eye_open}): asleep, you wake as soon as a hostile comes near
 *       the bed.</li>
 *   <li><b>Soul Sight</b> ({@code lich.soul_sight}): a faint soul light hangs over every creature near death.</li>
 *   <li><b>Dark Eyes</b> ({@code vampire.dark_eyes}): in darkness your eyes open to it.</li>
 *   <li><b>Sniff Powder</b> ({@code bomb_squad.sniff_powder}): gunpowder, TNT and lit charges a few blocks off, in the
 *       open or in a box, are marked with a sniff.</li>
 *   <li><b>Dowse</b> ({@code hydrology.dowse}): walk with a stick in hand and it dips over water under the ground: a dial
 *       for how near it lies.</li>
 *   <li><b>Read the Smoke</b> ({@code firemaking.read_the_smoke}): watch a fire in the open a few seconds and its smoke
 *       shows tomorrow's weather: sun, rain, snow or storm.</li>
 * </ul>
 */
public final class WeatherAndSensePerks {
    public static final String SMELL_RAIN = "storm_chasing.smell_rain", COUNT_THE_SECONDS = "storm_chasing.count_the_seconds",
            ONE_EYE_OPEN = "getting_ambushed.one_eye_open", SOUL_SIGHT = "lich.soul_sight", DARK_EYES = "vampire.dark_eyes",
            SNIFF_POWDER = "bomb_squad.sniff_powder", DOWSE = "hydrology.dowse", READ_THE_SMOKE = "firemaking.read_the_smoke";

    /** Smell Rain: how far ahead rain is smelled (two minutes). Count the Seconds: how far a strike is judged. */
    static final int RAIN_AHEAD = 2400, STRIKE_REACH = 192;
    /** One Eye Open: how near a hostile wakes you. Soul Sight: how far it shows and below what share of health. */
    static final double WAKE_REACH = 8, SOUL_REACH = 24, NEAR_DEATH = 0.25;
    /** Dark Eyes: the light at or under which the eyes open, and how long each opening lasts (over vanilla's flicker). */
    static final int DARK = 3, DARK_EYES_FOR = 260;
    /** Sniff Powder: how far it is smelled, and how long before the same spot is sniffed out again. */
    static final int POWDER_REACH = 5, RESNIFF = 200;
    /** Dowse: how deep the stick reaches. Read the Smoke: how far you watch from and for how many seconds. */
    static final int DOWSE_DEPTH = 24, SMOKE_REACH = 8, SMOKE_WATCH = 3;
    static final long DAY = 24_000;

    private static final String RAIN_SMELLED = "exile_rain_smelled", SMOKE_READ_DAY = "exile_smoke_read_day";

    /** Transient per-player state: the last dowsed column, the last powder sniffed and when, seconds of watching. */
    private static final class Senses {
        long dowsed = Long.MIN_VALUE, sniffed = Long.MIN_VALUE, sniffedAt;
        final UUID owner;
        final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> world;
        BlockPos fire;
        int watching;

        Senses(ServerPlayer p, UUID owner) {
            this.owner = owner;
            this.world = p.level().dimension();
        }
    }

    private static final Map<UUID, Senses> SENSES = new ConcurrentHashMap<>();

    private static Senses senses(ServerPlayer p) {
        UUID id = com.cybersicilian.exile_core.character.Characters.id(p);
        Senses old = SENSES.get(p.getUUID());
        if (old != null && old.owner.equals(id) && old.world.equals(p.level().dimension())) return old;
        var fresh = new Senses(p,id);
        SENSES.put(p.getUUID(),fresh);
        return fresh;
    }

    private WeatherAndSensePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(WeatherAndSensePerks::onTick);
        NeoForge.EVENT_BUS.addListener(WeatherAndSensePerks::onJoin);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) ->
                SENSES.remove(e.getEntity().getUUID()));
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        int t = p.tickCount;
        if (t % 10 == 0 && p.isSleeping() && ExileSkills.has(p, ONE_EYE_OPEN)) oneEyeOpen(p, level);
        if (t % 20 == 0) {
            Senses s = senses(p);
            if (ExileSkills.has(p, SOUL_SIGHT)) soulSight(p, level);
            if (ExileSkills.has(p, DOWSE)) dowse(p, level, s);
            if (ExileSkills.has(p, READ_THE_SMOKE)) readTheSmoke(p, level, s);
        }
        if (t % 40 == 0) {
            if (ExileSkills.has(p, DARK_EYES)) darkEyes(p, level);
            if (ExileSkills.has(p, SNIFF_POWDER)) sniffPowder(p, level, senses(p));
        }
        if (t % 100 == 0 && ExileSkills.has(p, SMELL_RAIN)) smellRain(p, level);
    }

    /** Smell Rain: once for each coming rain, a hush of it and a few drops around the player alone. */
    private static void smellRain(ServerPlayer p, ServerLevel level) {
        if (!level.canSeeSky(p.blockPosition().above())) return;
        Forecast.Outlook sky = Sky.outlook(level, p.blockPosition());
        if (!incoming(sky) || level.getBiome(p.blockPosition()).value().getPrecipitationAt(p.blockPosition())
                !=net.minecraft.world.level.biome.Biome.Precipitation.RAIN) return;
        long comes = level.getGameTime() + sky.inTicks();
        if (PerkAction.state(p).contains(RAIN_SMELLED)
                && Math.abs(PerkAction.state(p).getLong(RAIN_SMELLED) - comes) < RAIN_AHEAD) return;
        PerkAction.state(p).putLong(RAIN_SMELLED, comes);
        p.playNotifySound(SoundEvents.WEATHER_RAIN, SoundSource.WEATHER, 0.12f, 1.4f);
        level.sendParticles(p, ParticleTypes.DRIPPING_WATER, false, p.getX(), p.getY() + 2.5, p.getZ(), 6, 1.2, 0.3, 1.2, 0.0);
        ExileXp.awardFirst(p, Skill.named("storm_chasing"), 3.0, "smell_rain");
    }

    static boolean incoming(Forecast.Outlook sky) {
        return !sky.raining() && sky.inTicks()>0 && sky.inTicks()<=RAIN_AHEAD &&
                (sky.next()==Forecast.Change.RAIN || sky.next()==Forecast.Change.STORM);
    }

    /** Vanilla distance-delayed local sounds travel forty blocks per second. */
    static int travel(double distance) { return Math.max(1,(int)Math.round(distance/2)); }

    /** The private client timer starts on the bolt sound, never on a disk load. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getEntity() instanceof LightningBolt bolt) || !(e.getLevel() instanceof ServerLevel level)) return;
        for (ServerPlayer p : level.players()) {
            double far = p.distanceTo(bolt);
            if (far > STRIKE_REACH || !NicheActs.real(p) || !ExileSkills.has(p, COUNT_THE_SECONDS)) continue;
            ExileXp.awardFirst(p, Skill.named("storm_chasing"), 3.0, "count_the_seconds");
        }
    }

    /** One Eye Open: a hostile within reach of the bed wakes the sleeper at once. */
    private static void oneEyeOpen(ServerPlayer p, ServerLevel level) {
        if (FeatKit.feat(p, "heavy_sleeper")) return;
        AABB near = p.getBoundingBox().inflate(WAKE_REACH);
        if (level.getEntitiesOfClass(Mob.class, near, m -> m instanceof Enemy && m.isAlive()).isEmpty()) return;
        p.stopSleepInBed(true, true);
        p.playNotifySound(SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 0.8f, 1.3f);
        ExileXp.awardFirst(p, Skill.named("getting_ambushed"), 4.0, "one_eye_open");
    }

    /** Soul Sight: a soul flame over each creature near death, seen by the holder alone. */
    private static void soulSight(ServerPlayer p, ServerLevel level) {
        int shown = 0;
        for (LivingEntity x : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(SOUL_REACH),
                m -> m != p && m.isAlive() && m.getHealth() < m.getMaxHealth() * NEAR_DEATH)) {
            level.sendParticles(p, ParticleTypes.SOUL, false, x.getX(), x.getY() + x.getBbHeight() + 0.3, x.getZ(), 1, 0.05, 0.05, 0.05, 0.0);
            if (++shown >= 16) break;
        }
    }

    /** Dark Eyes: in darkness the eyes open (night vision, no icon), and close a while after the light returns. */
    private static void darkEyes(ServerPlayer p, ServerLevel level) {
        if (level.getMaxLocalRawBrightness(p.blockPosition().above()) > DARK) return;
        NightEdges.show(p, level);
        MobEffectInstance now = p.getEffect(MobEffects.NIGHT_VISION);
        if (now != null && (now.isInfiniteDuration() || now.getDuration() > DARK_EYES_FOR)) return;
        p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, DARK_EYES_FOR, 0, true, false, false));
        ExileXp.awardFirst(p, Skill.named("vampire"), 2.0, "dark_eyes");
    }

    /** Sniff Powder: the nearest powder, TNT or lit charge within reach is marked, with a sniff. */
    private static void sniffPowder(ServerPlayer p, ServerLevel level, Senses s) {
        BlockPos at = nearestPowder(p, level);
        if (at == null) return;
        long now = level.getGameTime();
        if (at.asLong() == s.sniffed && now - s.sniffedAt < RESNIFF) return;
        s.sniffed = at.asLong();
        s.sniffedAt = now;
        p.playNotifySound(SoundEvents.FOX_SNIFF, SoundSource.PLAYERS, 0.5f, 0.9f);
        Cue.mark(p, at);
        ExileXp.awardFirst(p, Skill.named("bomb_squad"), 3.0, "sniff_powder:" + at.asLong());
    }

    private static BlockPos nearestPowder(ServerPlayer p, ServerLevel level) {
        BlockPos c = p.blockPosition(), best = null;
        double bestD = Double.MAX_VALUE;
        AABB box = new AABB(c).inflate(POWDER_REACH);
        for (var x : level.getEntities((net.minecraft.world.entity.Entity) null, box, e -> e instanceof PrimedTnt || e instanceof ThrownCharge
                || e instanceof net.minecraft.world.entity.item.ItemEntity drop && powder(drop.getItem()))) {
            double d = x.distanceToSqr(p);
            if (d <= POWDER_REACH * POWDER_REACH && d < bestD) { bestD = d; best = x.blockPosition(); }
        }
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-POWDER_REACH, -POWDER_REACH, -POWDER_REACH), c.offset(POWDER_REACH, POWDER_REACH, POWDER_REACH))) {
            double d = pos.distSqr(c);
            if (d >= bestD || d > POWDER_REACH * POWDER_REACH || !level.hasChunkAt(pos)
                    || !level.getBlockState(pos).is(Blocks.TNT)) continue;
            if (d < bestD) { bestD = d; best = pos.immutable(); }
        }
        ChunkPos lo = new ChunkPos(c.offset(-POWDER_REACH, 0, -POWDER_REACH)), hi = new ChunkPos(c.offset(POWDER_REACH, 0, POWDER_REACH));
        for (int cx = lo.x; cx <= hi.x; cx++) {
            for (int cz = lo.z; cz <= hi.z; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    BlockPos pos = be.getBlockPos();
                    double d = pos.distSqr(c);
                    if (d >= bestD || d > POWDER_REACH * POWDER_REACH || !(be instanceof Container box2) || !holdsPowder(box2)) continue;
                    bestD = d;
                    best = pos;
                }
            }
        }
        return best;
    }

    private static boolean powder(ItemStack s) {
        return s.is(Items.GUNPOWDER) || s.is(Items.TNT) || BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().contains("powder_bomb");
    }

    static boolean holdsPowder(Container box) {
        if (box instanceof net.minecraft.world.RandomizableContainer loot && loot.getLootTable() != null) return false;
        for (int i = 0; i < box.getContainerSize(); i++) {
            ItemStack s = box.getItem(i);
            if (powder(s)) return true;
        }
        return false;
    }

    /** Dowse: walking a new column with a stick in hand, water under the ground makes it dip: a dial for how near. */
    private static void dowse(ServerPlayer p, ServerLevel level, Senses s) {
        if (!p.getMainHandItem().is(Items.STICK) || !p.onGround()) return;
        BlockPos feet = p.blockPosition();
        long column = BlockPos.asLong(feet.getX(), 0, feet.getZ());
        if (column == s.dowsed) return;
        s.dowsed = column;
        boolean underground = false;
        for (int d = 1; d <= DOWSE_DEPTH; d++) {
            BlockPos at = feet.below(d);
            FluidState f = level.getFluidState(at);
            if (f.is(FluidTags.WATER) && f.isSource()) {
                if (!underground) return;   // open water, not a hidden spring
                p.playNotifySound(SoundEvents.BAMBOO_HIT, SoundSource.PLAYERS, 0.5f, 0.7f);
                Cue.glance(p, Cue.hands(p), Cue.Gauge.WATER, 1.0 - (double) d / DOWSE_DEPTH, new ItemStack(Items.WATER_BUCKET));
                ExileXp.awardFirst(p, Skill.named("hydrology"), 3.0, "dowse:" + column);
                return;
            }
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) underground = true;
        }
    }

    /** Read the Smoke: a few seconds' watching of a lit fire under open sky shows tomorrow's weather, once a day. */
    private static void readTheSmoke(ServerPlayer p, ServerLevel level, Senses s) {
        HitResult hit = p.pick(SMOKE_REACH, 1.0f, false);
        BlockPos fire = hit instanceof BlockHitResult bh && hit.getType() == HitResult.Type.BLOCK ? bh.getBlockPos() : null;
        if (fire == null || !CampfireBlock.isLitCampfire(level.getBlockState(fire)) || !level.canSeeSky(fire.above())) {
            s.watching = 0;
            return;
        }
        long day = level.getDayTime() / DAY;
        if (!fire.equals(s.fire)) {
            s.fire = fire.immutable();
            s.watching = 0;
        }
        if (++s.watching < SMOKE_WATCH || PerkAction.state(p).getLong(SMOKE_READ_DAY) == day + 1) return;
        s.watching = 0;
        PerkAction.state(p).putLong(SMOKE_READ_DAY, day + 1);
        ItemStack sign = new ItemStack(forecast(level, fire, DAY));
        boolean foul = !sign.is(Items.SUNFLOWER);
        for (int i = 0; i < 6; i++) {
            level.sendParticles(p, ParticleTypes.CAMPFIRE_COSY_SMOKE, false, fire.getX() + 0.5, fire.getY() + 1.2 + i * 0.3,
                    fire.getZ() + 0.5 + (foul ? i * 0.25 : 0), 0, foul ? 0.02 : 0, foul ? 0.005 : 0.05, foul ? 0.02 : 0, 1.0);
        }
        Cue.show(p, fire, sign);
        ExileXp.awardFirst(p, Skill.named("firemaking"), 3.0, "read_the_smoke");
    }

    /**
     * The weather {@code ahead} ticks from now over {@code at}, as the thing that shows it: a lightning rod for a
     * storm, a snowball or a water bucket for snow or rain, a sunflower for a fair spell. Shared by Read the Smoke and
     * Naturalist's Weather Sign.
     */
    public static net.minecraft.world.item.Item forecast(ServerLevel level, BlockPos at, long ahead) {
        Forecast.Outlook sky = Sky.outlook(level, at);
        if (sky.thunderingIn(ahead)) return Items.LIGHTNING_ROD;
        if (!sky.rainingIn(ahead)) return Items.SUNFLOWER;
        Biome biome = level.getBiome(at).value();
        return biome.coldEnoughToSnow(at) ? Items.SNOWBALL : Items.WATER_BUCKET;
    }
}
