package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.stamina.Stamina;
import com.cybersicilian.exile_core.character.CharacterVerbs;
import com.cybersicilian.exile_core.company.Fellows;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.InstrumentItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Each call has one initial effect. Sustained voices refresh without replaying consumable benefits. */
public final class HornPerks {
    public static final String WARNING = "performance.warning_note", CHARGE = "performance.charge_call", STAND_FAST = "performance.stand_fast",
            DIRGE = "performance.dirge", DAWN = "performance.dawn_horn", LULLABY = "performance.lullaby", WORK = "performance.work_song",
            ANTHEM = "performance.anthem";
    static final double EARSHOT = 16, WARN_REACH = 32, BOSS_NEAR = 64;
    static final int SHORT = 100, SONG = 120, SLEEP = 200, WORK_TICKS = 600;
    /** Charge Call and Stand Fast: game time each lasts until, on the ally. */
    public static final String FREE_SPRINT = "exile_free_sprint_until", STEADY = "exile_stand_fast_until";

    private static final Map<Mob,Long> dozing = new WeakHashMap<>();

    private static void wake(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) {
        if (e.getNewDamage() > 0 && e.getEntity() instanceof Mob mob && dozing.remove(mob) != null)
            mob.getNavigation().stop();
    }

    private static void sleep(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e) {
        if (e.getNewAboutToBeSetTarget() == null || !(e.getEntity() instanceof Mob mob)) return;
        Long until = dozing.get(mob);
        if (until == null) return;
        if (mob.level().getGameTime() >= until) dozing.remove(mob);
        else e.setCanceled(true);
    }

    private HornPerks() {}

    private record Anthem(UUID boss, String song) {}
    private record Warning(long until, List<UUID> targets) {}
    private static final Map<ServerPlayer, Anthem> songs = new WeakHashMap<>();
    private static final Map<ServerPlayer, Warning> warnings = new WeakHashMap<>();
    private static final Map<ServerPlayer, Long> dawn = new WeakHashMap<>();

    public static void init() {
        CharacterVerbs.sight(HornPerks::warningsFor);
        ServerPerkTicks.add(e -> {
            if (e.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0
                    && !(warnings.isEmpty() && songs.isEmpty() && dawn.isEmpty() && ThrowPerks.stormReady(player))) maintain(player);
        });
        NeoForge.EVENT_BUS.addListener(HornPerks::onHorn);
        NeoForge.EVENT_BUS.addListener(HornPerks::wake);
        NeoForge.EVENT_BUS.addListener(HornPerks::sleep);
        NeoForge.EVENT_BUS.addListener(HornPerks::onKnockback);
    }

    /** Whether Charge Call lets this player sprint for free right now (Stamina asks). */
    public static boolean freeSprint(ServerPlayer p) {
        var d = p.getPersistentData();
        return d.contains(FREE_SPRINT) && p.level().getGameTime() < d.getLong(FREE_SPRINT);
    }

    /** Which call a horn plays: its instrument's id path ("seek_goat_horn"), or "". */
    private static String call(ItemStack horn) {
        var instrument = horn.get(DataComponents.INSTRUMENT);
        return instrument == null ? "" : instrument.unwrapKey().map(k -> k.location().getPath()).orElse("");
    }

    private static List<ServerPlayer> allies(ServerPlayer p) {
        List<ServerPlayer> out = new ArrayList<>();
        out.add(p);
        for (var ally : PerkAction.near(p, ServerPlayer.class, EARSHOT))
            if (SentinelPerks.ally(p, ally)) out.add(ally);
        return out;
    }

