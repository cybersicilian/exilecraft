package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Feats;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.character.DialogueTags;
import com.cybersicilian.exile.rules.character.Flaw;
import com.cybersicilian.exile.rules.character.Origin;
import com.cybersicilian.exile.rules.character.Species;
import com.cybersicilian.exile.rules.character.TagGate;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.SkillTable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/**
 * A character's dialogue tags (docs/characters.md § Dialogue tags): the handful of words its species, background,
 * background group, boons and flaws give it, for conversations to key replies and lines off, as Baldur's Gate 3 keys
 * them off race and class. Server side; read fresh each time, so buying a flaw off or a boon woken later shows at once.
 *
 * <p>A conversation writes its test as a {@link TagGate} line ({@code "mage|zealot !notorious"}). Dialogue trees and
 * other fact-driven talk ask {@link #fact} with {@code tag:<gate>}, and label a reply a tag opened with {@link #label}:
 * {@code [Mage] Ask about the wards}.
 */
public final class CharacterTags {
    /** The prefix of a fact that tests tags: {@code tag:mage}, {@code tag:mage|zealot}. */
    public static final String FACT = "tag:";
    private static final Map<String, TagGate> GATES = new ConcurrentHashMap<>();

    private CharacterTags() {}

    /** The tags the player's character carries, in the table's order; none before the character is made. */
    public static Set<String> of(ServerPlayer p) { return given(p).keySet(); }

    /** {@link #of}, each tag with the pick that gave it. */
    public static Map<String, DialogueTags.Given> given(ServerPlayer p) {
        if (!Characters.created(p)) return Map.of();
        CharacterData d = p.getData(Characters.DATA);
        Background bg = background(p);
        Progress progress = ExileXp.of(p).progress();
        List<String> flaws = new ArrayList<>(d.flaws());
        if (bg != null && !progress.flawBoughtOff()) flaws.add(d.classFlaw(bg));
        List<String> boons = new ArrayList<>(progress.boons());
        boons.addAll(progress.feats());
        return CharacterTable.dialogueTags().given(new DialogueTags.Who(d.species(), bg == null ? "" : bg.id(),
                bg == null ? "" : bg.group().id(), d.origin(), boons, flaws));
    }

    /**
     * A tag as a sheet shows it (#2116): its name, the name of the pick that gave it, and that pick's picture (a GUI
     * sprite under exile_core; a species' is its verb's, a class group's the background's).
     */
    public record Shown(String id, String name, String from, String icon) {}

    /** The tags the player's character carries as the Ledger's Self page shows them, in the table's order. */
    public static List<Shown> shown(ServerPlayer p) {
        Background bg = background(p);
        List<Shown> out = new ArrayList<>();
        given(p).forEach((tag, g) -> {
            DialogueTags.Tag t = CharacterTable.dialogueTags().all().get(tag);
            String id = g.id(), name = t == null ? tag : t.name();
            out.add(switch (g.source()) {
                case SPECIES -> new Shown(tag, name, Optional.ofNullable(CharacterTable.species().get(id)).map(Species::name).orElse(id),
                        "species/" + id + "/verb");
                case GROUP, BACKGROUND -> new Shown(tag, name, bg == null ? id : bg.name(), bg == null ? "" : "background/" + bg.id());
                case ORIGIN -> new Shown(tag, name, Optional.ofNullable(CharacterTable.origins().get(id)).map(Origin::name).orElse(id),
                        "origin/" + id);
                case BOON -> new Shown(tag, name, Optional.ofNullable(SkillTable.feats().get(id)).map(Feats.Feat::name).orElse(id),
                        "perk/" + id);
                case FLAW -> new Shown(tag, name, Optional.ofNullable(CharacterTable.flaws().get(id)).map(Flaw::name).orElse(id),
                        "flaw/" + id);
            });
        });
        return List.copyOf(out);
    }

    private static Background background(ServerPlayer p) {
        Progress progress = ExileXp.of(p).progress();
        return progress.background() == null ? null : SkillTable.backgrounds().get(progress.background());
    }

    /** Whether the player carries {@code tag}. */
    public static boolean has(ServerPlayer p, String tag) { return of(p).contains(tag); }

    /** Whether the player's tags pass {@code gate}, a {@link TagGate} line; a malformed line never passes (and is logged once). */
    public static boolean test(ServerPlayer p, String gate) { return gate(gate).test(of(p)); }

    /**
     * A fact named in talk: {@code tag:<gate>} is answered from the player's tags; empty for any other fact, which is
     * the speaker's to answer.
     */
    public static Optional<Boolean> fact(ServerPlayer p, String name) {
        return name.startsWith(FACT) ? Optional.of(test(p, name.substring(FACT.length()))) : Optional.empty();
    }

    /** {@code text} with the tag that opened it in front, {@code [Mage] text}; just {@code text} when no tag did. */
    public static Component label(ServerPlayer p, String gate, Component text) {
        return gate(gate).shown(of(p)).map(t -> tagged(t, text)).orElse(text);
    }

    /** {@link #label} for a reply gated by facts: the first {@code tag:} fact among {@code facts} names the tag. */
    public static Component labelByFacts(ServerPlayer p, Collection<String> facts, Component text) {
        for (String f : facts) if (f.startsWith(FACT)) return label(p, f.substring(FACT.length()), text);
        return text;
    }

    /** A tag's name as a reply shows it: {@code [Mage]}. */
    public static Component name(String tag) {
        DialogueTags.Tag t = CharacterTable.dialogueTags().all().get(tag);
        return Component.literal("[" + (t == null ? tag : t.name()) + "]").withStyle(ChatFormatting.GOLD);
    }

    private static Component tagged(String tag, Component text) {
        MutableComponent out = Component.empty().append(name(tag)).append(" ");
        return out.append(text);
    }

    private static TagGate gate(String line) {
        String key = line == null ? "" : line.trim();
        TagGate known = GATES.get(key);
        if (known != null) return known;
        try {
            TagGate g = TagGate.parse(key);
            GATES.put(key, g);
            return g;
        } catch (IllegalArgumentException ex) {
            ExileCore.LOGGER.error("Bad dialogue tag test \"{}\": {}", key, ex.getMessage());
            GATES.put(key, NEVER);
            return NEVER;
        }
    }

    /** What a malformed line is read as, so it never passes and is logged once: a term no tag can meet. */
    private static final TagGate NEVER = new TagGate(List.of(Set.of()), Set.of());
}
