package com.cybersicilian.exile_tinkers.vessel;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;

/**
 * Wands and staves read their parts (#736), on the game test server against the loaded material stats
 * ({@code mods/exile-tinkers/tools/vessel_stats.py}): a Starglass crystal on a wooden shaft with a string binding
 * holds three cards of lightning and evocation, casts every half second within two degrees and recharges in 1.75 s at
 * full Resonance; the same parts as a staff hold six and cast every 0.75 s; an amethyst bronze binding (tier 3)
 * recharges in 1.25 s and costs 80% Resonance.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class VesselGameTest {
    private VesselGameTest() {}

    @GameTest(template = "empty")
    public static void aWandCastsWithItsPartsStats(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        Vessel.Stats wand = Vessels.stats(build(false, "exile_tinkers:starglass", "tconstruct:wood", "tconstruct:string"), false);
        expect(wrong, "wand crystal", wand.crystal(), new Vessel.Crystal(3, 1, Set.of(School.LIGHTNING, School.EVOCATION)));
        expect(wrong, "wand shaft", wand.shaft(), new Vessel.Shaft(10, 2f));
        expect(wrong, "wand binding", wand.binding(), new Vessel.Binding(35, 1f));

        Vessel.Stats staff = Vessels.stats(build(true, "exile_tinkers:starglass", "tconstruct:wood", "tconstruct:string"), true);
        expect(wrong, "staff capacity", staff.crystal().capacity(), 6);
        expect(wrong, "staff delay", staff.shaft().castDelay(), 15);

        Vessel.Stats bronze = Vessels.stats(build(false, "exile_tinkers:shardglass", "tconstruct:wood", "tconstruct:amethyst_bronze"), false);
        expect(wrong, "bronze binding", bronze.binding(), new Vessel.Binding(25, 0.8f));
        expect(wrong, "shardglass capacity", bronze.crystal().capacity(), 4);
        if (!wrong.isEmpty()) h.fail(String.join("; ", wrong));
        else h.succeed();
    }

    /**
     * A found wand (#2403) is dealt its deck once: the mark comes off, and what was dealt fits the crystal (Iron's is
     * absent on this server, so the deck may be empty; with it, the cards are the crystal's schools).
     */
    @GameTest(template = "empty")
    public static void aFoundWandIsDealtItsDeckOnce(GameTestHelper h) {
        ItemStack wand = build(false, "exile_tinkers:starglass", "tconstruct:wood", "tconstruct:string");
        wand.set(Vessels.FOUND_DECK.get(), net.minecraft.util.Unit.INSTANCE);
        net.minecraft.server.level.ServerPlayer finder = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel());
        Vessels.rollDeck(wand, finder);
        h.assertFalse(wand.has(Vessels.FOUND_DECK.get()), "the found mark comes off");
        int dealt = com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime.cards(wand).size();
        h.assertTrue(dealt <= Vessels.stats(wand, false).crystal().capacity(), "dealt " + dealt + " fits the crystal");
        h.succeed();
    }

    private static ItemStack build(boolean staff, String... materials) {
        List<MaterialVariant> parts = new ArrayList<>();
        for (String m : materials) parts.add(MaterialVariant.of(MaterialVariantId.parse(m)));
        return ToolBuildHandler.buildItemFromMaterials(staff ? Vessels.STAFF.get() : Vessels.WAND.get(), new MaterialNBT(parts));
    }

    private static void expect(List<String> wrong, String what, Object got, Object want) {
        if (!got.equals(want)) wrong.add(what + " " + got + ", wanted " + want);
    }
}
