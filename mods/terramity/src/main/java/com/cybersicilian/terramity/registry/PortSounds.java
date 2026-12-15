package com.cybersicilian.terramity.registry;

import com.cybersicilian.terramity.Terramity;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Sound events the port keeps, by Terramity's names; tools/keep.json "sounds" must list the same. */
public final class PortSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Terramity.MOD_ID);
    private static final Map<String, DeferredHolder<SoundEvent, SoundEvent>> BY_NAME = new LinkedHashMap<>();

    private static final String[] NAMES = { "fairyambient", "sword_sharpen", "poof", "massive_thud", "bottlepop", "hexed",
            "stone_slide", "trail_guardian_laser", "trial_guardian_alarm", "trial_guardian_scream", "trial_guardian_knuckles",
            "clap", "ascendedbottom", "unlock", "buzz", "electric_shock", "laser", "turret_start", "ting",
            "moondrill_cannon", "moon_exploding",
            // S6: the sniffers
            "super_sniffer_extreme_sniff", "super_sniffer_beam_charge", "super_sniffer_beam_fire", "super_sniffer_warp",
            "super_sniffer_random", "super_sniffer_aura", "super_sniffer_phase_transition", "super_sniffer_spirit_bomb_start",
            "super_sniffer_kill", "super_sniffer_death", "summon_ultra_sniffer", "ultra_sniffer_teleport", "ultra_sniffer_punch",
            "ultra_sniffer_beam_charge", "ultra_sniffer_extreme_sniff", "bassy_thud", "slash1", "slash2", "slash3" };

    static {
        for (String name : NAMES) {
            BY_NAME.put(name, SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Terramity.id(name))));
        }
    }

    private PortSounds() {
    }

    public static SoundEvent get(String name) {
        DeferredHolder<SoundEvent, SoundEvent> holder = BY_NAME.get(name);
        if (holder == null) {
            throw new IllegalArgumentException("terramity sound not ported: " + name);
        }
        return holder.get();
    }

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
