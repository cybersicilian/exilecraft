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
 * table and ritual brazier, Neo Vitae's blood altar and Iron's scroll forge (#99) each pay Arcana for one real use; a
 * Neo Vitae sigil paid from Iron's bar pays Channeling (#99). The magic mods are in Core's
 * dev run only with {@code -PwithMagic}; without them these pass as skipped and each mod's bodies are never loaded.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class StationXpGameTest {
    private StationXpGameTest() {}

    /** Runs {@code use} as a fresh player after the station has had {@code settle} ticks; fails unless Arcana rose. */
    private static void arcana(GameTestHelper helper, String mod, int settle, BiConsumer<GameTestHelper, ServerPlayer> use) {
        trains(helper, Skill.ARCANA, settle, use, mod);
    }

    /** Runs {@code use} as a fresh player when every one of {@code mods} is loaded; fails unless {@code skill} rose. */
    private static void trains(GameTestHelper helper, Skill skill, int settle, BiConsumer<GameTestHelper, ServerPlayer> use,
            String... mods) {
        for (String mod : mods) if (!ModList.get().isLoaded(mod)) { helper.succeed(); return; }
        SkillsGameTest.gains(helper, "arcanist", skill, settle, p -> use.accept(helper, p));
    }

    private static final String IRONS = "irons_spellbooks";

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

    @GameTest(template = "empty")
    public static void scrollForgeTrainsArcana(GameTestHelper helper) {
        if (ModList.get().isLoaded(IRONS)) com.cybersicilian.exile_core.compat.irons.ScrollForgeChecks.placeForge(helper);
        arcana(helper, IRONS, 2, (h, p) -> com.cybersicilian.exile_core.compat.irons.ScrollForgeChecks.write(h, p));
    }

    @GameTest(template = "empty")
    public static void aSigilOnTheBarTrainsChanneling(GameTestHelper helper) {
        trains(helper, Skill.CHANNELING, 0, (h, p) -> com.cybersicilian.exile_core.compat.vitae.SigilConcentrationChecks.syphon(p),
                ExileCompat.VITAE, IRONS);
    }
}
