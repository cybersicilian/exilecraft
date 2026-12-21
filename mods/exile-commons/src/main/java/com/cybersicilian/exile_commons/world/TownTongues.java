package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.names.Fluency;
import com.cybersicilian.exile.rules.names.Script;
import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile.rules.names.TownTongue;
import com.cybersicilian.exile.rules.regard.Regard;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.cue.TalkStages;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.tongue.Heard;
import com.cybersicilian.exile_core.tongue.Hearing;
import com.cybersicilian.exile_core.tongue.Tongues;
import com.cybersicilian.exile_core.tongue.client.TongueScripts;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Town NPCs' tongues by locale, dialects of common, foreign-born townsfolk, and hired interpreters (#2277; errand
 * detail gating from #2279). Registers at {@link TalkStages.Order#TONGUE} so every spoken line in a townsperson's
 * talk box passes through here while buttons, prices, names and places remain plain (docs/languages.md).
 */
public final class TownTongues {
    /** Talk button id for hiring a bilingual townsperson as an interpreter for the day. */
    public static final String INTERPRET = "interpret";
    /** Garnet-bead fee for an interpreter's help for the day; free for friendly or better regard. */
    public static final long INTERPRETER_FEE = 4L;

    /** Active hired interpreters: {@code playerUuid + "|" + townId} -> calendar day hired. */
    private static final Map<String, Long> INTERPRETERS = new ConcurrentHashMap<>();

    /** A whole number in a line; a decimal is left as it is. */
    private static final Pattern FIGURE = Pattern.compile("(?<![\\d.,])\\d{1,9}(?!\\d|[.,]\\d)");

    private TownTongues() {}

    public static void init() {
        TalkStages.register(TalkStages.Order.TONGUE, TownTongues::dress);
    }

    /**
     * The town's home tongue, chosen deterministically from the regional tongues by its region band on the globe and
     * saved on the town.
     */
    public static Optional<Tongue> homeTongue(ServerLevel level, SettlementData.Town town) {
        Settlement s = town.settlement;
        if (s.homeTongue == null || s.homeTongue.isEmpty() || Tongues.get(s.homeTongue).isEmpty()) {
            // Fathom Holds have their own tongue; leave the six surface regions unchanged.
            if (level.dimension().location().equals(ResourceLocation.fromNamespaceAndPath("exile_wilderness", "fathom"))
                    && Tongues.get("deepsong").isPresent()) {
                s.homeTongue = "deepsong";
                SettlementData.get(level.getServer()).setDirty();
                return Tongues.get(s.homeTongue);
            }
            List<String> ids = TownTongue.regional(Tongues.all().values());
            if (ids.isEmpty()) return Optional.empty();
            long seed = level.getServer().overworld().getSeed();
            s.homeTongue = TownTongue.pickLocale(seed, town.center.getX(), town.center.getZ(), ids);
            SettlementData.get(level.getServer()).setDirty();
        }
        return Tongues.get(s.homeTongue);
    }

    /** Share of {@code town}'s folk who also speak common (0.15 to 0.95), by distance from spawn and road/sea links. */
    public static double commonShare(ServerLevel level, SettlementData.Town town) {
        BlockPos origin = level.getSharedSpawnPos();
        double dist = Math.hypot(town.center.getX() - origin.getX(), town.center.getZ() - origin.getZ());
        int landLinks = 0;
        int seaLinks = 0;
        for (Transport.Link l : TownLinks.linksOf(SettlementData.get(level.getServer()), town.settlement.id)) {
            if (l.sea) seaLinks++;
            else landLinks++;
        }
        boolean seaSeparated = seaLinks > 0 && landLinks == 0;
        return TownTongue.commonShare(dist, landLinks, seaSeparated);
    }

