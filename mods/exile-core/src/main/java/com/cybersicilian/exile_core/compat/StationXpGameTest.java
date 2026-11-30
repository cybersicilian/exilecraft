package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ars.ArsStationChecks;
import com.cybersicilian.exile_core.compat.botania.BotaniaStationChecks;
import com.cybersicilian.exile_core.compat.vitae.AltarActChecks;
import com.cybersicilian.exile_core.skills.SkillsGameTest;
import java.util.function.BiConsumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Arcana at the magic stations (#1030): Botania's mana pool and petal apothecary, Ars' enchanting apparatus, scribe's
 * table and ritual brazier, and Neo Vitae's blood altar each pay Arcana for one real use. The magic mods are in Core's
 * dev run only with {@code -PwithMagic}; without them these pass as skipped and each mod's bodies are never loaded.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class StationXpGameTest {
    private StationXpGameTest() {}

    /** Runs {@code use} as a fresh player after the station has had {@code settle} ticks; fails unless Arcana rose. */
    private static void arcana(GameTestHelper helper, String mod, int settle, BiConsumer<GameTestHelper, ServerPlayer> use) {
        if (!ModList.get().isLoaded(mod)) { helper.succeed(); return; }
        SkillsGameTest.gains(helper, "arcanist", Skill.ARCANA, settle, p -> use.accept(helper, p));
    }

    @GameTest(template = "empty")
    public static void manaPoolInfusionTrainsArcana(GameTestHelper helper) {
        if (ModList.get().isLoaded(ExileCompat.BOTANIA)) BotaniaStationChecks.placePool(helper);
        arcana(helper, ExileCompat.BOTANIA, 3, BotaniaStationChecks::infuse);
    }

    @GameTest(template = "empty")
    public static void petalApothecaryTrainsArcana(GameTestHelper helper) {
        if (ModList.get().isLoaded(ExileCompat.BOTANIA)) BotaniaStationChecks.placeApothecary(helper);
        arcana(helper, ExileCompat.BOTANIA, 2, BotaniaStationChecks::brew);
    }

    @GameTest(template = "empty")
    public static void enchantingApparatusTrainsArcana(GameTestHelper helper) {
        if (ModList.get().isLoaded(ExileCompat.ARS)) ArsStationChecks.placeApparatus(helper);
        arcana(helper, ExileCompat.ARS, 2, ArsStationChecks::craft);
    }

    @GameTest(template = "empty")
    public static void scribesTableTrainsArcana(GameTestHelper helper) {
        if (ModList.get().isLoaded(ExileCompat.ARS)) ArsStationChecks.placeScribes(helper);
        arcana(helper, ExileCompat.ARS, 2, ArsStationChecks::scribe);
    }

    @GameTest(template = "empty")
    public static void ritualBrazierTrainsArcana(GameTestHelper helper) {
        if (ModList.get().isLoaded(ExileCompat.ARS)) ArsStationChecks.placeBrazier(helper);
        arcana(helper, ExileCompat.ARS, 2, ArsStationChecks::ritual);
    }

    @GameTest(template = "empty")
    public static void bloodAltarTrainsItsTender(GameTestHelper helper) {
        if (ModList.get().isLoaded(ExileCompat.VITAE)) AltarActChecks.placeAltar(helper);
        // A lambda, not AltarActChecks::craft: a method reference links Neo Vitae's classes before the isLoaded check.
        arcana(helper, ExileCompat.VITAE, 2, (h, p) -> AltarActChecks.craft(h, p));
    }
}
