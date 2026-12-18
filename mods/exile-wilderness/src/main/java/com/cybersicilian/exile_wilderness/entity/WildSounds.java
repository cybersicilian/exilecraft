package com.cybersicilian.exile_wilderness.entity;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The wild's voices, made by {@code tools/sounds/wild_voices.py}. */
public final class WildSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ExileWilderness.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> THRUSH = sound("thrush");
    public static final DeferredHolder<SoundEvent, SoundEvent> WREN = sound("wren");
    public static final DeferredHolder<SoundEvent, SoundEvent> FINCH = sound("finch");
    public static final DeferredHolder<SoundEvent, SoundEvent> WOODPECKER = sound("woodpecker");
    public static final DeferredHolder<SoundEvent, SoundEvent> KINGFISHER = sound("kingfisher");
    public static final DeferredHolder<SoundEvent, SoundEvent> HERON = sound("heron");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRANE = sound("crane");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUAIL = sound("quail");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRIFTLARK = sound("driftlark");
    public static final DeferredHolder<SoundEvent, SoundEvent> GALE_SWIFT = sound("gale_swift");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRICKET = sound("cricket");
    public static final DeferredHolder<SoundEvent, SoundEvent> CICADA = sound("cicada");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRASSHOPPER = sound("grasshopper");
    public static final DeferredHolder<SoundEvent, SoundEvent> TREE_FROG = sound("tree_frog");

    private WildSounds() {}

    static DeferredHolder<SoundEvent, SoundEvent> sound(String id) {
        return SOUNDS.register("entity." + id + ".call", () -> SoundEvent.createVariableRangeEvent(ExileWilderness.id("entity." + id + ".call")));
    }
}
