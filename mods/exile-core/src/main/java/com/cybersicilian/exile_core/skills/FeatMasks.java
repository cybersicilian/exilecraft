package com.cybersicilian.exile_core.skills;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import com.cybersicilian.exile_core.lockpick.Locks;
import static com.cybersicilian.exile_core.skills.FeatKit.*;
import net.minecraft.world.entity.raid.Raider;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

final class FeatMasks {
    static final Map<Player, Boolean> small = Collections.synchronizedMap(new WeakHashMap<>());
    static void init() {
        NeoForge.EVENT_BUS.addListener((EntityEvent.Size e) -> {
            if (e.getEntity() instanceof Player p && ContainerHide.seated(p))
                e.setNewSize(e.getNewSize().scale(.8f, .35f));
            else if (e.getEntity() instanceof Player p && Boolean.TRUE.equals(small.get(p)) && e.getNewSize().height() > 1)
                e.setNewSize(e.getNewSize().scale(1, .50f));
        });
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            Player p = e.getEntity();
            if (p.tickCount % 5 == 0) {
                boolean lower = feat(p, "small_frame") && p.isShiftKeyDown();
                if (lower != Boolean.TRUE.equals(small.get(p))
                        && (lower || p.level().noCollision(p, p.getBoundingBox().expandTowards(0, .9, 0)))) {
                    small.put(p, lower);
                    p.refreshDimensions();
                }
            }
            if (p instanceof ServerPlayer s)
                tick(s);
        });
        NeoForge.EVENT_BUS.addListener((LivingChangeTargetEvent e) -> {
            if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || !(e.getEntity() instanceof Mob m))
                return;
            if (active(p, "folded")
                    || active(p, "limping") && (m instanceof Raider || FieldSociety.guard(m))
                            && m.getLastHurtByMob() != p
                    || feat(p, "scent_of_home") && owns(m, p)
                    || feat(p, "no_shadow") && m instanceof net.minecraft.world.entity.monster.Phantom)
                e.setNewAboutToBeSetTarget(null);
        });
        act("scent_of_home", "Call your animals back with an empty hand.", c -> c.h.isEmpty(), c -> {
            boolean called = false;
            for (Mob m : near(c.p, Mob.class, 32)) {
                if (!owns(m, c.p) || m.isLeashed() || m.isVehicle() || m.isPassenger()) continue;
                if (m instanceof TamableAnimal pet && pet.isOrderedToSit()) continue;
                glance(c.p, m);
                m.getNavigation().moveTo(c.p, 1.2);
                called = true;
            }
            return called;
        });
        act("key_bender", "Bend a spare key for one town lock.",
                c
                -> c.block && c.hand(".*key|lockpick") && allowed(c.p, c.b) && Locks.keepsOut(c.l, c.b, c.p)
                        && Locks.at(c.l, c.b).filter(k -> !k.player()).isPresent(),
                c -> {
                    c.h.shrink(1);
                    Locks.grantPass(c.l, c.p, c.b, c.now + 60);
                    return true;
                });
        act("skeleton_hand", "Reach through bars to take a loose item.",
                c -> c.block && c.at("iron_bars|.*grat(e|ing).*") && c.h.isEmpty(), c -> {
                    BlockPos b = c.b.relative(c.face.getOpposite());
                    if (!allowed(c.p, b) || Locks.keepsOut(c.l, b, c.p))
                        return false;
                    for (var drop : c.l.getEntitiesOfClass(ItemEntity.class, new AABB(b)))
                        if (c.p.distanceTo(drop) <= 5 && !drop.hasPickUpDelay()) {
                            drop.playerTouch(c.p);
                            return true;
                        }
                    return false;
                });
        act("double_jointed", "Slip restraints or dismount.",
                c
                -> c.p.isPassenger() || c.p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) || c.p.isInPowderSnow
                        || c.at(".*(rope|stocks|cuff|web).*"),
                c -> {
                    c.p.stopRiding();
                    c.p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    if (c.at(".*(rope|stocks|cuff|web).*") && c.edit())
                        return step(c.p, c.b.relative(c.face).getBottomCenter());
                    return true;
                });
        act("contortionist", "Fold into a chest or barrel. Move to emerge.",
                c -> c.edit() && !c.p.isPassenger() && ContainerHide.closed(c.p,c.b), ContainerHide::enter);
        ContainerHide.init();
        act("limp", "Feign a limp until you run.", c -> !c.p.isSprinting(), c -> {
            start(c.p, "limping", 600);
            for (Mob watcher : near(c.p, Mob.class, 32)) {
                if (watcher.getTarget() == c.p && watcher.getLastHurtByMob() != c.p
                        && (watcher instanceof Raider || FieldSociety.guard(watcher))) {
                    watcher.setTarget(null);
                    watcher.getNavigation().stop();
                }
            }
            return true;
        });
        act("soot_face", "Blacken your face with charcoal.", c -> c.h.is(Items.CHARCOAL), c -> {
            c.h.shrink(1);
            start(c.p, "soot", 12000);
            return true;
        });
    }
    static void tick(ServerPlayer p) {
        if (active(p, "limping")) {
            if (p.isSprinting() || p.swinging)
                start(p, "limping", 0);
            else if (p.tickCount % 10 == 0)
                fx(p, MobEffects.MOVEMENT_SLOWDOWN, 15);
        }
        ContainerHide.tick(p);
    }
}
