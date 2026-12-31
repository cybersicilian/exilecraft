package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile.rules.spellcraft.Casting;
import com.cybersicilian.exile.rules.spellcraft.Mastery;
import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile.rules.spellcraft.SpellTags;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Spellcraft in Exile Core (docs/progression/spellcraft.md, #528): the one bar and school power through
 * {@link SpellBody}, stains and their reactions, concentration, dual-casting, fallen stars, school marks, circles
 * ({@link CircleGate}) and the deck runtime ({@code spellcraft/deck}). The rules
 * are {@code com.cybersicilian.exile.rules.spellcraft}; this package carries them out in the world, and
 * {@code compat/irons}, {@code compat/ars} and {@code compat/vitae} feed it each mod's casts, damage and sustained
 * spells, behind loaded-mod guards. {@link #init} is the one line ExileCore calls.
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

    private static volatile SpellBody body = SpellBody.NONE;

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        StainEffects.EFFECTS.register(modBus);
        FallenStars.init(modBus);
        com.cybersicilian.exile_core.spellcraft.deck.DeckItems.init(modBus);
        com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime.init();
        com.cybersicilian.exile_core.spellcraft.deck.Sentries.init(modBus);   // sentries play a deck (#3398)
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> { e.addListener(GlyphSchools.INSTANCE); e.addListener(StainReactions.INSTANCE); });
        NeoForge.EVENT_BUS.addListener(SchoolCommands::register);
        StainTicks.init();
        StainReaders.init();
        Concentrating.init();
        ManaOverflow.init();
        Scan.init(modBus);   // a lens reads what a block is made of (#2507); the Focus lens is the first (#3344)
        Seeps.init(modBus);   // Starfall craters give Liquid Resonance to a pump (#2507)
        ModList mods = ModList.get();
        if (mods.isLoaded("irons_spellbooks")) {
            com.cybersicilian.exile_core.compat.irons.IronsSpellcraft.init();
            com.cybersicilian.exile_core.compat.irons.IronsTomes.register(modBus);   // tomes hold cards as pages (#735)
        }
        if (mods.isLoaded("ars_nouveau")) {
            com.cybersicilian.exile_core.compat.ars.ArsSpellcraft.init();
            com.cybersicilian.exile_core.compat.ars.Spellforge.init(modBus);
            com.cybersicilian.exile_core.compat.ars.runes.Runes.init(modBus);
        }
        if (mods.isLoaded("neovitae")) com.cybersicilian.exile_core.compat.vitae.SigilConcentration.init();
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            com.cybersicilian.exile_core.spellcraft.client.ComponentTooltip.init();
            com.cybersicilian.exile_core.spellcraft.client.LogicCardFace.init(modBus);
        }
    }

    /** The caster's body: Iron's when it is loaded, else {@link SpellBody#NONE}. */
    public static SpellBody body() { return body; }

    /** Installs the body (compat/irons does, at load), with overflow kept past its bar ({@link ManaOverflow}). */
    public static void body(SpellBody b) { body = b == SpellBody.NONE || b instanceof ManaOverflow ? b : new ManaOverflow(b); }

    /** Banks a cast's marks: one in each school its words belong to (a two-school spell banks in both). */
    public static void mark(Player p, Collection<School> schools) {
        if (p instanceof ServerPlayer player && !schools.isEmpty())
            mark(player, new SpellTags(Set.copyOf(schools), "utility"));
    }

    static void mark(ServerPlayer p, SpellTags tags) {
        Mastery m = p.getData(MASTERY);
        for (School s : tags.schools()) m = m.add(s, 1);
        p.setData(MASTERY, m);
        SchoolSkills.activate(p, tags);
    }

    /**
     * Dual-cast (Skyrim; {@link Casting#dual}): a cast whose words are all one school, made with a focus of that school
     * in the off hand. Empty when it isn't one.
     */
    public static Optional<Casting.Dual> dual(LivingEntity caster, Set<School> words) {
        return Casting.dual(words, body.focusSchools(caster.getOffhandItem()));
    }

    /**
     * Which of a spell's schools it is cast in for scaling and stains, when its words span several: the one the caster
     * is strongest in (ties go to the first in {@link School} order). Empty for a spell with no school's words.
     */
    public static Optional<School> strongest(LivingEntity caster, Set<School> schools) {
        School best = null;
        double power = Double.NEGATIVE_INFINITY;
        for (School s : School.values()) {
            if (!schools.contains(s)) continue;
            double p = body.power(caster, s);
            if (p > power) {
                best = s;
                power = p;
            }
        }
        return Optional.ofNullable(best);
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
