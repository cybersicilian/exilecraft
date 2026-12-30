package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.BodyPenalties.Relief;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;

/**
 * Perks of grit and bad hours (#2421), each on one event:
 * <ul>
 *   <li><b>Improvised Weapons' Haymaker</b>: a fully charged swing with a tool knocks the struck creature's held item
 *       out of its hand (never a boss).</li>
 *   <li><b>Insomnia's Witching Hour</b>: from three in the morning, for a minute, each hit is a critical.</li>
 *   <li><b>Last Legs' Bite the Bullet</b>: under a quarter health, new slowness and mining fatigue don't take.</li>
 *   <li><b>Last Legs' Death Grip</b>: under half health nothing knocks you off a mount; you still get off by crouching.</li>
 * </ul>
 */
public final class GritPerks {
    public static final String HAYMAKER = "improvised_weapons.haymaker", WITCHING_HOUR = "insomnia.witching_hour",
            BITE_THE_BULLET = "last_legs.bite_the_bullet", DEATH_GRIP = "last_legs.death_grip",
            GRIT_TEETH = "last_legs.grit_teeth";
    /** Haymaker: the swing's charge it takes. */
    static final float CHARGED = 0.9F;
    /** Witching Hour: three in the morning in day ticks (0 is six o'clock), and how long it lasts. */
    static final long WITCHING = 21000, WITCHING_TICKS = 1200;
    /** Bite the Bullet and Death Grip: the health shares under which they hold. */
    static final float QUARTER = 0.25F, HALF = 0.5F;

    private GritPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(GritPerks::onAttack);
        NeoForge.EVENT_BUS.addListener(GritPerks::onCrit);
        NeoForge.EVENT_BUS.addListener(GritPerks::impact);
        NeoForge.EVENT_BUS.addListener(GritPerks::ranged);
        NeoForge.EVENT_BUS.addListener(GritPerks::onMount);
        NeoForge.EVENT_BUS.addListener(GritPerks::onUseTick);
    }

    static final String LEAN = "last_legs.lean_on";

    static boolean supported(ServerPlayer p, BodyHealth body) {
        if (body == null || body.injury(BodyPart.LEFT_LEG)<=0 && body.injury(BodyPart.RIGHT_LEG)<=0
                || !ExileSkills.has(p,LEAN)) return false;
        return Naps.wall(p) || Fellows.partyNear(p,p.position(),1.5).stream()
                .anyMatch(a -> a!=p && a.isAlive() && !a.isSleeping() && !a.isSpectator() && p.hasLineOfSight(a));
    }

    public static Relief relief(ServerPlayer p, BodyHealth body) {
        boolean bite = under(p,QUARTER) && ExileSkills.has(p,BITE_THE_BULLET);
        boolean grip = under(p,HALF) && ExileSkills.has(p,DEATH_GRIP);
        return new Relief(bite || supported(p,body),bite,grip);
    }

    static boolean fullStride(ServerPlayer p) {
        if (!p.isUsingItem() || !under(p,HALF) || !ExileSkills.has(p,GRIT_TEETH)) return false;
        var anim = p.getUseItem().getUseAnimation();
        return (anim == net.minecraft.world.item.UseAnim.EAT || anim == net.minecraft.world.item.UseAnim.DRINK)
                && HornPerks.fighting(p);
    }

    private static void onUseTick(net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Tick e) {
        if (e.getEntity() instanceof ServerPlayer p && NicheActs.real(p) && ExileSkills.has(p,GRIT_TEETH)
                && (p.getTicksUsingItem()<=0 || p.tickCount%5==0)) FightSync.send(p,false);
    }

    private static boolean under(ServerPlayer p, float share) {
        return p.getHealth() < p.getMaxHealth() * share;
    }

    /** Haymaker: read before the blow lands, while the swing's charge still stands. */
    private static void onAttack(AttackEntityEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getTarget() instanceof Mob m) || !NicheActs.real(p)) return;
        if (!p.getMainHandItem().is(Tags.Items.TOOLS) || p.getAttackStrengthScale(0.5F) < CHARGED) return;
        ItemStack held = m.getMainHandItem();
        if (held.isEmpty() || m.getType().is(Tags.EntityTypes.BOSSES) || !ExileSkills.has(p, HAYMAKER)) return;
        m.spawnAtLocation(held.copy());
        m.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        p.level().playSound(null, m.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 0.7F, 1.4F);
    }

    static boolean witching(long tick) {
        return tick >= WITCHING && tick < WITCHING + WITCHING_TICKS;
    }

    private static boolean witching(ServerPlayer p) {
        return witching(LocalSky.tickOfDayAt(p.level(),p.blockPosition())) && ExileSkills.has(p,WITCHING_HOUR);
    }

    private static void impact(net.neoforged.neoforge.event.entity.ProjectileImpactEvent e) {
        if (e.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult
                && e.getProjectile() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow
                && !(arrow instanceof net.minecraft.world.entity.projectile.ThrownTrident)
                && arrow.getOwner() instanceof ServerPlayer p && witching(p)) arrow.setCritArrow(true);
    }

    // Non-arrow projectiles have no vanilla critical flag. Use the same multiplier and critical burst as a melee hit.
    private static void ranged(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) {
        if (!(e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile shot)
                || shot instanceof net.minecraft.world.entity.projectile.AbstractArrow
                && !(shot instanceof net.minecraft.world.entity.projectile.ThrownTrident)
                || !(e.getSource().getEntity() instanceof ServerPlayer p) || !witching(p)) return;
        e.setAmount(e.getAmount()*1.5f);
        p.crit(e.getEntity());
    }

    /** Witching Hour: a critical every blow in the minute after three. */
    private static void onCrit(CriticalHitEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.isCriticalHit()) return;
        if (!witching(p)) return;
        e.setCriticalHit(true);
        e.setDamageMultiplier(Math.max(e.getDamageMultiplier(), 1.5F));
    }

    /** Death Grip: below half health a dismount you didn't ask for (not crouching) is refused while the mount lives. */
    private static void onMount(EntityMountEvent e) {
        if (!e.isDismounting() || !(e.getEntityMounting() instanceof ServerPlayer p) || p.isShiftKeyDown()) return;
        if (e.getEntityBeingMounted() == null || !e.getEntityBeingMounted().isAlive() || !under(p, HALF)) return;
        if (ExileSkills.has(p, DEATH_GRIP)) e.setCanceled(true);
    }
}
