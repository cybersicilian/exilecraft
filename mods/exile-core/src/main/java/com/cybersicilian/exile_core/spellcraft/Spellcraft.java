package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile.rules.spellcraft.Mastery;
import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Spellcraft in Exile Core (docs/progression/spellcraft.md, #528): stains and their reactions, the circle gate on
 * casting, and school marks. The rules are {@code com.cybersicilian.exile.rules.spellcraft}; this package carries them
 * out in the world, and {@code compat/irons} and {@code compat/ars} feed it each mod's casts and spell damage, behind
 * loaded-mod guards. {@link #init} is the one line ExileCore calls.
 */
public final class Spellcraft {
    private Spellcraft() {}

    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    static final Codec<Mastery> MASTERY_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("marks").forGetter(Spellcraft::marksById),
            Codec.STRING.optionalFieldOf("tradition").forGetter(m -> m.tradition().map(School::id))
    ).apply(i, Spellcraft::masteryOf));

    /** A player's school marks and tradition. Kept through death. */
    public static final Supplier<AttachmentType<Mastery>> MASTERY = ATTACHMENTS.register("spell_mastery",
            () -> AttachmentType.builder(Mastery::none).serialize(MASTERY_CODEC).copyOnDeath().build());

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        StainEffects.EFFECTS.register(modBus);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(GlyphSchools.INSTANCE));
        StainTicks.init();
        ModList mods = ModList.get();
        if (mods.isLoaded("irons_spellbooks")) com.cybersicilian.exile_core.compat.irons.IronsSpellcraft.init();
        if (mods.isLoaded("ars_nouveau")) com.cybersicilian.exile_core.compat.ars.ArsSpellcraft.init();
    }

    private static Map<String, Integer> marksById(Mastery m) {
        Map<String, Integer> out = new HashMap<>();
        m.allMarks().forEach((s, n) -> out.put(s.id(), n));
        return out;
    }

    private static Mastery masteryOf(Map<String, Integer> marks, Optional<String> tradition) {
        EnumMap<School, Integer> m = new EnumMap<>(School.class);
        marks.forEach((id, n) -> School.byId(id).ifPresent(s -> m.put(s, n)));
        return Mastery.of(m, tradition.flatMap(School::byId));
    }
}
