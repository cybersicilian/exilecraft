package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.AimSpread;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.GlidePerks;
import com.cybersicilian.exile_core.skills.GunneryRest;
import com.cybersicilian.exile_core.skills.StillnessPerks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ArcheryVolleys;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Apply the visible sight to a newly fired round once, retaining the weapon's own trajectory and speed. */
public final class RangedAim {
    /** Archery's Hold Breath: a fully drawn shot (vanilla's critical arrow) flies true. */
    public static final String HOLD_BREATH = "archery.hold_breath";

    public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> HEAVY = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_core", "weapons/heavy_guns"));

    private RangedAim() {}

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, RangedAim::onJoin);
        AimSync.init(modBus);   // the levels the client's crosshair sway reads (#2473)
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || e.getLevel().isClientSide() || !(e.getEntity() instanceof Projectile shot)) return;
        if (!(shot.getOwner() instanceof ServerPlayer p) || !NicheActs.real(p) || !CombatEvents.isWeaponShot(shot)
                || shot.getTags().contains(ArcheryVolleys.VOLLEY_TAG)) return;
        Skill skill = CombatEvents.shotSkill(shot, p);
        if (skill == Skill.ARCHERY && shot instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow
                && arrow.isCritArrow() && ExileSkills.has(p, HOLD_BREATH)) return;
        if (GunneryRest.steadied(p, shot)) return;
        guide(p, shot, skill, false);
    }

    /** NTGL's rounds are plain entities. Call this from its bridge after the gun's own ballistic adjustments. */
    public static void guide(ServerPlayer p, Entity shot, Skill skill, boolean heavyOnMove) {
        if (StillnessPerks.steady(p) || GlidePerks.strafing(p)) return;
        double degrees = heavyOnMove ? AimSpread.ON_THE_MOVE : AimSpread.degrees(ExileXp.of(p).level(skill));
        var offset = AimSpread.sight(degrees, p.level().getGameTime(), p.getId());
        if (offset.equals(AimSpread.Offset.CENTRE)) return;
        shot.setDeltaMovement(aim(shot.getDeltaMovement(), offset, p.getYRot()));
    }

    public static boolean moving(Player p) {
        return !p.isPassenger() && (p.isSprinting() || !p.isShiftKeyDown() && p.getKnownMovement().horizontalDistanceSqr() > .0001);
    }

    static Vec3 aim(Vec3 velocity, AimSpread.Offset offset, float yaw) {
        if (offset.equals(AimSpread.Offset.CENTRE) || velocity.lengthSqr() < 1e-6) return velocity;
        Vec3 forward = velocity.normalize();
        Vec3 right = forward.horizontalDistanceSqr() > 1e-6
                ? forward.cross(new Vec3(0, 1, 0)).normalize()
                : Vec3.directionFromRotation(0, yaw + 90);
        Vec3 up = right.cross(forward).normalize();
        return forward.add(right.scale(offset.right())).add(up.scale(offset.up())).normalize().scale(velocity.length());
    }

    /** {@code v} turned by {@code angle} radians off its own line, for the revolver cylinder burst. */
    public static Vec3 turn(Vec3 v, double angle, RandomSource r) {
        double speed = v.length();
        Vec3 dir = v.scale(1 / speed);
        Vec3 side = Math.abs(dir.y) < 0.99 ? dir.cross(new Vec3(0, 1, 0)).normalize() : dir.cross(new Vec3(1, 0, 0)).normalize();
        Vec3 up = side.cross(dir);
        double around = r.nextDouble() * Math.PI * 2;
        Vec3 off = side.scale(Math.cos(around)).add(up.scale(Math.sin(around)));
        return dir.scale(Math.cos(angle)).add(off.scale(Math.sin(angle))).scale(speed);
    }
}
