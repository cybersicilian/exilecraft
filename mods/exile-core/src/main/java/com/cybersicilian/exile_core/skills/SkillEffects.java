package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.UltimineRange;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.SkillActs;
import com.cybersicilian.exile_core.stamina.Stamina;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The flat bonuses of raw skill level that Core itself applies (Skills and perks tab, Flat bonuses): weapon-class
 * damage and attack speed, bow damage, armour efficiency and FTB Ultimine's
 * range by Mining level ({@link UltimineRange}, #932); spell damage ({@link #SPELLS}) and, with Iron's Spells, cast
 * time; a minion's damage and how well it takes hits (#744). Bonuses that
 * belong to another system (forge heat, brew strength, prices) are read by that system through
 * {@link ExileSkills#bonus}. Digging speed, yields, movement and the other data-read kinds are
 * {@code skills/passive/}'s (docs/progression/passives.md).
 */
public final class SkillEffects {
    static final ResourceLocation ATTACK = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "weapon_class_speed");
    static final ResourceLocation REACH = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "architect_builders_reach");
    /** Builder's Reach: how much farther a block in hand goes down, in blocks. */
    static final double BUILDERS_REACH = 2;
    static final ResourceLocation ULTIMINE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "mining_ultimine_range");
    /** FTB Ultimine's per-player addition to its configured block cap; absent without the mod. */
    private static final ResourceLocation ULTIMINE_BLOCKS = ResourceLocation.fromNamespaceAndPath("ftbultimine", "max_blocks_modifier");
    static final ResourceLocation CAST_SPEED = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "channeling_cast_speed");
    static final ResourceLocation SUMMON_DAMAGE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "summoning_construct_damage");
    private static final ResourceLocation IRONS_CAST_TIME = ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "cast_time_reduction");
    private static final ResourceLocation IRONS_SUMMON_DAMAGE = ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "summon_damage");
    /** Spell damage of every magic mod (Iron's schools, Ars Nouveau): Channeling's {@code spell_damage} scales it. */
    public static final TagKey<DamageType> SPELLS = TagKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "spells"));

    @SubscribeEvent
    public void onIncoming(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        float amount = event.getAmount();
        if (source.getEntity() instanceof LivingEntity attacker && attacker != event.getEntity()) {
            // A spell is Channeling's, even one that flies like an arrow; anything else is its weapon class's.
            Skill s = source.is(SPELLS) ? null : CombatEvents.skillFor(source, attacker);
            // A creature's claws and fists are its melee weapon: Warrior's damage reaches an unarmed mob's own blow.
            if (s == null && !(attacker instanceof Player) && source.getDirectEntity() == attacker) s = Skill.WARRIOR;
            String stat = source.is(SPELLS) ? "channeling.spell_damage" : s == null ? null : s.id() + ".damage";
            if (stat != null) amount *= (float) (1.0 + ExileSkills.bonus(attacker, stat));
            if (!event.isCanceled() && amount > 0 && attacker instanceof ServerPlayer p) {
                float gain = (float) Math.max(0.0, SkillStats.hook(p, SkillStats.STAMINA_ON_HIT));
                if (gain > 0.0F) Stamina.restore(p, gain);
            }
        }
        // Summoning: a minion hits harder for its owner, and holds together longer under hits (#744).
        ServerPlayer commander = SkillActs.minionOwner(source.getEntity());
        if (commander != null) amount *= (float) (1.0 + ExileSkills.bonus(commander, "summoning.construct_damage"));
        ServerPlayer keeper = SkillActs.minionOwner(event.getEntity());
        if (keeper != null) amount *= (float) (1.0 - Math.min(0.9, ExileSkills.bonus(keeper, "summoning.construct_hold")));
        LivingEntity victim = event.getEntity();
        if (victim != null) {
            // Armour efficiency: scaled by how armoured the entity is, clamped at 90% mitigation.
            double armor = Math.min(1.0, victim.getArmorValue() / 20.0);
            amount *= (float) (1.0 - Math.min(0.9, 0.5 * armor * ExileSkills.bonus(victim, "sentinel.armor_efficiency")));
        }
        event.setAmount(amount);
    }

    @SubscribeEvent
    public void onBlock(LivingShieldBlockEvent event) {
        if (event.isCanceled() || !event.getBlocked()) return;
        if (event.getEntity() instanceof ServerPlayer p) {
            float gain = (float) Math.max(0.0, SkillStats.hook(p, SkillStats.STAMINA_ON_BLOCK));
            if (gain > 0.0F) Stamina.restore(p, gain);
        }
    }

    @SubscribeEvent
    public void onKill(LivingDeathEvent event) {
        if (event.isCanceled() || event.getEntity() == null) return;
        if (event.getSource().getEntity() instanceof ServerPlayer p && p != event.getEntity()) {
            float gain = (float) Math.max(0.0, SkillStats.hook(p, SkillStats.STAMINA_ON_KILL));
            if (gain > 0.0F) Stamina.restore(p, gain);
        }
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        Skill weapon = CombatEvents.classOf(p.getMainHandItem());
        set(p.getAttribute(Attributes.ATTACK_SPEED), ATTACK, weapon == null ? 0 : ExileSkills.bonus(p, weapon.id() + ".attack_speed"));
        boolean building = p.isHolding(stack -> stack.getItem() instanceof BlockItem) && ExileSkills.has(p, "architect.builders_reach");
        set(p.getAttribute(Attributes.BLOCK_INTERACTION_RANGE), REACH, building ? BUILDERS_REACH : 0, AttributeModifier.Operation.ADD_VALUE);
        BuiltInRegistries.ATTRIBUTE.getHolder(ULTIMINE_BLOCKS).ifPresent(a -> ultimine(p, a));
        // Iron's Spells' own attributes, absent without it: cast time, and its summons' damage (#744).
        BuiltInRegistries.ATTRIBUTE.getHolder(IRONS_CAST_TIME).ifPresent(a -> set(p.getAttribute(a), CAST_SPEED, ExileSkills.bonus(p, "channeling.cast_speed")));
        BuiltInRegistries.ATTRIBUTE.getHolder(IRONS_SUMMON_DAMAGE).ifPresent(a -> set(p.getAttribute(a), SUMMON_DAMAGE, ExileSkills.bonus(p, "summoning.construct_damage")));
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
