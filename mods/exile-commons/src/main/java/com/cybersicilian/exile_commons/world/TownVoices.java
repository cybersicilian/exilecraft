package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.names.Fluency;
import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile.rules.names.TownVoice;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.TalkStages;
import com.cybersicilian.exile_core.tongue.Hearing;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Per-townsperson voice and register stages (#2278): registers at {@link TalkStages.Order#VOICE} and
 * {@link TalkStages.Order#REGISTER} so every townsperson frames what they say with their own temperament opener,
 * people-specific pet idiom, home-tongue code-switching (oaths, endearments, asides), and regard-shifted register
 * address &amp; sign-off, while keeping the core matter untouched and plain once understood.
 */
public final class TownVoices {
    /** Lines longer than this carry detailed information (happiness, shortages); keep framing tight. */
    private static final int COMPACT_THRESHOLD = 120;

    private TownVoices() {}

    public static void init() {
        TalkStages.register(TalkStages.Order.VOICE, TownVoices::applyVoice);
        TalkStages.register(TalkStages.Order.REGISTER, TownVoices::applyRegister);
    }

    /** Returns {@code p}'s persistent voice, drawing and saving it from their seed if not yet stored. */
    public static TownVoice.Voice voiceOf(ServerLevel level, Townsperson p) {
        Optional<TownVoice.Voice> parsed = TownVoice.Voice.parse(p.voice);
        if (parsed.isPresent()) return parsed.get();
        TownVoice.Voice created = TownVoice.forPerson(p.id, p.profession);
        p.voice = created.serialize();
        SettlementData.get(level.getServer()).setDirty();
        return created;
    }

    /**
     * {@link TalkStages.Order#VOICE} stage: frames the matter with the speaker's temperament opener, optional
     * home-tongue code-switch, and people-specific pet idiom without modifying the matter itself.
     */
    public static Component applyVoice(ServerPlayer listener, Entity speaker, Component line) {
        if (!(speaker instanceof TownspersonEntity e)) return line;
        ServerLevel level = listener.serverLevel();
        Optional<SettlementData.Town> town = e.talkTown(level);
        Optional<Townsperson> person = e.talkPerson(level);
        if (town.isEmpty() || person.isEmpty()) return line;

        Townsperson p = person.get();
        TownTongues.ensurePerson(level, town.get(), p);
        TownVoice.Voice voice = voiceOf(level, p);
        Optional<Tongue> tongue = TownTongues.speakerTongue(level, town.get(), p);

        UUID who = Characters.id(listener);
        int regard = p.relationship(who);
        boolean sameHomeTongue = tongue.map(t -> Hearing.born(listener, t)
                || Hearing.known(listener, t) >= Fluency.FLUENT).orElse(false);

        MutableComponent out = Component.empty();
        // 1. Temperament opener.
        out.append(Component.translatable("exile_commons.voice.opener."
                + voice.temperament().key() + "." + voice.openerIndex())).append(" ");

        // 2. Bilingual code-switch (oath, endearment, or aside in their home/birth tongue).
        Optional<TownVoice.SwitchKind> sw = TownVoice.codeSwitchKind(
                voice, p.needs.mood(), regard, p.bilingual(), sameHomeTongue);
        if (sw.isPresent() && tongue.isPresent()) {
            String nativePhrase = TownVoice.codeSwitchPhrase(tongue.get(), sw.get(), voice.switchIndex());
            out.append(Component.translatable("exile_commons.voice.switch." + sw.get().key(), nativePhrase)
                    .withStyle(ChatFormatting.ITALIC)).append(" ");
        }

        // 3. The core matter, untouched so what they want, sell, or warn of stays plain once understood.
        out.append(line);

        // 4. People-specific pet idiom on short lines & greetings.
        if (line.getString().length() <= COMPACT_THRESHOLD && TownVoice.includeIdiom(voice)) {
            String group = TownVoice.idiomGroup(tongue.map(Tongue::id).orElse(""));
            out.append(" ").append(Component.translatable(
                    "exile_commons.voice.idiom." + group + "." + voice.idiomIndex()));
        }
        return out;
    }

    /**
     * {@link TalkStages.Order#REGISTER} stage: adds register-appropriate address and optional sign-off shifted by
     * the speaker's regard for the listener.
     */
    public static Component applyRegister(ServerPlayer listener, Entity speaker, Component line) {
        if (!(speaker instanceof TownspersonEntity e)) return line;
        ServerLevel level = listener.serverLevel();
        Optional<Townsperson> person = e.talkPerson(level);
        if (person.isEmpty()) return line;

        Townsperson p = person.get();
        TownVoice.Voice voice = voiceOf(level, p);
        UUID who = Characters.id(listener);
        boolean stranger = !p.relationships.containsKey(who);
        int regard = p.relationship(who);
        TownVoice.Register reg = TownVoice.effectiveRegister(voice.baseRegister(), regard, stranger);

        MutableComponent out = Component.translatable(
                "exile_commons.voice.address." + reg.key() + "." + voice.addressIndex())
                .append(" ")
                .append(line);
        if (line.getString().length() <= COMPACT_THRESHOLD && TownVoice.includeSignOff(voice, reg)) {
            out.append(" ").append(Component.translatable(
                    "exile_commons.voice.signoff." + reg.key() + "." + voice.signOffIndex()));
        }
        return out;
    }
}
