package com.cybersicilian.exile_core.bestiary;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * The creature that ended a player's last Iteration (#3243): its entity type, custom name if any, what it held and
 * wore, and the harmful effects on the player when they fell. Stored on {@link BestiaryStudies} (kept through death)
 * for both the Ledger's Bestiary page and Exile Frontier's cryopod panel on wake.
 */
public record LastIteration(String entity, String customName, List<String> gear, List<String> effects) {
    public static final LastIteration EMPTY = new LastIteration("", "", List.of(), List.of());

    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    public LastIteration {
        entity = entity == null ? "" : entity;
        customName = customName == null ? "" : customName;
        gear = gear == null ? List.of() : List.copyOf(gear);
        effects = effects == null ? List.of() : List.copyOf(effects);
    }

    public boolean empty() { return entity.isEmpty(); }

    /** Resolves the killer's display name (its custom name if it had one, else the entity type's localized name). */
    public Component displayName() {
        if (!customName.isEmpty()) return Component.literal(customName);
        ResourceLocation id = ResourceLocation.tryParse(entity);
        if (id == null) return Component.literal(entity);
        return BuiltInRegistries.ENTITY_TYPE.getOptional(id).map(EntityType::getDescription)
                .orElseGet(() -> Component.literal(entity));
    }

    /** Captures who killed {@code victim}, what it held and wore, and the harmful effects on {@code victim}. */
    public static LastIteration capture(ServerPlayer victim, DamageSource source) {
        LivingEntity killer = killerOf(victim, source);
        if (killer == null || killer == victim) return EMPTY;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(killer.getType());
        String custom = killer.hasCustomName() && killer.getCustomName() != null ? killer.getCustomName().getString() : "";
        List<String> gear = new ArrayList<>();
        for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = killer.getItemBySlot(slot);
            if (!stack.isEmpty()) gear.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        }
        List<String> effects = new ArrayList<>();
        for (MobEffectInstance inst : victim.getActiveEffects()) {
            Holder<MobEffect> holder = inst.getEffect();
            if (!inst.isAmbient() && holder.value().getCategory() == MobEffectCategory.HARMFUL) {
                ResourceLocation effId = BuiltInRegistries.MOB_EFFECT.getKey(holder.value());
                if (effId != null && !effects.contains(effId.toString())) effects.add(effId.toString());
            }
        }
        return new LastIteration(id.toString(), custom, gear, effects);
    }

    private static LivingEntity killerOf(ServerPlayer victim, DamageSource source) {
        if (source != null) {
            if (source.getEntity() instanceof LivingEntity living) return living;
            if (source.getDirectEntity() instanceof LivingEntity living) return living;
        }
        return victim.getKillCredit();
    }

    public CompoundTag write() {
        CompoundTag t = new CompoundTag();
        if (empty()) return t;
        t.putString("entity", entity);
        if (!customName.isEmpty()) t.putString("name", customName);
        if (!gear.isEmpty()) {
            ListTag g = new ListTag();
            gear.forEach(s -> g.add(StringTag.valueOf(s)));
            t.put("gear", g);
        }
        if (!effects.isEmpty()) {
            ListTag ef = new ListTag();
            effects.forEach(s -> ef.add(StringTag.valueOf(s)));
            t.put("effects", ef);
        }
        return t;
    }

    public static LastIteration read(CompoundTag t) {
        if (t == null || t.isEmpty()) return EMPTY;
        String entity = t.getString("entity");
        if (entity.isEmpty()) return EMPTY;
        String name = t.getString("name");
        List<String> gear = new ArrayList<>();
        ListTag g = t.getList("gear", Tag.TAG_STRING);
        for (int i = 0; i < g.size(); i++) gear.add(g.getString(i));
        List<String> effects = new ArrayList<>();
        ListTag ef = t.getList("effects", Tag.TAG_STRING);
        for (int i = 0; i < ef.size(); i++) effects.add(ef.getString(i));
        return new LastIteration(entity, name, gear, effects);
    }
}
