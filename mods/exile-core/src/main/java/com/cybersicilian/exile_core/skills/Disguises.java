package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import java.util.Comparator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;

import static com.cybersicilian.exile_core.skills.PerkAction.*;

public final class Disguises {
    private static final Map<ServerPlayer, Boolean> spent = new WeakHashMap<>();
    private record Discovery(java.util.UUID player, String head, long until) {}
    private static final Map<Mob, Discovery> seen = new WeakHashMap<>();

    private Disguises() {}

    static boolean head(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String path = name(stack);
        return stack.is(ItemTags.SKULLS) || path.endsWith("_head") || path.endsWith("_skull")
                || path.endsWith("_mask") || path.startsWith("mask_");
    }

    static boolean matches(ItemStack head, Mob m) {
        if (!head(head)) return false;
        String path = name(head);
        var type = BuiltInRegistries.ENTITY_TYPE.getKey(m.getType());
        var item = BuiltInRegistries.ITEM.getKey(head.getItem());
        if (path.equals("dragon_head")) return m.getType() == net.minecraft.world.entity.EntityType.ENDER_DRAGON;
        String species = path.startsWith("mask_") ? path.substring(5)
                : path.substring(0, Math.max(0, path.lastIndexOf('_')));
        return species.equals(type.getPath()) && (item.getNamespace().equals(type.getNamespace())
                || type.getNamespace().equals("minecraft"));
    }

    public static boolean recognizes(Entity pet, Player player) {
        return pet instanceof OwnableEntity own && player.getUUID().equals(own.getOwnerUUID())
                && Characters.has(player, "scent_of_home");
    }

    public static boolean discreet(Entity pet) {
        if (!(pet instanceof OwnableEntity own) || own.getOwnerUUID() == null
                || !(own.getOwner() instanceof Player p) || !recognizes(pet, p)) return false;
        return p.isCrouching() || p.isInvisible() || head(p.getItemBySlot(EquipmentSlot.HEAD))
                || p instanceof ServerPlayer player && FieldSociety.masked(player);
    }

    static boolean mirror(PerkAction c) {
        if (c.at(".*mirror")) return true;
        if (!(c.p.pick(Math.min(5, c.p.blockInteractionRange()), 1, true) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK || !c.l.hasChunkAt(hit.getBlockPos())) return false;
        var state = c.l.getBlockState(hit.getBlockPos());
        return state.is(Blocks.WATER) && state.getFluidState().isSource();
    }

    static boolean reflect(PerkAction c) {
        var head = c.p.getItemBySlot(EquipmentSlot.HEAD);
        if (!head(head)) return c.say(FieldSociety.masked(c.p) ? "✓" : "×");
        int fooled = 0, total = 0, alerted = 0;
        for (var m : near(c.p, Mob.class, 16)) {
            if (!m.isAlive() || !(m instanceof Enemy)) continue;
            if (m.getTarget() == c.p) alerted++;
            if (!matches(head, m)) continue;
            total++;
            if (m.getTarget() != c.p) fooled++;
        }
        return c.say(label(head) + " · ✓ " + fooled + "/" + total + " · ! " + alerted);
    }

    static boolean call(PerkAction c) {
        var head = c.p.getItemBySlot(EquipmentSlot.HEAD);
        if (!head(head) || !c.block) return false;
        var at = c.b.relative(c.face);
        if (!c.l.hasChunkAt(at)) return false;
        boolean called = false;
        for (var m : near(c.p, Mob.class, 20)) {
            if (m.isAlive() && matches(head, m) && !(m instanceof OwnableEntity pet && pet.getOwnerUUID() != null))
                called |= m.getNavigation().moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 1.15);
        }
        if (called) sound(c.p, SoundEvents.NOTE_BLOCK_CHIME.value(), .85f);
        return called;
    }

    static void changed(LivingEquipmentChangeEvent e) {
        if (e.getSlot() == EquipmentSlot.HEAD && e.getEntity() instanceof ServerPlayer p
                && !e.getFrom().is(e.getTo().getItem())) spent.remove(p);
    }

    static boolean first(ServerPlayer p, Mob victim) {
        var stack = p.getItemBySlot(EquipmentSlot.HEAD);
        if (!head(stack) || spent.putIfAbsent(p, true) != null) return false;
        var other = p.level().getEntitiesOfClass(Mob.class, victim.getBoundingBox().inflate(10),
                m -> m != victim && m.isAlive() && m.canAttack(victim) && victim.canAttack(m)
                        && !m.isAlliedTo(p) && !SentinelPerks.ally(p, m)
                        && !(m instanceof OwnableEntity pet && pet.getOwnerUUID() != null))
                .stream().min(Comparator.comparingDouble(m -> victim.distanceToSqr(m))).orElse(null);
        if (other == null) return false;
        victim.setLastHurtByMob(other);
        other.setLastHurtByMob(victim);
        victim.setTarget(other);
        other.setTarget(victim);
        return true;
    }

    static boolean discover(Mob m, ServerPlayer p) {
        var stack = p.getItemBySlot(EquipmentSlot.HEAD);
        if (!head(stack) || m.getTarget() == p || !m.hasLineOfSight(p)) return false;
        var known = seen.get(m);
        if (known != null && known.player.equals(p.getUUID()) && known.head.equals(name(stack))) return false;
        seen.put(m, new Discovery(p.getUUID(), name(stack), p.level().getGameTime() + 100));
        m.getNavigation().stop();
        m.setDeltaMovement(0, m.getDeltaMovement().y, 0);
        m.setXxa(0);
        m.setZza(0);
        return true;
    }

    public static boolean confused(Mob m) {
        if (seen.isEmpty()) return false;
        Discovery d = seen.get(m);
        return d != null && m.level().getGameTime() < d.until;
    }
}