    /** Populates a townsperson's birth tongue and common fluency if not yet recorded, and persists them. */
    public static void ensurePerson(ServerLevel level, SettlementData.Town town, Townsperson p) {
        boolean changed = false;
        Optional<Tongue> home = homeTongue(level, town);
        if ((p.birthTongue == null || p.birthTongue.isEmpty()) && home.isPresent()) {
            p.birthTongue = home.get().id();
            changed = true;
        }
        if (p.commonFluency < 0) {
            p.commonFluency = TownTongue.personCommonFluency(p.id, commonShare(level, town));
            changed = true;
        }
        if (changed) SettlementData.get(level.getServer()).setDirty();
    }

    /** The tongue a townsperson carries: their birth tongue (for foreign-born migrants/traders) else their town's home tongue. */
    public static Optional<Tongue> speakerTongue(ServerLevel level, SettlementData.Town town, Townsperson p) {
        ensurePerson(level, town, p);
        if (p.birthTongue != null && !p.birthTongue.isEmpty()) {
            Optional<Tongue> birth = Tongues.get(p.birthTongue);
            if (birth.isPresent()) return birth;
        }
        return homeTongue(level, town);
    }

    /** Whether {@code player} has hired a bilingual interpreter in {@code townId} today. */
    public static boolean hasInterpreter(ServerPlayer player, UUID townId) {
        if (townId == null) return false;
        Long day = INTERPRETERS.get(key(player, townId));
        return day != null && day == WorldCalendar.today(player.server);
    }

    /**
     * Effective comprehension (0 to 1) of {@code speaker} by {@code listener}, accounting for locale dialect mix,
     * foreign-born birth tongue, elder monolingualism, player study/Linguistics, and hired interpreters.
     */
    public static double comprehension(ServerPlayer listener, TownspersonEntity speaker) {
        ServerLevel level = listener.serverLevel();
        Optional<SettlementData.Town> town = speaker.talkTown(level);
        Optional<Townsperson> person = speaker.talkPerson(level);
        if (town.isEmpty() || person.isEmpty()) return 1.0;
        Optional<Tongue> tongue = speakerTongue(level, town.get(), person.get());
        if (tongue.isEmpty()) return 1.0;
        Townsperson p = person.get();
        boolean foreignBorn = isForeignBorn(town.get(), p);
        double mix = TownTongue.dialectMix(commonShare(level, town.get()));
        double known = Hearing.known(listener, tongue.get());
        return TownTongue.effectiveKnown(known, p.commonFluency, mix, foreignBorn,
                hasInterpreter(listener, town.get().settlement.id));
    }

    /** {@link TalkStages.Order#TONGUE} stage: dresses a townsperson's spoken line in their dialect or tongue. */
    public static Component dress(ServerPlayer listener, Entity speaker, Component line) {
        if (!(speaker instanceof TownspersonEntity e)) return line;
        ServerLevel level = listener.serverLevel();
        Optional<SettlementData.Town> town = e.talkTown(level);
        Optional<Townsperson> person = e.talkPerson(level);
        if (town.isEmpty() || person.isEmpty()) return line;
        Optional<Tongue> optTongue = speakerTongue(level, town.get(), person.get());
        if (optTongue.isEmpty()) return line;

        Tongue tongue = optTongue.get();
        Townsperson p = person.get();
        Heard heard = Hearing.speech(listener, tongue);
        double ownKnown = Hearing.known(listener, tongue);
        double listenerKnown = heard.plain() ? ownKnown : Math.max(ownKnown, heard.known());
        boolean foreignBorn = isForeignBorn(town.get(), p);
        double mix = TownTongue.dialectMix(commonShare(level, town.get()));
        boolean interp = hasInterpreter(listener, town.get().settlement.id);
        double effective = TownTongue.effectiveKnown(listenerKnown, p.commonFluency, mix, foreignBorn, interp);
        if (effective >= 0.999) return line;

        // A bilingual speaker talks common with a loanword of their tongue (none when the line already carries an oath
        // or aside in it); one who has no common talks their tongue, heard as much as the listener knows of it.
        boolean dialect = !TownTongue.speaksOwnTongue(listenerKnown, p.commonFluency, foreignBorn);
        List<Spoken> parts = spoken(line);
        int loanwords = parts.stream().anyMatch(Spoken::inTongue) ? 0 : 1;
        MutableComponent out = Component.empty();
        for (Spoken part : parts) {
            if (part.inTongue()) {
                out.append(Component.literal(part.text()).withStyle(part.style()));
                continue;
            }
            List<Tongue.Span> spans = dialect ? tongue.lace(part.text(), effective, heard.guess(), loanwords)
                    : tongue.hear(part.text(), effective, heard.guess());
            if (spans.stream().anyMatch(sp -> sp.sense() != Tongue.Sense.PLAIN)) loanwords = 0;
            out.append(render(tongue, spans, false, effective).withStyle(part.style()));
        }
        if (heard.named()) {
            out.append("\n").append(Component.translatable("exile_core.tongue.named", tongue.name()));
        }
        return out;
    }

