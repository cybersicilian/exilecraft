package com.cybersicilian.exile_core.skills.passive;

import com.cybersicilian.exile_core.skills.EnchantingPerks;
import com.cybersicilian.exile_core.gear.BrokenGear;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.SkillStats;
import com.cybersicilian.exile_core.skills.passive.Passive.Kind;
import com.cybersicilian.exile_core.skills.passive.Passive.Scope;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The {@code attribute} and {@code break_speed} passives: transient attribute modifiers, set once a second and when the
 * held item changes. An attribute syncs to the client, so it predicts what the server decides: a digging bonus read only
 * on the server's break-speed event was never felt, since the client mines at its own pace. A mount's modifiers come off
 * when its rider gets down; an attribute no mod in the pack registers is skipped.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class PassiveAttributes {
    private static final ResourceLocation BRIDGE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bridgework");
    private static final Map<ResourceLocation, Optional<Holder<Attribute>>> ATTRIBUTES = new ConcurrentHashMap<>();

    private PassiveAttributes() {}

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 7 && NicheActs.real(p)) refresh(p);
    }

    @SubscribeEvent
    public static void grave(net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed e) {
        if (e.getState().is(com.cybersicilian.exile_core.event.NicheMods.GRAVES))
            e.setNewSpeed((float) (e.getNewSpeed() * (1 + SkillStats.predicted(e.getEntity(), "undertaking.speed_opening_graves"))));
    }

    @SubscribeEvent
    public static void onHeld(LivingEquipmentChangeEvent e) {
        if (NicheActs.real(e.getEntity())) refresh((ServerPlayer) e.getEntity());
    }

    @SubscribeEvent
    public static void onDismount(EntityMountEvent e) {
        if (!e.isDismounting() || e.getLevel().isClientSide() || !(e.getEntityBeingMounted() instanceof LivingEntity mount)) return;
        for (Passive pv : Passives.of(Kind.ATTRIBUTE)) {
            Holder<Attribute> a = pv.scope() == Scope.MOUNT ? attribute(pv.attribute()) : null;
            AttributeInstance inst = a == null ? null : mount.getAttribute(a);
            if (inst != null) inst.removeModifier(id(pv));
        }
    }

    /** Sets every attribute passive on the player (or the mount they ride) to what their levels and state give now. */
    public static void refresh(ServerPlayer p) {
        SkillStats.PREDICTED.forEach((stat, attr) -> set(p.getAttribute(attr), attr.getId(),
                ExileSkills.bonus(p, stat), AttributeModifier.Operation.ADD_VALUE));
        for (Passive pv : Passives.of(Kind.ATTRIBUTE)) {
            LivingEntity on = pv.scope() != Scope.MOUNT ? p : p.getVehicle() instanceof LivingEntity m ? m : null;
            Holder<Attribute> a = attribute(pv.attribute());
            if (on == null || a == null) continue;
            set(on.getAttribute(a), id(pv), Passives.bonus(p, pv, Cue.Hit.NONE) * pv.per(),
                    pv.add() ? AttributeModifier.Operation.ADD_VALUE : AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        }
        var hand = p.getMainHandItem();
        String mode = hand.isEnchanted() && !BrokenGear.isBroken(hand) && ExileSkills.has(p, EnchantingPerks.BRIDGEWORK)
                ? EnchantingPerks.bridgeTrait(hand) : "";
        set(p.getAttribute(Attributes.ARMOR), BRIDGE, mode.equals("ward") ? 2 : 0, AttributeModifier.Operation.ADD_VALUE);
        set(p.getAttribute(Attributes.ENTITY_INTERACTION_RANGE), BRIDGE, mode.equals("reach") ? .75 : 0, AttributeModifier.Operation.ADD_VALUE);
        set(p.getAttribute(Attributes.BLOCK_INTERACTION_RANGE), BRIDGE, mode.equals("reach") ? .75 : 0, AttributeModifier.Operation.ADD_VALUE);
        set(p.getAttribute(Attributes.BLOCK_BREAK_SPEED), BRIDGE, mode.equals("haste") ? .25 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        AttributeInstance dig = p.getAttribute(Attributes.BLOCK_BREAK_SPEED);
        for (Passive pv : Passives.of(Kind.BREAK_SPEED)) {
            boolean held = pv.items() == null || pv.items().test(p.getMainHandItem().getItemHolder());
            set(dig, id(pv), held ? Passives.bonus(p, pv, Cue.Hit.NONE) : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        }
    }

    static ResourceLocation id(Passive pv) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "passive/" + pv.stat()); }

    @Nullable
    private static Holder<Attribute> attribute(@Nullable ResourceLocation id) {
        if (id == null) return null;
        return ATTRIBUTES.computeIfAbsent(id, k -> BuiltInRegistries.ATTRIBUTE.getHolder(k).map(h -> (Holder<Attribute>) h)).orElse(null);
    }

    private static void set(@Nullable AttributeInstance inst, ResourceLocation id, double amount, AttributeModifier.Operation op) {
        if (inst == null) return;
        AttributeModifier old = inst.getModifier(id);
        if (amount == 0) {
            if (old != null) inst.removeModifier(id);
        } else if (old == null || Math.abs(old.amount() - amount) > 1.0E-6 || old.operation() != op) {
            inst.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
        }
    }
}
