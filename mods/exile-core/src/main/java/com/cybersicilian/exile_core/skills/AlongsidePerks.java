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
    static final String SAFETY = "exile_safety_catch";

    /** Nap in Transit: since when each player has ridden as a passenger. */
    private static final Map<UUID, Long> RIDING = new ConcurrentHashMap<>();

    private AlongsidePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, AlongsidePerks::onHarm);
        NeoForge.EVENT_BUS.addListener(AlongsidePerks::onCraft);
        NeoForge.EVENT_BUS.addListener(AlongsidePerks::watch);
        NeoForge.EVENT_BUS.addListener(AlongsidePerks::onTick);
        NeoForge.EVENT_BUS.addListener(AlongsidePerks::onToss);
    }

    private static void onCraft(PlayerEvent.ItemCraftedEvent e) {
        ItemStack made = e.getCrafting();
        if (e.getEntity() instanceof ServerPlayer p) safetyCatch(p, made);
    }

    /** Shared by vanilla crafting and the actual gun assembly bench. The protection belongs to the build. */
    public static void safetyCatch(ServerPlayer p, ItemStack made) {
        if (made.is(CombatEvents.GUNS) && ExileSkills.has(p, SAFETY_CATCH) && NicheActs.real(p))
            CustomData.update(DataComponents.CUSTOM_DATA, made, t -> t.putBoolean(SAFETY, true));
    }

    private static void onHarm(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0) return;
        LivingEntity hurt = e.getEntity();
        Entity by = e.getSource().getEntity();
        if (by instanceof ServerPlayer shooter && GunsmithShots.protectedAlly(shooter, hurt, e.getSource().getDirectEntity())) {
            e.setCanceled(true);
            return;
        }
    }

    private static void watch(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) {
        if (e.getNewDamage()<=0 || !(e.getEntity() instanceof ServerPlayer mate)
                || !(e.getSource().getEntity() instanceof LivingEntity foe) || foe==mate || foe.isAlliedTo(mate)
                || foe instanceof ServerPlayer other && Fellows.sameParty(mate,other)) return;
        for (var w:Fellows.partyNear(mate,mate.position(),WATCH_REACH))
            if (w!=mate && w!=foe && ExileSkills.has(w,WATCH_YOUR_BACK) && NicheActs.real(w))
                com.cybersicilian.exile_core.net.PrivateGlow.flash(w,foe,GLOW);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
        com.cybersicilian.exile_core.net.PrivateGlow.tick(p);
        if (p.tickCount % 20 == 0) nap(p);
        if (ExileSkills.has(p, FLYING_V) && GlidePerks.gliding(p) && NicheActs.real(p)) flyingV(p);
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
        Vec3 pace = lead.getKnownMovement();
        double speed = pace.length();
        if (!Double.isFinite(speed)) return;
        Vec3 ahead = speed<.001 ? lead.getLookAngle() : pace.normalize();
        for (ServerPlayer w : lead.serverLevel().getEntitiesOfClass(ServerPlayer.class, lead.getBoundingBox().inflate(V_REACH),
                w -> w != lead && GlidePerks.gliding(w) && Fellows.sameParty(lead, w) && lead.distanceToSqr(w)<=V_REACH*V_REACH)) {
            if (lead.position().subtract(w.position()).dot(ahead) <= 0) continue;   // not behind
            Vec3 v = w.getKnownMovement();
            if (Math.abs(v.length()-speed)<.001) continue;
            w.setDeltaMovement(v.lengthSqr()<1.e-6 ? pace : v.normalize().scale(speed));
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
