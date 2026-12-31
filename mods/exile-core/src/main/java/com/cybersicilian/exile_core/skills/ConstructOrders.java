package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import static com.cybersicilian.exile_core.skills.FightWaveTwoPerks.*;

/** Fold live units into the leader as passengers, keeping inventories, owners and lifetimes intact. */
final class ConstructOrders {
    private static final ResourceLocation FUSION = ResourceLocation.fromNamespaceAndPath("exile_core", "orchestra");
    private static final String MEMBER = "orchestra_member", LEADER = "orchestra_leader", TRICK = "exile_trick";
    private ConstructOrders() {}
    static void init() {
        NeoForge.EVENT_BUS.addListener(ConstructOrders::tick);
        add(ORCHESTRA, "a Cinnabar Block and two or more of your constructs",
                "Fuse nearby units into the chosen leader for 30 seconds.",
                c -> c.h.is(Items.REDSTONE_BLOCK) && free(c.p, c.mob), ConstructOrders::fuse);
        add(CUSTOM_CHASSIS, "spyglass, sword or axe, chest or barrel",
                "Fit a scout, brawler or carrier head to your construct.",
                c -> FieldOrders.mine(c.mob, c.p) && !chassisRoleFor(c.h).isEmpty(), c -> {
                    c.mob.getPersistentData().putString(CHASSIS_KEY, chassisRoleFor(c.h));
                    return true;
                });
        add(FAMILIAR, "name tag or amethyst shard on your construct",
                "Teach one lasting companion to fetch with a tag or scout with a shard.",
                c -> FieldOrders.mine(c.mob, c.p) && (c.h.is(Items.NAME_TAG) || c.h.is(Items.AMETHYST_SHARD)), c -> {
                    if (c.data.hasUUID("familiar") && !c.mob.getUUID().equals(c.data.getUUID("familiar")))
                        return c.say("You already have a familiar");
                    c.data.putUUID("familiar", c.mob.getUUID());
                    var d = c.mob.getPersistentData();
                    d.putUUID(FAMILIAR_KEY, Characters.id(c.p));
                    d.putString(TRICK, c.h.is(Items.NAME_TAG) ? "carrier" : "scout");
                    c.mob.setPersistenceRequired();
                    Servants.extend(c.mob, Servants.FOREVER);
                    c.h.shrink(1);
                    return true;
                });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) -> {
            if (!(e.getEntity() instanceof Mob m) || !m.getPersistentData().hasUUID(FAMILIAR_KEY)
                    || m.getServer() == null)
                return;
            var p = Characters.awake(m.getServer(), m.getPersistentData().getUUID(FAMILIAR_KEY));
            if (p != null && state(p).hasUUID("familiar") && state(p).getUUID("familiar").equals(m.getUUID()))
                state(p).remove("familiar");
        });
    }
    private static boolean free(ServerPlayer p, Mob m) {
        return FieldOrders.mine(m, p) && !m.isPassenger() && !m.isVehicle() && !m.isLeashed() && !m.isNoAi()
                && !m.isInvulnerable() && !m.isInvisible() && !active(m, "loan");
    }
    private static boolean fuse(PerkAction c) {
        var leader = c.mob;
        if (leader.getAttribute(Attributes.SCALE) == null)
            return false;
        int n = 0;
        for (var m : near(leader, Mob.class, 8)) {
            if (!free(c.p, m) || !m.hasLineOfSight(leader) || !m.startRiding(leader, true))
                continue;
            m.getPersistentData().putBoolean(MEMBER, true);
            m.setNoAi(true);
            m.setInvisible(true);
            m.setInvulnerable(true);
            if (++n == 3)
                break;
        }
        if (n == 0)
            return false;
        start(leader, LEADER, 600);
        leader.getPersistentData().putBoolean(LEADER, true);
        scale(leader, n);
        c.h.shrink(1);
        return true;
    }
    private static void scale(Mob m, int n) {
        modify(m.getAttribute(Attributes.SCALE), n * .25);
        modify(m.getAttribute(Attributes.ATTACK_DAMAGE), n * .6);
        modify(m.getAttribute(Attributes.KNOCKBACK_RESISTANCE), n * .25);
    }
    private static void modify(AttributeInstance attr, double amount) {
        if (attr == null)
            return;
        attr.removeModifier(FUSION);
        if (amount > 0)
            attr.addTransientModifier(
                    new AttributeModifier(FUSION, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }
    private static void tick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof Mob m) || m.level().isClientSide() || m.tickCount % 10 != 0)
            return;
        var d = m.getPersistentData();
        if (active(m,"salvage") && m.getTarget() == null && m.level() instanceof net.minecraft.server.level.ServerLevel level) {
            var owner = Servants.ownerOf(m);
            if (owner == null && m instanceof OwnableEntity o) owner = o.getOwnerUUID();
            if (owner != null && level.getPlayerByUUID(owner) instanceof ServerPlayer p
                    && FieldOrders.mine(m,p) && has(p,ArmsPerks.SALVAGE)) perform(p,m,"salvage");
        }
        if (d.contains(MEMBER)) {
            if (m.getVehicle() instanceof Mob host && host.isAlive() && active(host, LEADER)) {
                m.setInvisible(true);
                return;
            }
            m.stopRiding();
            m.setNoAi(false);
            m.setInvisible(false);
            m.setInvulnerable(false);
            d.remove(MEMBER);
        }
        if (d.contains(LEADER)) {
            int n = active(m, LEADER)
                    ? (int) m.getPassengers().stream().filter(a -> a.getPersistentData().contains(MEMBER)).count()
                    : 0;
            if (n == 0 || m.getAttribute(Attributes.SCALE).getModifier(FUSION) == null)
                scale(m, n);
            if (n == 0)
                d.remove(LEADER);
        }
    }
    static void command(ServerPlayer p, Mob unit) {
        var d = unit.getPersistentData();
        if (d.contains(MEMBER))
            return;
        if (d.contains(CHASSIS_KEY) && has(p, CUSTOM_CHASSIS))
            perform(p, unit, d.getString(CHASSIS_KEY));
        if (d.hasUUID(FAMILIAR_KEY) && Characters.is(p, d.getUUID(FAMILIAR_KEY)) && has(p, FAMILIAR))
            perform(p, unit, d.getString(TRICK));
    }
    private static void perform(ServerPlayer p, Mob unit, String role) {
        switch (role) {
            case "scout", "brawler" -> {
                if (p.tickCount % 20 != 0)
                    return;
                for (var m : near(unit, Mob.class, 12)) {
                    if (!(m instanceof Enemy) || FieldOrders.mine(m, p) || !unit.hasLineOfSight(m))
                        continue;
                    if (role.equals("scout"))
                        m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false));
                    else if (unit.canAttack(m)) {
                        unit.setTarget(m);
                        break;
                    }
                }
            }
            case "carrier", "salvage" -> {
                if (unit.getTarget() != null)
                    return;
                for (var i : near(unit, ItemEntity.class, role.equals("salvage") ? 32 : 8)) {
                    if (role.equals("salvage") && (!i.getPersistentData().hasUUID("exile_salvage")
                            || !i.getPersistentData().getUUID("exile_salvage").equals(unit.getUUID()))) continue;
                    if (i.hasPickUpDelay() || i.getOwner() != null && i.getOwner() != p || !unit.hasLineOfSight(i)
                            || !allowed(p, i.blockPosition()))
                        continue;
                    if (unit.distanceToSqr(i) > 4)
                        unit.getNavigation().moveTo(i, 1.2);
                    else {
                        i.getPersistentData().remove("exile_salvage");
                        i.teleportTo(p.getX(), p.getY(), p.getZ());
                        i.playerTouch(p);
                    }
                    break;
                }
            }
        }
    }
}
