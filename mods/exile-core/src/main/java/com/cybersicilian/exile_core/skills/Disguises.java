package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.accessory.ArmorSlots;
import com.cybersicilian.exile_core.character.BareBody;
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
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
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

    /** Disguises cannot pacify bosses or commandeer somebody's tamed animal. */
    private static boolean wild(Mob m) {
        return m.isAlive() && !m.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)
                && !(m instanceof OwnableEntity pet && pet.getOwnerUUID() != null);
    }

    static boolean passes(ServerPlayer p, Mob m) {
        if (!wild(m) || !matches(p.getItemBySlot(EquipmentSlot.HEAD),m) || m.getLastHurtByMob() == p) return false;
        if (active(p,"costumeChange") && has(p,OddJobsWaveSixPerks.COSTUME_CHANGE)
                && state(p).getString("costumeHead").equals(name(p.getItemBySlot(EquipmentSlot.HEAD)))) return true;
        return has(p,"disguise.walk_the_walk") && !p.isSprinting() && !p.isPassenger() && p.onGround()
                && p.getDeltaMovement().horizontalDistanceSqr() < .04;
    }

    /** The same head-slot restrictions as BodySlots. A real switch buys time to break sight. */
    static boolean canSwap(ServerPlayer p, ItemStack held) {
        ItemStack old = p.getItemBySlot(EquipmentSlot.HEAD);
        return head(old) && !old.is(held.getItem()) && head(held) && ArmorSlots.accepts(held)
                && held.canEquip(EquipmentSlot.HEAD,p) && !BareBody.refuses(p,EquipmentSlot.HEAD)
                && (p.isCreative() || !EnchantmentHelper.has(old,EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE));
    }

    static void change(ServerPlayer p) {
        ItemStack head = p.getItemBySlot(EquipmentSlot.HEAD);
        var pursuers = near(p,Mob.class,16).stream()
                .filter(m -> m.getTarget()==p && wild(m) && matches(head,m)).toList();
        if (pursuers.isEmpty() || !ready(p,"costumeReuse",200)) return;
        state(p).putString("costumeHead",name(head));
        start(p,"costumeChange",60);
        for (Mob m : pursuers) {
            if (m.getLastHurtByMob()==p) m.setLastHurtByMob(null);
            m.setTarget(null);
            if (m.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                    && m.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null)==p)
                m.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            m.getNavigation().stop();
        }
    }

    static java.util.List<Mob> answers(ServerPlayer p) {
        if (!active(p,"disguiseEcho") || !has(p,StealthPerks.IN_CHARACTER)) return java.util.List.of();
        ItemStack head = p.getItemBySlot(EquipmentSlot.HEAD);
        if (!name(head).equals(state(p).getString("echoHead"))) return java.util.List.of();
        return near(p,Mob.class,16).stream().filter(m -> matches(head,m)).toList();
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
        if (!c.l.hasChunkAt(at) || !c.l.isEmptyBlock(at) || !c.l.getBlockState(at.below())
                .isFaceSturdy(c.l,at.below(),net.minecraft.core.Direction.UP)) return false;
        boolean called = false;
        for (var m : near(c.p, Mob.class, 20)) {
            if (!wild(m) || m.getTarget()!=null || !matches(head,m)) continue;
            var path = m.getNavigation().createPath(at,0);
            if (path != null && path.canReach()) called |= m.getNavigation().moveTo(path,1.15);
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
        if (!wild(victim) || !(victim instanceof Enemy) || victim.isAlliedTo(p)
                || !matches(stack,victim) || spent.putIfAbsent(p, true) != null) return false;
        var other = p.level().getEntitiesOfClass(Mob.class, victim.getBoundingBox().inflate(10),
                m -> m != victim && m instanceof Enemy && wild(m) && !m.isAlliedTo(p) && !victim.isAlliedTo(m)
                        && victim.distanceToSqr(m)<=100 && victim.hasLineOfSight(m)
                        && m.canAttack(victim) && victim.canAttack(m))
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
        if (!wild(m) || !matches(stack,m) || m.getTarget() == p || !m.hasLineOfSight(p)) return false;
        var known = seen.get(m);
        if (known != null && known.player.equals(Characters.id(p)) && known.head.equals(name(stack))) return false;
        seen.put(m, new Discovery(Characters.id(p), name(stack), p.level().getGameTime() + 100));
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
