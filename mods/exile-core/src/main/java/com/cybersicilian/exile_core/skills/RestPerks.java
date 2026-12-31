package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.BodyHealth;
import java.util.WeakHashMap;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The body's own clock (#2421): eating, fasting, falling and lying down.
 * <ul>
 *   <li><b>Fasting's Break Fast</b>: the first meal after a whole day without one knits every limb.</li>
 *   <li><b>Fasting's Light on Your Feet</b>: while you're hungry (a quarter of your calories or less) you jump higher
 *       and falls hurt half as much.</li>
 *   <li><b>Fasting's Hollow</b>: while you're hungry, creatures that hunt by scent (wolves, foxes, bears, hoglins) can't
 *       take you as their mark, unless you've hurt them.</li>
 *   <li><b>Falling's Walk It Off</b>: for a minute after a fall hurts you, every second you walk knits a little.</li>
 *   <li><b>Falling's Cannonball</b>: landing in water throws it out: fires within 3 blocks go out
 *       and the foes there are soaked and slowed.</li>
 *   <li><b>Napping's Catnap</b>: lying in a bed for three seconds by day knits limbs,
 *       once every five minutes.</li>
 *   <li><b>Napping's Well Rested</b>: waking from a night in your home's bed gives five minutes of quicker work (Haste).</li>
 * </ul>
 */
