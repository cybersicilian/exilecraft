package org.thecelestialworkshop.celestisynth.common.registry;

import org.thecelestialworkshop.celestisynth.Celestisynth;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;

public class CSSoundEvents {

    public static final DeferredRegister<SoundEvent> SOUND_EVENTS = DeferredRegister.create(Registries.SOUND_EVENT, Celestisynth.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> STEP = createSound("step");
    public static final DeferredHolder<SoundEvent, SoundEvent> HOP = createSound("hop");
    public static final DeferredHolder<SoundEvent, SoundEvent> SWORD_SWING = createSound("sword_swing");
    public static final DeferredHolder<SoundEvent, SoundEvent> SWORD_SWING_FIRE = createSound("sword_swing_fire");
    public static final DeferredHolder<SoundEvent, SoundEvent> AIR_SWING = createSound("air_swing");
    public static final DeferredHolder<SoundEvent, SoundEvent> IMPACT_HIT = createSound("impact_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> SWORD_CLASH = createSound("sword_clash");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIRE_SHOOT = createSound("fire_shoot");
    public static final DeferredHolder<SoundEvent, SoundEvent> WIND_STRIKE = createSound("wind_strike");
    public static final DeferredHolder<SoundEvent, SoundEvent> WHIRLWIND = createSound("whirlwind");
    public static final DeferredHolder<SoundEvent, SoundEvent> LOUD_IMPACT = createSound("loud_impact");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLING = createSound("bling");
    public static final DeferredHolder<SoundEvent, SoundEvent> LASER_SHOOT = createSound("laser_shoot");
    public static final DeferredHolder<SoundEvent, SoundEvent> VANISH = createSound("vanish");
    public static final DeferredHolder<SoundEvent, SoundEvent> FROZEN_SLASH = createSound("frozen_slash");
    public static final DeferredHolder<SoundEvent, SoundEvent> ICE_CAST = createSound("ice_cast");
    public static final DeferredHolder<SoundEvent, SoundEvent> GROUND_IMPACT_WATER = createSound("ground_impact_water");
    public static final DeferredHolder<SoundEvent, SoundEvent> SLASH_WATER = createSound("slash_water");
    public static final DeferredHolder<SoundEvent, SoundEvent> WATER_CAST = createSound("water_cast");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASS_DROP = createSound("bass_drop");
    public static final DeferredHolder<SoundEvent, SoundEvent> BASS_PULSE = createSound("bass_pulse");
    public static final DeferredHolder<SoundEvent, SoundEvent> HEARTBEAT = createSound("heartbeat");

    public static final DeferredHolder<SoundEvent, SoundEvent> TRAVERSER_DEATH = createSound("traverser_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRAVERSER_HURT = createSound("traverser_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRAVERSER_STEP = createSound("traverser_step");

    public static DeferredHolder<SoundEvent, SoundEvent> createSound(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(Celestisynth.prefix(name)));
    }
}