    /** A stretch of a spoken line in one style; italic stretches are already in the speaker's tongue (a code-switch). */
    private record Spoken(String text, Style style) {
        boolean inTongue() {
            return style.isItalic();
        }
    }

    /** A line as the stretches it is drawn in, styles resolved, so a code-switch is not heard a second time. */
    private static List<Spoken> spoken(Component line) {
        List<Spoken> out = new ArrayList<>();
        line.visit((style, text) -> {
            if (!text.isEmpty()) out.add(new Spoken(text, style));
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    /** Whether errand detail from {@code townId} should be gated for {@code player} (not fluent and no interpreter). */
    public static boolean needsGating(ServerPlayer player, UUID townId) {
        if (townId == null || hasInterpreter(player, townId)) return false;
        Optional<SettlementData.Town> town = SettlementData.get(player.server).town(townId);
        if (town.isEmpty()) return false;
        Optional<Tongue> tongue = homeTongue(player.serverLevel(), town.get());
        return tongue.isPresent() && Hearing.known(player, tongue.get()) < Fluency.FLUENT;
    }

    /**
     * A notice-board line as written in {@code town}'s home tongue and script (when the tongue has one) for a player who
     * does not fluently read it and has no interpreter today (#2279). People's and places' names stay plain; counts are
     * in the people's own figures where they have them, until the reader knows {@link Tongue#FIGURES} of the tongue.
     */
    public static MutableComponent dressBoard(ServerPlayer player, SettlementData.Town town, MutableComponent line) {
        return unread(player, town).map(t -> {
            double known = Hearing.known(player, t);
            return render(t, t.hear(line.getString(), known, 0), true, known);
        }).orElse(line);
    }

    /** {@link #dressBoard} for the name of a thing, every word of it a word of the tongue. */
    public static MutableComponent dressTitle(ServerPlayer player, SettlementData.Town town, Component name) {
        return unread(player, town).map(t -> {
            double known = Hearing.known(player, t);
            return render(t, t.title(name.getString(), known), true, known);
        }).orElseGet(name::copy);
    }

    /** A count as a note on the board writes it: in the people's own figures until the reader knows them. */
    public static MutableComponent dressCount(ServerPlayer player, SettlementData.Town town, int n) {
        return dressBoard(player, town, Component.literal(String.valueOf(n)));
    }

    /** The town's tongue when this player has to read it as it stands: not fluent, and no interpreter today. */
    private static Optional<Tongue> unread(ServerPlayer player, SettlementData.Town town) {
        if (hasInterpreter(player, town.settlement.id)) return Optional.empty();
        return homeTongue(player.serverLevel(), town).filter(t -> Hearing.known(player, t) < Fluency.FLUENT);
    }

    /** Talk button offering to hire a bilingual townsperson as an interpreter for the day. */
    static Optional<Talk.Option> option(ServerPlayer player, TownspersonEntity e) {
        ServerLevel level = player.serverLevel();
        Optional<SettlementData.Town> town = e.talkTown(level);
        Optional<Townsperson> person = e.talkPerson(level);
        if (town.isEmpty() || person.isEmpty()) return Optional.empty();
        Townsperson p = person.get();
        ensurePerson(level, town.get(), p);
        if (!p.bilingual()) return Optional.empty();
        if (hasInterpreter(player, town.get().settlement.id)) return Optional.empty();
        Optional<Tongue> home = homeTongue(level, town.get());
        if (home.isEmpty() || Hearing.known(player, home.get()) >= Fluency.FLUENT) return Optional.empty();
        long fee = fee(player, p);
        Component label = Component.translatable("exile_commons.talk.interpret");
        return Optional.of(fee > 0 ? new Talk.Option(INTERPRET, label, Purse.asCoins(fee)) : new Talk.Option(INTERPRET, label));
    }

    /** Handles pressing the interpreter talk button: takes the daily fee (or free for friends) and activates interpreting. */
    static Component hire(ServerPlayer player, TownspersonEntity e) {
        ServerLevel level = player.serverLevel();
        Optional<SettlementData.Town> town = e.talkTown(level);
        Optional<Townsperson> person = e.talkPerson(level);
        if (town.isEmpty() || person.isEmpty()) return Component.translatable("exile_commons.talk.interpreting");
        Townsperson p = person.get();
        ensurePerson(level, town.get(), p);
        long fee = fee(player, p);
        if (fee > 0 && !Purse.pay(player, fee)) {
            return Component.translatable("exile_commons.talk.interpret_no_coin");
        }
        INTERPRETERS.put(key(player, town.get().settlement.id), WorldCalendar.today(player.server));
        return Component.translatable("exile_commons.talk.interpreting");
    }

    /** Clears an active interpreter record for a player/town (used by tests). */
    static void clearInterpreter(ServerPlayer player, UUID townId) {
        INTERPRETERS.remove(key(player, townId));
    }

    private static long fee(ServerPlayer player, Townsperson p) {
        return p.relationship(Characters.id(player)) >= Regard.Level.FRIENDLY.from ? 0L : INTERPRETER_FEE;
    }

    private static boolean isForeignBorn(SettlementData.Town town, Townsperson p) {
        return p.birthTongue != null && !p.birthTongue.isEmpty()
                && !p.birthTongue.equals(town.settlement.homeTongue);
    }

    private static String key(ServerPlayer player, UUID townId) {
        return player.getUUID() + "|" + townId;
    }

    private static MutableComponent render(Tongue tongue, List<Tongue.Span> line, boolean written, double known) {
        Script script = written ? TongueScripts.of(tongue).orElse(null) : null;
        Script numerals = written && known < Tongue.FIGURES ? TongueScripts.numerals(tongue).orElse(null) : null;
        MutableComponent out = Component.empty();
        for (Tongue.Span s : line) {
            switch (s.sense()) {
                case PLAIN -> figures(out, s.text(), numerals, false);
                case GUESS -> out.append(Component.literal(s.text().stripTrailing() + "?"
                        + " ".repeat(s.text().length() - s.text().stripTrailing().length()))
                        .withStyle(ChatFormatting.ITALIC));
                case FOREIGN -> {
                    if (script == null) figures(out, s.text(), numerals, true);
                    else out.append(inScript(script.spell(s.text()), script));
                }
            }
        }
        return out;
    }

    /** Adds {@code text} in our letters, its figures in {@code numerals} when there are any. */
    private static void figures(MutableComponent out, String text, @Nullable Script numerals, boolean italic) {
        Matcher m = FIGURE.matcher(text);
        int at = 0;
        while (numerals != null && m.find()) {
            letters(out, text.substring(at, m.start()), italic);
            out.append(inScript(numerals.figure(Long.parseLong(m.group())), numerals));
            at = m.end();
        }
        letters(out, text.substring(at), italic);
    }

    private static void letters(MutableComponent out, String text, boolean italic) {
        if (!text.isEmpty()) out.append(italic ? Component.literal(text).withStyle(ChatFormatting.ITALIC) : Component.literal(text));
    }

    private static Component inScript(String spelled, Script script) {
        return Component.literal(spelled).withStyle(st -> st.withFont(ResourceLocation.parse(script.lineFont())));
    }
}
