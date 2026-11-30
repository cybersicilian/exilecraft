package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.UltimineRange;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.CombatEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The flat bonuses of raw skill level that Core itself applies (Skills and perks tab, Flat bonuses): digging and
 * felling speed, weapon-class damage and attack speed, bow damage, armour efficiency, movement speed and FTB Ultimine's
 * range by Mining level ({@link UltimineRange}, #932). Bonuses that
 * belong to another system (forge heat, brew strength, prices) are read by that system through
 * {@link ExileSkills#bonus}.
 */
public final class SkillEffects {
    static final ResourceLocation MOVE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "agility_speed");
    static final ResourceLocation ATTACK = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "weapon_class_speed");
    static final ResourceLocation ULTIMINE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "mining_ultimine_range");
    /** FTB Ultimine's per-player addition to its configured block cap; absent without the mod. */
    private static final ResourceLocation ULTIMINE_BLOCKS = ResourceLocation.fromNamespaceAndPath("ftbultimine", "max_blocks_modifier");

    @SubscribeEvent
    public void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        String stat = event.getState().is(BlockTags.LOGS) ? "logging.fell_speed" : "mining.dig_speed";
        event.setNewSpeed((float) (event.getNewSpeed() * (1.0 + ExileSkills.bonus(p, stat))));
    }

    @SubscribeEvent
    public void onIncoming(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        float amount = event.getAmount();
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != event.getEntity()) {
            Skill s = CombatEvents.skillFor(source, attacker);
            if (s != null) amount *= (float) (1.0 + ExileSkills.bonus(attacker, s.id() + ".damage"));
        }
        if (event.getEntity() instanceof ServerPlayer victim) {
            // Armour efficiency: up to +30% of the armour's own share of protection, scaled by how armoured you are.
            double armor = Math.min(1.0, victim.getArmorValue() / 20.0);
            amount *= (float) (1.0 - 0.5 * armor * ExileSkills.bonus(victim, "sentinel.armor_efficiency"));
        }
        event.setAmount(amount);
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        set(p.getAttribute(Attributes.MOVEMENT_SPEED), MOVE, ExileSkills.bonus(p, "agility.move_speed"));
        Skill weapon = CombatEvents.classOf(p.getMainHandItem());
        set(p.getAttribute(Attributes.ATTACK_SPEED), ATTACK, weapon == null ? 0 : ExileSkills.bonus(p, weapon.id() + ".attack_speed"));
        BuiltInRegistries.ATTRIBUTE.getHolder(ULTIMINE_BLOCKS).ifPresent(a -> ultimine(p, a));
    }

    /** Ultimine's range from Mining: the config's floor plus what this level adds (#932). */
    static void ultimine(ServerPlayer p, Holder<Attribute> attribute) {
        set(p.getAttribute(attribute), ULTIMINE, UltimineRange.bonus(ExileSkills.level(p, Skill.MINING)), AttributeModifier.Operation.ADD_VALUE);
    }

    private static void set(AttributeInstance inst, ResourceLocation id, double amount) {
        set(inst, id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    private static void set(AttributeInstance inst, ResourceLocation id, double amount, AttributeModifier.Operation op) {
        if (inst == null) return;
        if (amount <= 0) {
            inst.removeModifier(id);
            return;
        }
        AttributeModifier old = inst.getModifier(id);
        if (old != null && Math.abs(old.amount() - amount) < 1e-6) return;
        inst.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
    }
}
