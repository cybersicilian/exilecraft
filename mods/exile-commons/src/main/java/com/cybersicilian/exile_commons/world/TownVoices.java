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
 * Per-townsperson voice (#2278): registers at {@link TalkStages.Order#VOICE} so every townsperson frames what they say
 * in their own way: a temperament opener, an address in the register their regard for you puts them in, an oath,
 * endearment or aside in their home tongue, a people's pet idiom or a sign-off. A line gets at most one of these
 * ({@link TownVoice#frame}, 2026-12-19): stacked, they read as five greetings in a row. The matter itself is never
 * touched, so what they want, sell or warn of stays plain once understood.
 */
public final class TownVoices {
    private TownVoices() {}

    public static void init() {
        TalkStages.register(TalkStages.Order.VOICE, TownVoices::applyVoice);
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
     * {@link TalkStages.Order#VOICE} stage: the matter with the one piece of the speaker's voice that frames it, before
     * or after it, or the matter alone.
     */
    public static Component applyVoice(ServerPlayer listener, Entity speaker, Component line) {
        if (!(speaker instanceof TownspersonEntity e)) return line;
        // A salutation belongs at the door. Let a follow-up pick up exactly where the question left off.
        if (com.cybersicilian.exile_core.cue.Talk.replying(listener, speaker)) return line;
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
        TownVoice.Register reg = TownVoice.effectiveRegister(voice.baseRegister(), regard,
                !p.relationships.containsKey(who));
        boolean sameHomeTongue = tongue.map(t -> Hearing.born(listener, t)
                || Hearing.known(listener, t) >= Fluency.FLUENT).orElse(false);
        Optional<TownVoice.SwitchKind> sw = tongue.isPresent()
                ? TownVoice.codeSwitchKind(voice, p.needs.mood(), regard, p.bilingual(), sameHomeTongue)
                : Optional.empty();

        TownVoice.Piece piece = TownVoice.frame(voice, reg, sw, line.getString());
        Component framing = switch (piece) {
            case NONE -> null;
            case ADDRESS -> Component.translatable("exile_commons.voice.address." + reg.key() + "." + voice.addressIndex());
            case OPENER -> Component.translatable("exile_commons.voice.opener."
                    + voice.temperament().key() + "." + voice.openerIndex());
            case SWITCH -> Component.translatable("exile_commons.voice.switch." + sw.get().key(),
                    Component.literal(TownVoice.codeSwitchPhrase(tongue.get(), sw.get(), voice.switchIndex()))
                            .withStyle(ChatFormatting.ITALIC));
            case IDIOM -> Component.translatable("exile_commons.voice.idiom."
                    + TownVoice.idiomGroup(tongue.map(Tongue::id).orElse("")) + "." + voice.idiomIndex());
            case SIGNOFF -> Component.translatable("exile_commons.voice.signoff." + reg.key() + "." + voice.signOffIndex());
        };
        if (framing == null) return line;
        MutableComponent out = Component.empty();
        return piece.leads(sw) ? out.append(framing).append(" ").append(line) : out.append(line).append(" ").append(framing);
    }
}