public final class RestPerks {
    public static final String BREAK_FAST = "fasting.break_fast", LIGHT_FEET = "fasting.light_on_your_feet",
            WALK_IT_OFF = "falling.walk_it_off", CANNONBALL = "falling.cannonball", CATNAP = "napping.catnap",
            WELL_RESTED = "napping.well_rested", HOLLOW = "fasting.hollow";
    /** Hollow: creatures that hunt by scent (entity tag {@code exile_core:hunts_by_scent}). */
    static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> SCENT = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ENTITY_TYPE,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.cybersicilian.exile_core.ExileCore.MODID, "hunts_by_scent"));
    static final String KEY = "exile_rest";
    /** Break Fast: a whole day without a meal (ticks). */
    static final int FAST = 24000;
    /** Light on Your Feet: hungry at this share of calories or less. */
    static final double HUNGRY = 0.25;
    /** Walk It Off: how long after the fall (ticks) and what a walked second knits. */
    static final long WALK_WINDOW = 1200;
    static final float WALK_KNIT = 0.5F;
    /** Cannonball: the splash radius. */
    static final double SPLASH = 3;
    /** Catnap: what it knits and how often. */
    static final float NAP_KNIT = 6;
    static final long NAP_GAP = 6000;
    /** Well Rested: the morning's Haste (ticks). */
    static final int MORNING = 6000;

    private RestPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(RestPerks::onEat);
        NeoForge.EVENT_BUS.addListener(RestPerks::onFall);
        ServerPerkTicks.add(RestPerks::onTick);
        NeoForge.EVENT_BUS.addListener(RestPerks::onBed);
        NeoForge.EVENT_BUS.addListener(RestPerks::lying);
        NeoForge.EVENT_BUS.addListener(RestPerks::onWake);
        NeoForge.EVENT_BUS.addListener(RestPerks::onScent);
    }

    private static CompoundTag data(ServerPlayer p) {
        CompoundTag root = PerkAction.state(p);
        if (!root.contains(KEY)) root.put(KEY, new CompoundTag());
        return root.getCompound(KEY);
    }

    private static void onEat(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || FoodStacks.food(e.getItem()) == null) return;
        ate(p);
    }

    /** Placed foods, portions and table servings bypass the normal finish-use event. */
    public static void ate(ServerPlayer p) {
        var quest = PerkAction.state(p);
        boolean fullDay = quest.getInt("fastDay") >= FAST;
        quest.remove("fastDay");
        quest.remove("fastTicks");
        quest.remove("waterFast");
        quest.remove("belt");
        if (fullDay && NicheActs.real(p) && ExileSkills.has(p,BREAK_FAST)) {
            ExileBody.knit(p, 1000F);
            p.serverLevel().sendParticles(ParticleTypes.HEART, p.getX(), p.getY(1.2), p.getZ(), 4, 0.3, 0.2, 0.3, 0);
        }
    }

    static boolean low(ServerPlayer p) {
        double fraction = ExileXp.of(p).calories().fraction();
        return fraction > 0 && fraction < HUNGRY;
    }

    static boolean tighten(ServerPlayer p) {
        if (!low(p) || !ExileSkills.has(p,"fasting.tighten_the_belt") || !PerkAction.ready(p,"nextBelt",FAST)) return false;
        PerkAction.start(p,"belt",1000);
        com.cybersicilian.exile_core.cue.Cue.done(p.serverLevel(),p.blockPosition());
        return true;
    }

    public static boolean steady(ServerPlayer p) {
        return low(p) && PerkAction.active(p,"belt") && ExileSkills.has(p,"fasting.tighten_the_belt");
    }

    public static boolean onWater(ServerPlayer p) {
        return low(p) && PerkAction.active(p,"waterFast") && ExileSkills.has(p,"fasting.water_fast");
    }

    /** Count played ticks independently. A completed vision must never spend the next meal's healing. */
    static void countFast(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator() || p.isCreative() || !com.cybersicilian.exile_core.character.Characters.created(p)
                || com.cybersicilian.exile_core.body.Needs.off(p)) return;
        boolean vision = ExileSkills.has(p,OddJobsWaveFourPerks.VISION_QUEST);
        if (!vision && !ExileSkills.has(p,BREAK_FAST)) return;
        var quest = PerkAction.state(p);
        int day = quest.getInt("fastDay");
        if (day<FAST) quest.putInt("fastDay",day+1);
        if (!vision) return;
        int ticks = quest.getInt("fastTicks");
        if (ticks<3*FAST) quest.putInt("fastTicks",++ticks);
        if (fasted(ticks) && p.tickCount%100==0) FeatRest.seek(p,true);
    }

    static boolean fasted(int ticks) {
        return ticks >= 3*FAST;
    }

    static boolean visionReady(ServerPlayer p) {
        return fasted(PerkAction.state(p).getInt("fastTicks")) && NicheActs.real(p)
                && ExileSkills.has(p,OddJobsWaveFourPerks.VISION_QUEST);
    }

    private static boolean hungry(ServerPlayer p) {
        return ExileXp.of(p).calories().fraction() <= HUNGRY;
    }

    private static void onFall(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (hungry(p) && ExileSkills.has(p, LIGHT_FEET)) e.setDamageMultiplier(e.getDamageMultiplier() * 0.5F);
        if (e.getDistance()>0 && ExileSkills.has(p,WALK_IT_OFF)) {
            BodyHealth body = ExileBody.health(p);
            if (body!=null) impacts.put(p,new Impact(com.cybersicilian.exile_core.character.Characters.id(p),body.copy()));
        }
    }

    private record Impact(java.util.UUID owner, BodyHealth health) {}
    private static final WeakHashMap<ServerPlayer,Impact> impacts = new WeakHashMap<>();

    // Fall events precede damage. Record actual health lost, not height, and never mend pre-existing loss.
    private static void measureFall(ServerPlayer p, CompoundTag data, BodyHealth before) {
        BodyHealth after = ExileBody.health(p);
        if (after==null || !p.isAlive()) return;
        CompoundTag losses = new CompoundTag();
        for (var part : BodyPart.values()) {
            if (part==BodyPart.HEAD || part==BodyPart.TORSO || after.health(part)>=before.health(part)) continue;
            losses.putDouble(part.name(),before.health(part));
            losses.putDouble(part.name()+"Left",before.health(part)-after.health(part));
        }
        if (losses.isEmpty()) return;
        data.put("fallInjury",losses);
        data.putLong("fell",p.level().getGameTime());
        data.putFloat("walked",p.walkDist);
    }

    private static void mendFall(ServerPlayer p, CompoundTag data, long now) {
        if (!data.contains("fallInjury")) return;
        if (now-data.getLong("fell")>=WALK_WINDOW || !ExileSkills.has(p,WALK_IT_OFF)) {
            data.remove("fallInjury");
            return;
        }
        float distance = p.walkDist-data.getFloat("walked");
        data.putFloat("walked",p.walkDist);
        if (!p.onGround() || p.isPassenger() || distance<=1) return;
        var losses = data.getCompound("fallInjury");
        BodyHealth body = ExileBody.health(p);
        if (body==null) return;
        for (var part : BodyPart.values()) {
            String key = part.name();
            if (!losses.contains(key)) continue;
            double remaining = Math.min(losses.getDouble(key+"Left"),losses.getDouble(key)-body.health(part));
            if (remaining>0) remaining-=ExileBody.knit(p,part,(float)Math.min(remaining,WALK_KNIT));
            if (remaining>0) losses.putDouble(key+"Left",remaining);
            else {
                losses.remove(key);
                losses.remove(key+"Left");
            }
        }
        if (losses.isEmpty()) data.remove("fallInjury");
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        CompoundTag d = data(p);
        countFast(p);
        Impact before = impacts.remove(p);
        if (before!=null && com.cybersicilian.exile_core.character.Characters.is(p,before.owner()))
            measureFall(p,d,before.health());
        // Cannonball: the tick the faller meets the water
        boolean wet = p.isInWater();
        if (wet && !d.getBoolean("wet") && d.getFloat("drop") > 0 && ExileSkills.has(p, CANNONBALL)) splash(p);
        d.putBoolean("wet", wet);
        d.putFloat("drop", p.fallDistance);
        if (p.tickCount % 20 != 0) return;
        long now = p.level().getGameTime();
        mendFall(p,d,now);
        if (hungry(p) && ExileSkills.has(p,HOLLOW)) {
            for (var mob : MovePerks.chasers(p)) {
                if (!mob.getType().is(SCENT) || mob.getLastHurtByMob()==p) continue;
                MovePerks.lose(mob);
            }
        }
        // Light on Your Feet: a light jump while hungry
        if (hungry(p) && ExileSkills.has(p, LIGHT_FEET)) {
            p.addEffect(new MobEffectInstance(MobEffects.JUMP, 40, 0, true, false, true));
        }
    }

    public interface Soaked {
        void exile$soak(long until);
    }

    private static void splash(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        level.sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY() + 0.5, p.getZ(), 60, 1.5, 0.5, 1.5, 0.4);
        level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1.2F, 0.7F);
        com.cybersicilian.exile_core.explosive.Blasts.extinguish(level,p,p.position(),(float)SPLASH);
        for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(SPLASH),
                e -> e != p && p.distanceToSqr(e)<=SPLASH*SPLASH)) {
            near.clearFire();
            if (near instanceof net.minecraft.world.entity.Mob mob && MishapPerks.foe(p,mob)) {
                if (near instanceof Soaked wet) wet.exile$soak(level.getGameTime()+100);
                near.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1));
                level.sendParticles(ParticleTypes.DRIPPING_WATER,near.getX(),near.getEyeY(),near.getZ(),8,.3,.2,.3,0);
            }
        }
        p.clearFire();
    }

    /** Only override the time restriction. Distance, occupancy and unsafe beds still refuse the nap. */
    private static void onBed(net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent e) {
        ServerPlayer p = e.getEntity();
        if (e.getProblem() != net.minecraft.world.entity.player.Player.BedSleepingProblem.NOT_POSSIBLE_NOW
                || !e.getState().isBed(e.getLevel(),e.getPos(),p) || !LocalSky.dayAt(p.level(),e.getPos())
                || !NicheActs.real(p)) return;
        var d = data(p);
        boolean nap = ExileSkills.has(p,CATNAP)
                && (!d.contains("napped") || p.level().getGameTime()-d.getLong("napped")>=NAP_GAP);
        if (!nap && !FeatKit.feat(p,"cat_napper")) return;
        // Vanilla checks time before monsters, so a daytime override must perform the omitted safety check.
        boolean unsafe = com.cybersicilian.exile_core.world.weather.StormSleep.monstersNear(p,e.getPos());
        if (nap && !unsafe) d.putLong("catnap",p.level().getGameTime());
        e.setProblem(unsafe ? net.minecraft.world.entity.player.Player.BedSleepingProblem.NOT_SAFE : null);
    }

    private static void lying(net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isSleeping()) return;
        var d = data(p);
        boolean daytime = event.getProblem() == net.minecraft.world.entity.player.Player.BedSleepingProblem.NOT_POSSIBLE_NOW;
        if (!daytime && !d.contains("catnap")) return;
        var at = p.getSleepingPos().orElse(null);
        if (at == null || !p.level().getBlockState(at).isBed(p.level(),at,p)) {
            d.remove("catnap");
            return;
        }
        boolean anytime = FeatKit.feat(p,"cat_napper");
        if (daytime && anytime) event.setContinueSleeping(true);
        if (!d.contains("catnap")) return;
        long now = p.level().getGameTime(), elapsed = now-d.getLong("catnap");
        if (elapsed >= 0 && elapsed < 60) {
            event.setContinueSleeping(true);
            return;
        }
        d.remove("catnap");
        if (elapsed == 60 && ExileSkills.has(p,CATNAP)) {
            d.putLong("napped", now);
            ExileBody.knit(p,NAP_KNIT);
            p.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER,p.getX(),p.getY(1),p.getZ(),5,0.4,0.3,0.4,0);
        }
        if (!anytime) event.setContinueSleeping(false);
    }

    /** Well Rested: a full night in your home's bed. */
    private static void onWake(PlayerWakeUpEvent e) {
        if (e.getEntity() instanceof ServerPlayer sleeper) data(sleeper).remove("catnap");
        if (!(e.getEntity() instanceof ServerPlayer p) || e.wakeImmediately() || !p.isSleepingLongEnough() || !NicheActs.real(p)) return;
        boolean home = p.getSleepingPos().map(bed -> Houses.isHomeBed(p.serverLevel(), bed)).orElse(false);
        if (home && ExileSkills.has(p, WELL_RESTED)) p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, MORNING, 0));
    }

    /** Hollow: a scent hunter loses a hungry player it hasn't been hurt by. */
    private static void onScent(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e) {
        if (e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && e.getEntity().getType().is(SCENT)
                && e.getEntity().getLastHurtByMob() != p && NicheActs.real(p) && hungry(p) && ExileSkills.has(p, HOLLOW)) e.setCanceled(true);
    }
}
