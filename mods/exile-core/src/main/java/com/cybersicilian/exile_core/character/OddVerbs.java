package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;

/**
 * What the second pass of classes and species does that the levers can't say (docs/characters.md; Ian, 2026-12-04:
 * "classes and species to accommodate the new skills"). The class boons: {@link #SILVER_TONGUE} (read by
 * {@link Characters} with the first impression), {@link #QUICK_DRAW}, {@link #ALWAYS_ROOM}, {@link #IDLE_MENDING},
 * {@link #TERRIER} and {@link #MARKED} (shown by {@link CharacterVerbs}' outlines). The species' verbs and prices:
 * {@link #SPORE_PUFF}, {@link #OVERHEATS}, {@link #HIBERNATE}, {@link #VERMIN_KIN} and {@link #PLAY_DEAD}. The other
 * new boons and species are levers only.
 */
public final class OddVerbs {
    /** Con artist: townsfolk start warmer to you. */
    static final String SILVER_TONGUE = "silver_tongue";
    /** Highwayman: blows on a foe that isn't after you hit twice as hard. */
    static final String QUICK_DRAW = "quick_draw";
    /** Gourmand: eat when full. */
    static final String ALWAYS_ROOM = "always_room";
    /** Layabout: stood still a while, your wounds close. */
    static final String IDLE_MENDING = "idle_mending";
    /** Ratcatcher: vermin die to one blow. */
    static final String TERRIER = "terrier";
    /** Bounty hunter: the last foe struck shows through walls for a minute. */
    static final String MARKED = "marked";
    /** Sporeling: whoever strikes you up close is blinded and slowed a moment. */
    static final String SPORE_PUFF = "spore_puff";
    /** Floekin: in hot lands under open sky by day, slow and weak. */
    static final String OVERHEATS = "overheats";
    /** Ursan: a night's sleep mends every wound. */
    static final String HIBERNATE = "hibernate";
    /** Gnawling: vermin leave you be unless struck. */
    static final String VERMIN_KIN = "vermin_kin";
    /** Possumkin: crouched still under half health, foes lose sight of you. */
    static final String PLAY_DEAD = "play_dead";

