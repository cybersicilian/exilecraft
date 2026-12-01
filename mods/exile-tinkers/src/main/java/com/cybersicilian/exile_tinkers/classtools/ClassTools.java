package com.cybersicilian.exile_tinkers.classtools;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The class tool types (#542, {@code docs/progression/combat-classes.md}): the registries behind their verbs. The tools
 * themselves are {@code registry/TinkersItems}; each one's verb is a born trait in this package (the sling's
 * {@link SlingingModifier}, the mace's {@link DentingModifier}, the whip's {@link MarkingModifier}, the horn's
 * {@link CallModifier} and the lute's {@link SongModifier}). The throwing knife and chakram need no code: Tinkers'
 * {@code throwing} trait throws them (and Exile Core's techniques time the release), {@code loyal} brings the chakram
 * back.
 */
public final class ClassTools {
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ExileTinkers.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileTinkers.MODID);

    /** What a sling throws: {@code #exile_tinkers:sling_stones}, from the ammo slot first. */
    public static final TagKey<Item> SLING_STONES = TagKey.create(Registries.ITEM, ExileTinkers.id("sling_stones"));

    /** A mace's dent: each level takes {@link #DENT_ARMOR} armour off the struck foe while it lasts. */
    public static final double DENT_ARMOR = 2.0;
    public static final DeferredHolder<MobEffect, MobEffect> DENTED = EFFECTS.register("dented",
            () -> new MobEffect(MobEffectCategory.HARMFUL, 0x8A8F96) {}
                    .addAttributeModifier(Attributes.ARMOR, ExileTinkers.id("effect.dented"), -DENT_ARMOR,
                            AttributeModifier.Operation.ADD_VALUE));

    public static final DeferredHolder<EntityType<?>, EntityType<SlingStone>> SLING_STONE = ENTITIES.register("sling_stone",
            () -> EntityType.Builder.<SlingStone>of(SlingStone::new, MobCategory.MISC).sized(0.25F, 0.25F)
                    .clientTrackingRange(4).updateInterval(10).build("sling_stone"));

    private ClassTools() {
    }

    public static Holder<MobEffect> dented() {
        return DENTED;
    }

    public static void register(IEventBus modBus) {
        EFFECTS.register(modBus);
        ENTITIES.register(modBus);
    }
}
