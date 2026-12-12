package com.cybersicilian.exile_tinkers.artefact;

import com.cybersicilian.exile.rules.artifact.ArtifactForm;
import com.cybersicilian.exile.rules.artifact.ArtifactMaterial;
import com.cybersicilian.exile.rules.artifact.ArtifactMaterials;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.modifiers.ModifierManager;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Registers every generated-artifact trait modifier ({@code exile_tinkers:artifact_<trait>}) (#3287, part of #1425):
 * one per material trait in {@link ArtifactMaterials#all()} (union {@link ArtifactMaterials#STARTER}), plus every form
 * fallback verb ({@code artifact_cut}, {@code artifact_fell}, {@code artifact_ward}, {@code artifact_bind},
 * {@code artifact_keep}, and the six regalia verbs).
 *
 * <p>Each modifier is a static {@link NoLevelsModifier}; legendary combat and armour traits act through NeoForge
 * damage/heal hooks so a found heirloom blade, axe, or helm carries its material's real signature verb in play.
 */
public final class ArtifactTraitModifiers {
    private static final Map<String, ModifierId> REGISTERED = new LinkedHashMap<>();
    private static final Map<LivingEntity, StrikeChain> CHAINS = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> HUSHED_UNTIL = new WeakHashMap<>();

    private record StrikeChain(LivingEntity target, int hits, long lastTick) {}

    private ArtifactTraitModifiers() {}

    /** Returns every canonical trait id ({@code artifact_<id>}) known to the pack table and form verbs. */
    public static Set<String> knownTraitIds() {
        Set<String> ids = new LinkedHashSet<>();
        for (ArtifactMaterial m : ArtifactMaterials.STARTER) ids.add("artifact_" + m.trait());
        for (ArtifactMaterial m : ArtifactMaterials.all()) ids.add("artifact_" + m.trait());
        for (ArtifactForm f : ArtifactForm.values()) ids.add("artifact_" + f.verb.id());
        return Collections.unmodifiableSet(ids);
    }

    /** Returns the {@link ModifierId} for a generated trait id ({@code artifact_...}), or null if unknown. */
    public static ModifierId modifierId(String traitId) {
        if (traitId == null || traitId.isBlank()) return null;
        ModifierId found = REGISTERED.get(traitId);
        if (found != null) return found;
        return new ModifierId(ExileTinkers.id(traitId));
    }

    /** Registers all generated-artifact trait modifiers with Tinkers (mod bus). */
    public static void registerModifiers(ModifierManager.ModifierRegistrationEvent event) {
        REGISTERED.clear();
        for (String id : knownTraitIds()) {
            ModifierId modId = new ModifierId(ExileTinkers.id(id));
            event.registerStatic(modId, new NoLevelsModifier());
            REGISTERED.put(id, modId);
        }
    }

    /** Hooks combat, defence and hush verbs onto the NeoForge event bus. */
    public static void register() {
        NeoForge.EVENT_BUS.addListener(ArtifactTraitModifiers::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(ArtifactTraitModifiers::onDamagePost);
        NeoForge.EVENT_BUS.addListener(ArtifactTraitModifiers::onHeal);
    }

    private static boolean hasTrait(ItemStack stack, String traitId) {
        if (stack.isEmpty() || !(stack.getItem() instanceof IModifiable) || !ToolStack.isInitialized(stack)) {
            return false;
        }
        ModifierId id = REGISTERED.get(traitId);
        return id != null && ModifierUtil.getModifierLevel(stack, id) > 0;
    }

    private static boolean wornHasTrait(LivingEntity entity, String traitId) {
        return hasTrait(entity.getItemBySlot(EquipmentSlot.HEAD), traitId)
                || hasTrait(entity.getItemBySlot(EquipmentSlot.CHEST), traitId)
                || hasTrait(entity.getItemBySlot(EquipmentSlot.LEGS), traitId)
                || hasTrait(entity.getItemBySlot(EquipmentSlot.FEET), traitId);
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()) return;
        float amount = event.getAmount();
        if (amount <= 0f) return;

        // Offensive weapon traits on the attacker's main hand
        if (event.getSource().getEntity() instanceof LivingEntity attacker) {
            ItemStack weapon = attacker.getMainHandItem();
            if (!weapon.isEmpty() && weapon.getItem() instanceof IModifiable && ToolStack.isInitialized(weapon)) {
                if (hasTrait(weapon, "artifact_bane_undead") && victim.getType().is(EntityTypeTags.UNDEAD)) {
                    amount *= 1.35f;
                }
                if (hasTrait(weapon, "artifact_scorching") && victim.isOnFire()) {
                    amount *= 1.30f;
                }
                if (hasTrait(weapon, "artifact_valiant") && victim.getArmorValue() >= 4) {
                    amount *= 1.25f;
                }
                if (hasTrait(weapon, "artifact_dragonbane") && victim instanceof EnderDragon) {
                    amount *= 1.40f;
                }
                if (hasTrait(weapon, "artifact_unmoored") && !victim.onGround()) {
                    amount *= 1.35f;
                }
                if (hasTrait(weapon, "artifact_insatiable")) {
                    long now = victim.level().getGameTime();
                    StrikeChain prev = CHAINS.get(attacker);
                    int hits = (prev != null && prev.target() == victim && now - prev.lastTick() <= 80L)
                            ? Math.min(prev.hits() + 1, 5) : 1;
                    CHAINS.put(attacker, new StrikeChain(victim, hits, now));
                    amount *= 1.0f + 0.08f * (hits - 1);
                }
                if (hasTrait(weapon, "artifact_cut") || hasTrait(weapon, "artifact_fell")
                        || hasTrait(weapon, "artifact_tempered") || hasTrait(weapon, "artifact_hardbite")) {
                    amount *= 1.10f;
                }
            }
        }

        // Defensive armour traits on the victim's worn helm/armour
        if (wornHasTrait(victim, "artifact_grounded") && event.getSource().is(DamageTypeTags.IS_LIGHTNING)) {
            event.setCanceled(true);
            return;
        }
        if (wornHasTrait(victim, "artifact_blastproof") && event.getSource().is(DamageTypeTags.IS_EXPLOSION)) {
            amount *= 0.50f;
        }
        if (wornHasTrait(victim, "artifact_bane_undead")
                && event.getSource().getEntity() instanceof LivingEntity att
                && att.getType().is(EntityTypeTags.UNDEAD)) {
            amount *= 0.75f;
        }
        if (wornHasTrait(victim, "artifact_valiant")
                && event.getSource().getEntity() instanceof LivingEntity att
                && att.getArmorValue() >= 4) {
            amount *= 0.80f;
        }
        if (wornHasTrait(victim, "artifact_ward") || wornHasTrait(victim, "artifact_tempered")) {
            amount *= 0.90f;
        }
        if (wornHasTrait(victim, "artifact_void_drink") && event.getSource().is(DamageTypeTags.IS_FIRE)) {
            amount *= 0.75f;
        }

        if (amount != event.getAmount()) {
            event.setAmount(amount);
        }
    }

    private static void onDamagePost(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || event.getNewDamage() <= 0f) return;
        if (!(event.getSource().getEntity() instanceof LivingEntity attacker)) return;
        ItemStack weapon = attacker.getMainHandItem();
        if (weapon.isEmpty() || !(weapon.getItem() instanceof IModifiable) || !ToolStack.isInitialized(weapon)) {
            return;
        }

        if (hasTrait(weapon, "artifact_tolling")) {
            AABB box = victim.getBoundingBox().inflate(4.0);
            for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e != attacker && e != victim && e instanceof Enemy && e.isAlive())) {
                Vec3 push = other.position().subtract(victim.position()).normalize().scale(0.35);
                other.push(push.x, 0.15, push.z);
                other.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0));
            }
            level.playSound(null, victim.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.7f, 1.25f);
            level.sendParticles(ParticleTypes.SONIC_BOOM, victim.getX(), victim.getY() + 1.0, victim.getZ(), 1, 0, 0, 0, 0);
        }
        if (hasTrait(weapon, "artifact_heavy") || hasTrait(weapon, "artifact_blunt_head")) {
            Vec3 away = victim.position().subtract(attacker.position()).normalize().scale(0.45);
            victim.push(away.x, 0.2, away.z);
        }
        if (hasTrait(weapon, "artifact_hush")) {
            HUSHED_UNTIL.put(victim, level.getGameTime() + 100L);
        }
        if (hasTrait(weapon, "artifact_heraldry")) {
            victim.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0));
        }
        if (hasTrait(weapon, "artifact_mana_mended") && weapon.isDamageableItem() && weapon.getDamageValue() > 0) {
            weapon.setDamageValue(Math.max(0, weapon.getDamageValue() - 1));
        }
    }

    private static void onHeal(LivingHealEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) return;
        Long until = HUSHED_UNTIL.get(entity);
        if (until != null && entity.level().getGameTime() <= until) {
            event.setCanceled(true);
        }
    }
}
