package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Perks for the people beside you (#2421):
 * <ul>
 *   <li><b>Social's Watch Your Back</b>: a foe that hits a party member within 16 blocks of you glows for five
 *       seconds.</li>
 *   <li><b>Gunsmithing's Safety Catch</b>: a gun you craft is stamped with a safety catch, and its shots never hurt the
 *       shooter's party or pets.</li>
 *   <li><b>Hitchhiking's Nap in Transit</b>: a minute riding as a passenger (not steering) counts as a night's rest.</li>
 *   <li><b>Gliding's Flying V</b>: party members gliding within 8 blocks behind you keep up with your speed.</li>
 *   <li><b>Social's Pass It Over</b>: an item you drop while looking at a party member within 16 blocks goes straight
 *       into their pack (or lands at their feet when it's full).</li>
 * </ul>
 */
public final class AlongsidePerks {
    public static final String WATCH_YOUR_BACK = "social.watch_your_back", SAFETY_CATCH = "gunsmithing.safety_catch",
            NAP_IN_TRANSIT = "hitchhiking.nap_in_transit", FLYING_V = "gliding.flying_v", PASS_IT_OVER = "social.pass_it_over";
    static final double WATCH_REACH = 16, V_REACH = 8, PASS_REACH = 16;
    static final int GLOW = 100, NAP = 1200;
    private static final String SAFETY = "exile_safety_catch";

    /** Nap in Transit: since when each player has ridden as a passenger. */
    private static final Map<UUID, Long> RIDING = new ConcurrentHashMap<>();

    private AlongsidePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, AlongsidePerks::onHarm);
        NeoForge.EVENT_BUS.addListener(AlongsidePerks::onCraft);
        NeoForge.EVENT_BUS.addListener(AlongsidePerks::onTick);
        NeoForge.EVENT_BUS.addListener(AlongsidePerks::onToss);
    }

    private static void onCraft(PlayerEvent.ItemCraftedEvent e) {
        ItemStack made = e.getCrafting();
        if (e.getEntity() instanceof ServerPlayer p && made.is(CombatEvents.GUNS) && ExileSkills.has(p, SAFETY_CATCH) && NicheActs.real(p)) {
            CustomData.update(DataComponents.CUSTOM_DATA, made, t -> t.putBoolean(SAFETY, true));
        }
    }

    private static void onHarm(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0) return;
        LivingEntity hurt = e.getEntity();
        Entity by = e.getSource().getEntity();
        if (e.getSource().getDirectEntity() instanceof Projectile shot && by instanceof ServerPlayer shooter && hurt != shooter
                && SentinelPerks.ally(shooter, hurt) && CombatEvents.shotSkill(shot, shooter) == com.cybersicilian.exile.rules.Skill.GUNNERY
                && shooter.getMainHandItem().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(SAFETY)) {
            e.setCanceled(true);
            return;
        }
        if (!(hurt instanceof ServerPlayer mate) || !(by instanceof LivingEntity foe) || foe instanceof ServerPlayer) return;
        for (ServerPlayer w : mate.serverLevel().getEntitiesOfClass(ServerPlayer.class, mate.getBoundingBox().inflate(WATCH_REACH),
                w -> w != mate && Fellows.sameParty(w, mate) && ExileSkills.has(w, WATCH_YOUR_BACK) && NicheActs.real(w))) {
            foe.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW, 0, false, false), w);
            return;
        }
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
        if (p.tickCount % 20 == 0) nap(p);
        if (p.isFallFlying() && p.tickCount % 5 == 0 && ExileSkills.has(p, FLYING_V) && NicheActs.real(p)) flyingV(p);
    }

    private static void nap(ServerPlayer p) {
        Entity ride = p.getVehicle();
        boolean passenger = ride != null && ride.getControllingPassenger() != p && ExileSkills.has(p, NAP_IN_TRANSIT) && NicheActs.real(p);
        if (!passenger) {
            RIDING.remove(p.getUUID());
            return;
        }
        long now = p.level().getGameTime();
        long since = RIDING.computeIfAbsent(p.getUUID(), k -> now);
        if (now - since >= NAP) {
            p.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
            RIDING.put(p.getUUID(), now);
        }
    }

    /** Flying V: a gliding party member behind the leader is drawn up to the leader's speed. */
    private static void flyingV(ServerPlayer lead) {
        Vec3 pace = lead.getDeltaMovement();
        double speed = pace.length();
        if (speed < 0.1) return;
        Vec3 ahead = pace.normalize();
        for (ServerPlayer w : lead.serverLevel().getEntitiesOfClass(ServerPlayer.class, lead.getBoundingBox().inflate(V_REACH),
                w -> w != lead && w.isFallFlying() && Fellows.sameParty(lead, w))) {
            if (lead.position().subtract(w.position()).dot(ahead) <= 0) continue;   // not behind
            Vec3 v = w.getDeltaMovement();
            if (v.length() >= speed || v.lengthSqr() == 0) continue;
            w.setDeltaMovement(v.normalize().scale(speed));
            w.hurtMarked = true;
        }
    }

    /** Pass It Over: a drop aimed at a party member is handed to them. */
    private static void onToss(ItemTossEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !ExileSkills.has(p, PASS_IT_OVER) || !NicheActs.real(p)) return;
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        ServerPlayer to = null;
        double best = 0.97;
        for (ServerPlayer w : p.serverLevel().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(PASS_REACH),
                w -> w != p && w.isAlive() && Fellows.sameParty(p, w) && p.hasLineOfSight(w))) {
            double aim = look.dot(w.getBoundingBox().getCenter().subtract(eye).normalize());
            if (aim > best) {
                best = aim;
                to = w;
            }
        }
        if (to == null) return;
        ItemEntity item = e.getEntity();
        ItemStack gift = item.getItem().copy();
        if (to.getInventory().add(gift)) {
            e.setCanceled(true);
            to.level().playSound(null, to.blockPosition(), net.minecraft.sounds.SoundEvents.ITEM_PICKUP, net.minecraft.sounds.SoundSource.PLAYERS, 0.4F, 1.4F);
        } else {
            item.setItem(gift);
            item.setPos(to.getX(), to.getY() + 0.25, to.getZ());
            item.setDeltaMovement(Vec3.ZERO);
        }
    }
}