    static List<Mob> foes(ServerPlayer p, double reach) {
        return p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(reach),
                m -> m instanceof Enemy && m.isAlive() && m.distanceToSqr(p) <= reach*reach && !m.getType().is(Tags.EntityTypes.BOSSES));
    }

    private static void onHorn(PlayerInteractEvent.RightClickItem e) {
        ItemStack held = e.getItemStack();
        if (!(e.getEntity() instanceof ServerPlayer p) || !(held.getItem() instanceof InstrumentItem)
                || p.getCooldowns().isOnCooldown(held.getItem()) || !NicheActs.real(p)) return;
        String call = call(held);
        long now = p.level().getGameTime();
        int song = SONG;
        if (ExileSkills.has(p, ANTHEM) && !songs.containsKey(p) && continuous(p, call)) {
            var boss = p.level().getNearestEntity(p.level().getEntitiesOfClass(LivingEntity.class,
                    p.getBoundingBox().inflate(BOSS_NEAR), b -> b.isAlive() && b.getType().is(Tags.EntityTypes.BOSSES)),
                    net.minecraft.world.entity.ai.targeting.TargetingConditions.forNonCombat().ignoreLineOfSight(),
                    p, p.getX(), p.getY(), p.getZ());
            if (boss != null) songs.put(p, new Anthem(boss.getUUID(), call));
        }
        if (call.startsWith("seek") && ExileSkills.has(p, WARNING)) {
            warnings.put(p, new Warning(now + SHORT, PerkAction.near(p, Mob.class, WARN_REACH).stream()
                    .filter(m -> m instanceof Enemy).map(Mob::getUUID).toList()));
        } else if (call.startsWith("call") && ExileSkills.has(p, CHARGE)) {
            for (ServerPlayer a : allies(p)) a.getPersistentData().putLong(FREE_SPRINT, now + song);
        } else if (call.startsWith("ponder") && ExileSkills.has(p, STAND_FAST)) {
            for (ServerPlayer a : allies(p)) a.getPersistentData().putLong(STEADY, now + song);
        } else if (call.startsWith("yearn") && ExileSkills.has(p, DIRGE)) {
            for (Mob m : foes(p, EARSHOT)) m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, song, 1), p);
        } else if (call.startsWith("sing") && ExileSkills.has(p, DAWN) && beginDawn(p, now)) {
            for (ServerPlayer a : allies(p)) Stamina.refill(a);
        } else if (call.startsWith("dream") && ExileSkills.has(p, LULLABY)) {
            for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(EARSHOT),
                    m -> m.isAlive() && !m.getType().is(Tags.EntityTypes.BOSSES) && m.getTarget() == null && (m instanceof Animal || m instanceof Enemy)
                            && m.distanceToSqr(p) <= EARSHOT*EARSHOT && !m.isVehicle())) {
                m.getNavigation().stop();
                dozing.put(m, now + SLEEP);
                p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.NOTE,
                        m.getX(),m.getEyeY()+.3,m.getZ(),1,0,0,0,0);
            }
        } else if ((call.startsWith("admire") || call.startsWith("feel")) && ExileSkills.has(p, WORK)) {
            for (ServerPlayer a : allies(p)) a.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, WORK_TICKS, 0), p);
        }
    }

    private static boolean continuous(ServerPlayer p, String call) {
        return call.startsWith("yearn") && ExileSkills.has(p, DIRGE)
                || call.startsWith("call") && ExileSkills.has(p, CHARGE)
                || call.startsWith("ponder") && ExileSkills.has(p, STAND_FAST)
                || (call.startsWith("admire") || call.startsWith("feel")) && ExileSkills.has(p, WORK);
    }

    private static List<Mob> warningsFor(ServerPlayer viewer) {
        if (warnings.isEmpty()) return List.of();
        var seen = new ArrayList<Mob>();
        warnings.forEach((caller, warning) -> {
            if (caller.level() != viewer.level() || !caller.isAlive() || viewer.level().getGameTime() >= warning.until()
                    || caller != viewer && !Fellows.sameParty(caller, viewer)) return;
            for (var id : warning.targets())
                if (viewer.serverLevel().getEntity(id) instanceof Mob m && m.isAlive()) seen.add(m);
        });
        return seen;
    }

    static boolean fighting(ServerPlayer p) {
        if (p.getLastHurtByMob() != null && p.getLastHurtByMob().isAlive()
                && p.tickCount - p.getLastHurtByMobTimestamp() < 100) return true;
        if (p.getLastHurtMob() != null && p.getLastHurtMob().isAlive()
                && p.tickCount - p.getLastHurtMobTimestamp() < 100) return true;
        return !p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32),
                m -> m.isAlive() && m.getTarget() != null && (m.getTarget() == p || SentinelPerks.ally(p, m.getTarget()))).isEmpty();
    }

    private static boolean beginDawn(ServerPlayer p, long now) {
        if (dawn.containsKey(p) || !fighting(p)) return false;
        dawn.put(p, now);
        return true;
    }

    private static void maintain(ServerPlayer p) {
        long now = p.level().getGameTime();
        var warning = warnings.get(p);
        if (warning != null && now >= warning.until()) warnings.remove(p);
        ThrowPerks.maintainStorm(p,now);
        Long last = dawn.get(p);
        if (last != null) {
            if (fighting(p)) dawn.put(p, now);
            else if (now - last >= 100) dawn.remove(p);
        }
        var anthem = songs.get(p);
        if (anthem == null) return;
        var boss = p.serverLevel().getEntity(anthem.boss());
        if (boss == null || !boss.isAlive() || !p.isAlive() || p.distanceTo(boss) > BOSS_NEAR
                || !ExileSkills.has(p, ANTHEM)) songs.remove(p);
        else sustain(p, anthem.song(), null);
    }

    /** Refresh ongoing song effects without replaying one-shot calls, XP or the instrument. */
    static void sustain(ServerPlayer p,String voice,List<ServerPlayer> choir) {
        String call=voice.replace(' ','_');
        long end=p.level().getGameTime()+30;
        if(call.startsWith("yearn") && ExileSkills.has(p,DIRGE)) {
            for(var m:foes(p,EARSHOT))m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,30,1),p);
            return;
        }
        boolean charge=call.startsWith("call") && ExileSkills.has(p,CHARGE);
        boolean guard=call.startsWith("ponder") && ExileSkills.has(p,STAND_FAST);
        boolean work=(call.startsWith("admire") || call.startsWith("feel")) && ExileSkills.has(p,WORK);
        if(!charge && !guard && !work)return;
        for(var a:choir==null?allies(p):choir){
            if(work)a.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED,30,0),p);
            else {
                String key=charge?FREE_SPRINT:STEADY;
                var d=a.getPersistentData();
                d.putLong(key,Math.max(d.getLong(key),end));
            }
        }
    }

    public static boolean steady(LivingEntity hit) {
        return hit instanceof ServerPlayer p && p.level().getGameTime() < p.getPersistentData().getLong(STEADY);
    }

    private static void onKnockback(LivingKnockBackEvent e) {
        if (steady(e.getEntity())) {
            e.setCanceled(true);
        }
    }
}
