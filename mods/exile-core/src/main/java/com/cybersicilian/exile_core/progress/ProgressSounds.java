package com.cybersicilian.exile_core.progress;

import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The progression toast's sounds ({@code assets/exile_core/sounds.json}): a quill on paper, a wax seal pressed, a low
 * bell. Each is its own event so a resource pack can recast it.
 */
public final class ProgressSounds {
    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ExileCore.MODID);

    public static final Supplier<SoundEvent> QUILL = register("progress.quill");
    public static final Supplier<SoundEvent> SEAL = register("progress.seal");
    public static final Supplier<SoundEvent> BELL = register("progress.bell");

    private ProgressSounds() {}

    static void init(IEventBus modBus) { SOUNDS.register(modBus); }

    private static Supplier<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name)));
    }
}
