package com.cybersicilian.exile.rules.names;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TownVoiceTest {

    private static Tongue stubTongue(String id, String onset, String vowel, String coda) {
        Phonetic p = new Phonetic(Weighted.uniform(List.of(onset)), Weighted.uniform(List.of(vowel)), Weighted.uniform(List.of(coda)),
                Weighted.uniform(List.of()), Weighted.uniform(List.of(1, 2)), 1, 0.5, 0.5);
        return new Tongue(id, id, "", p, Spelling.PLAIN, List.of(), Set.of(), Set.of(), Set.of(), List.of(), "", "");
    }

    @Test
    void voiceIsDeterministicAndRoundTripsSerialization() {
        UUID id = UUID.fromString("00000000-0000-4000-8000-000000000101");
        TownVoice.Voice a = TownVoice.forPerson(id, "blacksmith");
        TownVoice.Voice b = TownVoice.forPerson(id, "blacksmith");
        assertEquals(a, b);
        assertEquals(Optional.of(a), TownVoice.Voice.parse(a.serialize()));
        assertTrue(TownVoice.Voice.parse("").isEmpty());
        assertTrue(TownVoice.Voice.parse("bad|data").isEmpty());
    }

    @Test
    void twentyTownsfolkAcrossTwoTownsFrameTheSameLineInManyWaysWithOnePieceEach() {
        Tongue north = stubTongue("urun", "k", "a", "r");
        Tongue coast = stubTongue("tide", "m", "e", "l");
        String[] jobs = {"farmer", "blacksmith", "scribe", "baker", "carpenter",
                "miller", "weaver", "guard", "merchant", "tanner"};
        String matter = "The mill needs grain before dusk.";
        Set<String> greetings = new HashSet<>();
        Set<TownVoice.Piece> pieces = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            UUID id = new UUID(0x22780000L + i * 7919L, 0xABCD0000L + i * 104729L);
            Tongue home = i < 10 ? north : coast;
            TownVoice.Voice v = TownVoice.forPerson(id, jobs[i % jobs.length]);
            TownVoice.Register reg = TownVoice.effectiveRegister(v.baseRegister(), 10, false);
            Optional<TownVoice.SwitchKind> sw = TownVoice.codeSwitchKind(v, 60.0, 10, true, i % 3 == 0);
            TownVoice.Piece piece = TownVoice.frame(v, reg, sw, matter);
            pieces.add(piece);
            String framing = switch (piece) {
                case NONE -> "";
                case ADDRESS -> reg.key() + ":" + v.addressIndex();
                case OPENER -> v.temperament().key() + ":" + v.openerIndex();
                case SWITCH -> sw.get().key() + ":" + TownVoice.codeSwitchPhrase(home, sw.get(), v.switchIndex());
                case IDIOM -> TownVoice.idiomGroup(home.id()) + ":" + v.idiomIndex();
                case SIGNOFF -> reg.key() + ":" + v.signOffIndex();
            };
            greetings.add(piece.leads(sw) ? framing + "|" + matter : matter + "|" + framing);
        }
        assertTrue(greetings.size() >= 14, "20 townsfolk should still sound different: " + greetings.size());
        assertTrue(pieces.size() >= 4, "the frame varies between pieces: " + pieces);
    }

    @Test
    void aLongLineIsNeverFramedAndAnAngryOathAlwaysIs() {
        TownVoice.Voice v = new TownVoice.Voice(
                TownVoice.Temperament.WARM, TownVoice.Register.PLAIN, TownVoice.Talkativeness.CHATTY, 1, 2, 0, 0, 0);
        assertEquals(TownVoice.Piece.NONE, TownVoice.frame(v, TownVoice.Register.PLAIN,
                Optional.of(TownVoice.SwitchKind.OATH), "x".repeat(TownVoice.COMPACT + 1)));
        assertEquals(TownVoice.Piece.SWITCH, TownVoice.frame(v, TownVoice.Register.PLAIN,
                Optional.of(TownVoice.SwitchKind.OATH), "Out of my shop."));
        assertTrue(TownVoice.Piece.SWITCH.leads(Optional.of(TownVoice.SwitchKind.OATH)));
        assertFalse(TownVoice.Piece.SWITCH.leads(Optional.of(TownVoice.SwitchKind.ASIDE)), "an aside follows the line");
        assertEquals(TownVoice.Piece.ADDRESS, TownVoice.frame(v, TownVoice.Register.FAMILIAR, Optional.empty(), "Hello."),
                "regard that changed how they speak to you shows in the address");
    }

    @Test
    void registerShiftsWithRegardAndCodeSwitchingRespondsToMoodAndKinship() {
        assertEquals(TownVoice.Register.CURT, TownVoice.effectiveRegister(TownVoice.Register.PLAIN, -60, false));
        assertEquals(TownVoice.Register.FAMILIAR, TownVoice.effectiveRegister(TownVoice.Register.PLAIN, 70, false));
        assertEquals(TownVoice.Register.PLAIN, TownVoice.effectiveRegister(TownVoice.Register.FAMILIAR, 0, true));

        TownVoice.Voice v = new TownVoice.Voice(
                TownVoice.Temperament.WARM, TownVoice.Register.PLAIN, TownVoice.Talkativeness.STEADY, 1, 2, 0, 0, 0);
        assertEquals(Optional.of(TownVoice.SwitchKind.OATH), TownVoice.codeSwitchKind(v, 20.0, 0, true, false));
        assertEquals(Optional.of(TownVoice.SwitchKind.ENDEARMENT), TownVoice.codeSwitchKind(v, 70.0, 30, true, false));
        assertEquals(Optional.of(TownVoice.SwitchKind.ENDEARMENT), TownVoice.codeSwitchKind(v, 70.0, 0, true, true));
        assertTrue(TownVoice.codeSwitchKind(v, 20.0, -80, false, false).isEmpty(),
                "monolinguals do not code-switch into common");
    }

    @Test
    void codeSwitchPhrasesDifferAcrossPeoples() {
        Tongue north = stubTongue("urun", "kr", "o", "th");
        Tongue south = stubTongue("tide", "l", "a", "n");
        String a = TownVoice.codeSwitchPhrase(north, TownVoice.SwitchKind.OATH, 2);
        String b = TownVoice.codeSwitchPhrase(south, TownVoice.SwitchKind.OATH, 2);
        assertNotEquals(a, b);
        assertTrue(Character.isUpperCase(a.charAt(0)));
        assertNotEquals(TownVoice.idiomGroup("urun"), TownVoice.idiomGroup("tide"));
    }
}
