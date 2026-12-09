package com.cybersicilian.exile_core.tongue;

import static com.cybersicilian.exile_core.api.MockPlayers.check;
import static com.cybersicilian.exile_core.api.MockPlayers.join;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.names.Fluency;
import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.lore.LoreBooks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Linguistics' unlocks, perks and bonuses (docs/languages.md), each acting: First Words, Educated Guess, Fluent Reader and
 * Polyglot by level; the ear and study bonuses; Good Ear, Interpreter, Marginalia, Cognates and Fair Speech. The piglin
 * brutes' Cinderspeech stands for any spoken tongue, the Order's Cant (and its kin Vigil) for a written one.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LinguisticsPerksGameTest {
    private LinguisticsPerksGameTest() {}

    /** A lore book written in the Order's Cant. */
    private static final String CANT_BOOK = ExileCore.MODID + ":workshop_stoppage";
    /** Below this a share of a tongue counts as nothing: the commonest words are a fifth of it (Tongue.COMMON). */
    private static final double FIRST_WORDS = 0.19;

    private static ServerPlayer train(ServerPlayer p, BlockPos at, int level, String... perks) {
        String[] ids = new String[perks.length];
        for (int i = 0; i < perks.length; i++) ids[i] = Hearing.SKILL + "." + perks[i];
        return MockPlayers.trained(p, at, Skill.require(Hearing.SKILL), level, ids);
    }

    private static Tongue tongue(String id) { return Tongues.get(id).orElseThrow(() -> new IllegalStateException("no tongue " + id)); }

    private static double points(ServerPlayer p, String tongue) { return p.getData(Hearing.STUDY).points(tongue); }

    @GameTest(template = "empty")
    public static void theLevelOpensATongue(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        ServerPlayer novice = join(helper, "ling_novice"), first = join(helper, "ling_first"), guess = join(helper, "ling_guess"),
                reader = join(helper, "ling_reader"), polyglot = join(helper, "ling_polyglot");
        check(helper, List.of(novice, first, guess, reader, polyglot), () -> {
            Tongue cinder = tongue("cinder");
            train(novice, at, 1);
            train(first, at, Fluency.FIRST_WORDS_AT);
            train(guess, at, Fluency.GUESS_AT);
            train(reader, at, Fluency.READER_AT);
            train(polyglot, at, Fluency.POLYGLOT_AT);
            if (Hearing.known(novice, cinder) > 0) return "a novice knows Cinderspeech unstudied";
            if (Hearing.known(first, cinder) < FIRST_WORDS) return "First Words gave " + Hearing.known(first, cinder);
            if (Hearing.known(polyglot, cinder) < 1) return "a Polyglot with half a tongue by ear doesn't know it all";
            PiglinBrute brute = helper.spawnWithNoFreeWill(EntityType.PIGLIN_BRUTE, new BlockPos(1, 2, 1));
            if (Hearing.speech(novice, brute).guess() > 0) return "a novice guesses";
            if (Hearing.speech(guess, brute).guess() <= 0) return "Educated Guess makes no guesses";
            novice.getData(Hearing.STUDY).add("cant", Fluency.FULL * 0.8);
            reader.getData(Hearing.STUDY).add("cant", Fluency.FULL * 0.8);
            if (Hearing.page(novice, "cant", "test:reader").known() >= 1) return "a novice reads four fifths of a tongue whole";
            return Hearing.page(reader, "cant", "test:reader").known() >= 1 ? null : "Fluent Reader didn't read it whole";
        });
    }

    @GameTest(template = "empty")
    public static void theStudyBonusTeachesMoreALine(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        ServerPlayer novice = join(helper, "ling_study_novice"), scholar = join(helper, "ling_study_scholar");
        check(helper, List.of(novice, scholar), () -> {
            train(novice, at, 1);
            train(scholar, at, 50);
            PiglinBrute brute = helper.spawnWithNoFreeWill(EntityType.PIGLIN_BRUTE, new BlockPos(1, 2, 1));
            Hearing.speech(novice, brute);
            Hearing.speech(scholar, brute);
            double plain = points(novice, "cinder"), more = points(scholar, "cinder");
            if (plain <= 0) return "a line overheard taught a novice nothing";
            return more > plain ? null : "the study bonus taught no more: " + more + " against " + plain;
        });
    }

    @GameTest(template = "empty")
    public static void goodEarNamesTheTongue(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        ServerPlayer plain = join(helper, "ling_ear_plain"), ear = join(helper, "ling_ear_good");
        check(helper, List.of(plain, ear), () -> {
            train(plain, at, 1);
            train(ear, at, 1, "good_ear");
            PiglinBrute brute = helper.spawnWithNoFreeWill(EntityType.PIGLIN_BRUTE, new BlockPos(1, 2, 1));
            if (Hearing.speech(plain, brute).named()) return "the tongue was named without Good Ear";
            return Hearing.speech(ear, brute).named() ? null : "Good Ear didn't name the tongue";
        });
    }

    @GameTest(template = "empty")
    public static void anInterpreterHelpsThoseNear(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        ServerPlayer listener = join(helper, "ling_listener"), interpreter = join(helper, "ling_interpreter"),
                far = join(helper, "ling_far");
        check(helper, List.of(listener, interpreter, far), () -> {
            train(listener, at, 1);
            train(interpreter, at.offset(3, 0, 0), 1, "interpreter");
            train(far, at.offset(30, 0, 0), 1);
            interpreter.getData(Hearing.STUDY).add("cinder", Fluency.FULL);
            PiglinBrute brute = helper.spawnWithNoFreeWill(EntityType.PIGLIN_BRUTE, new BlockPos(1, 2, 1));
            if (!Hearing.speech(listener, brute).plain()) return "a listener beside an Interpreter didn't understand";
            return Hearing.speech(far, brute).plain() ? "a listener 30 blocks off understood through the Interpreter" : null;
        });
    }

    @GameTest(template = "empty")
    public static void marginaliaTeachesThriceFromAPage(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        ServerPlayer plain = join(helper, "ling_page_plain"), margins = join(helper, "ling_page_margins");
        check(helper, List.of(plain, margins), () -> {
            train(plain, at, 1);
            train(margins, at.offset(30, 0, 0), 1, "marginalia");
            LoreBooks.read(plain, CANT_BOOK);
            LoreBooks.read(margins, CANT_BOOK);
            double once = points(plain, "cant"), thrice = points(margins, "cant");
            if (once <= 0) return "a page taught nothing";
            return Math.abs(thrice - 3 * once) < 1e-6 ? null : "Marginalia taught " + thrice + " against " + once;
        });
    }

    @GameTest(template = "empty")
    public static void cognatesTeachTheKin(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        ServerPlayer plain = join(helper, "ling_kin_plain"), cognates = join(helper, "ling_kin_cognates");
        check(helper, List.of(plain, cognates), () -> {
            Tongue cant = tongue("cant");
            if (!cant.kin().contains("starwatch")) return "the Order's Cant is no longer kin to Vigil: " + cant.kin();
            train(plain, at, 1);
            train(cognates, at, 1, "cognates");
            plain.getData(Hearing.STUDY).add("starwatch", Fluency.FULL);
            cognates.getData(Hearing.STUDY).add("starwatch", Fluency.FULL);
            if (Hearing.known(plain, cant) > 0) return "Vigil taught the Cant without Cognates";
            double kin = Hearing.known(cognates, cant);
            return kin >= 0.49 && kin < 1 ? null : "Cognates gave " + kin + " of the Cant, not half";
        });
    }

    @GameTest(template = "empty")
    public static void fairSpeechNeedsTheTongueAndThePerk(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        ServerPlayer fluent = join(helper, "ling_fair_fluent"), fair = join(helper, "ling_fair_perk"), halting = join(helper, "ling_fair_halting");
        check(helper, List.of(fluent, fair, halting), () -> {
            String people = tongue("cinder").people();
            train(fluent, at, 1);
            train(fair, at, 1, "fair_speech");
            train(halting, at, 1, "fair_speech");
            fluent.getData(Hearing.STUDY).add("cinder", Fluency.FULL);
            fair.getData(Hearing.STUDY).add("cinder", Fluency.FULL);
            halting.getData(Hearing.STUDY).add("cinder", Fluency.FULL * 0.3);
            if (Hearing.speaksFair(fluent, people)) return "fluency alone softened the piglins";
            if (Hearing.speaksFair(halting, people)) return "Fair Speech worked with a third of the tongue";
            return Hearing.speaksFair(fair, people) ? null : "Fair Speech with the whole tongue didn't soften them";
        });
    }
}