    /** How much warmer a silver tongue starts townsfolk, the Notorious flaw's figure the other way. */
    static final int SILVER = FlawVerbs.NOTORIETY;
    static final int QUICK_EVERY = 20 * 6, IDLE_SECONDS = 10, MARK_TICKS = 20 * 60, PUFF_TICKS = 40, PUFF_EVERY = 20 * 8;
    static final double MARK_RANGE = 48, PUFF_REACH = 4, DEAD_WATCH = 24;
    /** A biome's base temperature above which a Floekin overheats: deserts, savannas and badlands. */
    static final float HOT = 1.0f;
    public static final TagKey<EntityType<?>> VERMIN = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath("exile_core", "vermin"));

    private record Mark(UUID target, long until) {}

    /** Where each idle player stood a second ago, and for how many seconds it hasn't moved. */
    private static final Map<UUID, Vec3> STOOD = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> IDLE = new ConcurrentHashMap<>();
    private static final Map<UUID, Mark> MARKS = new ConcurrentHashMap<>();

    private static boolean has(Player p, String verb) { return Characters.has(p, verb); }

    // ---- once a second (CharacterVerbs.tick) -------------------------------------------------------------------------

    static void tick(ServerPlayer p) {
        if (has(p, IDLE_MENDING)) idle(p);
        if (has(p, OVERHEATS) && inHotCountry(p) && !com.cybersicilian.exile_core.alchemy.ReagentDraughts.cool(p)) CharacterVerbs.sap(p, true);
        if (has(p, PLAY_DEAD) && playingDead(p)) {
            for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(DEAD_WATCH), m -> m.getTarget() == p)) {
                if (!m.getType().is(Tags.EntityTypes.BOSSES)) m.setTarget(null);
            }
        }
    }

    private static void idle(ServerPlayer p) {
        UUID id = p.getUUID();
        Vec3 was = STOOD.put(id, p.position());
        int still = was != null && was.distanceToSqr(p.position()) < 0.01 ? IDLE.merge(id, 1, Integer::sum) : 0;
        if (still == 0) IDLE.put(id, 0);
        if (still >= IDLE_SECONDS && still % 2 == 0 && p.isAlive() && p.getHealth() < p.getMaxHealth()
                && ExileBody.unhurtTicks(p) >= IDLE_SECONDS * 20) ExileBody.knit(p, 1f);
    }

    private static boolean inHotCountry(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        return LocalSky.dayAt(level, at) && level.canSeeSky(at.above()) && level.getBiome(at).value().getBaseTemperature() > HOT;
    }

    private static boolean playingDead(Player p) {
        return CharacterVerbs.still(p) && p.getHealth() <= p.getMaxHealth() / 2;
    }

    /** The foe this player marked, while the mark lasts and it is near; shown through walls to that player alone. */
    static List<LivingEntity> marked(ServerPlayer p) {
        Mark mark = MARKS.get(p.getUUID());
        if (mark == null) return List.of();
        if (p.level().getGameTime() > mark.until) {
            MARKS.remove(p.getUUID());
            return List.of();
        }
        Entity e = p.serverLevel().getEntity(mark.target);
        return e instanceof LivingEntity l && l.isAlive() && l.distanceTo(p) <= MARK_RANGE ? List.of(l) : List.of();
    }

    // ---- a fight -----------------------------------------------------------------------------------------------------

    /** Who struck this blow by hand (not by arrow or spell), or null. */
    private static ServerPlayer handBlow(DamageSource src) {
        return src.getDirectEntity() instanceof ServerPlayer p && src.getEntity() == p ? p : null;
    }

    @SubscribeEvent
    public void onHarm(LivingIncomingDamageEvent e) {
        ServerPlayer p = handBlow(e.getSource());
        LivingEntity struck = e.getEntity();
        if (p == null || p == struck) return;
        if (has(p, TERRIER) && struck.getType().is(VERMIN)) {
            e.setAmount(Math.max(e.getAmount(), struck.getHealth() + struck.getAbsorptionAmount() + 100));
        } else if (has(p, QUICK_DRAW) && e.getSource().is(DamageTypes.PLAYER_ATTACK) && e.getAmount() > 0
                && struck instanceof Mob m && m.getTarget() != p && !m.getType().is(Tags.EntityTypes.BOSSES)
                && StrikeVerbs.ready(p, QUICK_DRAW)) {
            StrikeVerbs.spend(p, QUICK_DRAW, QUICK_EVERY);
            e.setAmount(e.getAmount() * 2);
        }
    }

    @SubscribeEvent
    public void onHit(LivingDamageEvent.Post e) {
        if (e.getNewDamage() <= 0) return;
        DamageSource src = e.getSource();
        LivingEntity struck = e.getEntity();
        ServerPlayer p = handBlow(src);
        if (src.getEntity() instanceof ServerPlayer hunter && struck instanceof Mob && struck.isAlive()
                && !hunter.isAlliedTo(struck) && has(hunter, MARKED)) {
            MARKS.put(hunter.getUUID(), new Mark(struck.getUUID(), hunter.level().getGameTime() + MARK_TICKS));
        }
        if (p != null && src.is(DamageTypes.PLAYER_ATTACK) && struck instanceof Mob foe && foe instanceof Enemy && foe.isAlive()
                && has(p, VERMIN_KIN) && p.isCrouching() && StrikeVerbs.ready(p, VERMIN_KIN)
                && !foe.getType().is(VERMIN) && !foe.getType().is(Tags.EntityTypes.BOSSES) && !foe.isAlliedTo(p)) {
            callVermin(p, foe);
        }
        if (struck instanceof ServerPlayer victim && has(victim, SPORE_PUFF) && src.getDirectEntity() instanceof LivingEntity striker
                && src.getEntity() == striker && striker != victim && striker.distanceTo(victim) <= PUFF_REACH
                && StrikeVerbs.ready(victim, SPORE_PUFF)) {
            StrikeVerbs.spend(victim, SPORE_PUFF, PUFF_EVERY);
            striker.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, PUFF_TICKS, 0), victim);
            striker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, PUFF_TICKS, 1), victim);
            if (striker instanceof Mob m && !m.getType().is(Tags.EntityTypes.BOSSES)) m.setTarget(null);
            Cue.burst(victim.serverLevel(), victim.position().add(0, 1, 0), SoundEvents.PUFFER_FISH_BLOW_OUT, 0.8f, 0.8f,
                    ParticleTypes.SPORE_BLOSSOM_AIR, 30);
        }
    }

    /** Only idle wild kin join a fight. No spawning, stealing another target or ordering a player's pets. */
    private static void callVermin(ServerPlayer p, Mob foe) {
        int called = 0;
        for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(12),
                m -> m.isAlive() && m.getType().is(VERMIN) && m.getTarget() == null && m.distanceToSqr(p) <= 144)) {
            if (m instanceof TamableAnimal pet && pet.isTame() || !m.canAttack(foe) || m.isAlliedTo(foe)
                    || m.getLastHurtByMob() == p || !m.hasLineOfSight(foe)) continue;
            m.setTarget(foe);
            if (m.getTarget() != foe) continue;
            Cue.motes(p.serverLevel(), m.position().add(0, m.getBbHeight(), 0), ParticleTypes.ANGRY_VILLAGER, 2, 0.2);
            if (++called == 3) break;
        }
        if (called > 0) StrikeVerbs.spend(p, VERMIN_KIN, 20 * 15);
    }

    @SubscribeEvent
    public void onTarget(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof Player p)) return;
        LivingEntity hunter = e.getEntity();
        boolean kin = has(p, VERMIN_KIN) && hunter.getType().is(VERMIN) && hunter.getLastHurtByMob() != p;
        boolean dead = has(p, PLAY_DEAD) && playingDead(p) && !hunter.getType().is(Tags.EntityTypes.BOSSES);
        if (kin || dead) e.setCanceled(true);
    }

    // ---- table and bed -----------------------------------------------------------------------------------------------

    /** A full stomach doesn't stop a gourmand: food is eaten as when hungry. */
    @SubscribeEvent
    public void onEat(PlayerInteractEvent.RightClickItem e) {
        Player p = e.getEntity();
        ItemStack held = e.getItemStack();
        if (!has(p, ALWAYS_ROOM) || !held.has(DataComponents.FOOD) || p.canEat(false) || p.isUsingItem()) return;
        p.startUsingItem(e.getHand());
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.CONSUME);
    }

    /** A night slept through (not a bed left early) mends every wound. */
    @SubscribeEvent
    public void onWake(PlayerWakeUpEvent e) {
        if (e.wakeImmediately() || e.updateLevel() || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSleepingLongEnough() || !has(p, HIBERNATE) || !p.isAlive()) return;
        ExileBody.knit(p, p.getMaxHealth());
        Cue.motes(p.serverLevel(), p.position().add(0, 1, 0), ParticleTypes.HEART, 4, 0.3);
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        UUID id = e.getEntity().getUUID();
        STOOD.remove(id);
        IDLE.remove(id);
        MARKS.remove(id);
    }
}
