package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.skills.FishingPerksGameTest;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Act 11 ending: Ledger Last Page inscription, repeat-kill idempotence, and NBT round-trip (#3417). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LastPageGameTest {
    private LastPageGameTest() {}

    @GameTest(template = "empty")
    public static void lastPageInscribesPartyOnceAndRoundTrips(GameTestHelper h) {
        ServerPlayer first = FishingPerksGameTest.angler(h, "star_bearer_a");
        ServerPlayer second = FishingPerksGameTest.angler(h, "star_bearer_b");

        // The page is saved with the world, and the GameTest world is kept between runs: start from a blank one, or
        // every run after the first finds the page written and this is a "repeat kill".
        LastPage.blank(h.getLevel().getServer());
        boolean inscribed = LastPage.inscribe(h.getLevel().getServer(), List.of(first, second, first));
        h.assertTrue(inscribed, "First Hollow Star kill should inscribe the Ledger's last page");

        LastPage.Snapshot original = LastPage.get(h.getLevel().getServer()).snapshot();
        boolean repeat = LastPage.inscribe(h.getLevel().getServer(), List.of(first));
        h.assertFalse(repeat, "Repeat kill should not overwrite the first inscription");
        h.assertTrue(original.equals(LastPage.get(h.getLevel().getServer()).snapshot()), "Repeat kill must preserve every field");

        CompoundTag wire = LastPage.write(first);
        LastPage.Snapshot snap = LastPage.read(wire);
        h.assertTrue(snap.written(), "Serialized Last Page should read back as written");
        h.assertTrue(snap.party().size() == 2, "Duplicate player names should be deduplicated on the last page");
        h.assertTrue(LedgerNotes.of(h.getLevel().getServer(), Characters.id(first)).stream()
                .anyMatch(n -> "exile_core.ledger.last_page.note".equals(n.key())),
                "Party member should receive a Diary note when the Last Page is inscribed");
        h.assertTrue(LedgerNotes.of(h.getLevel().getServer(), Characters.id(second)).stream()
                .anyMatch(n -> "exile_core.ledger.last_page.note".equals(n.key()) && n.day() == snap.day()),
                "Each party member should receive a dated Diary note");
        LastPage restored = LastPage.load(LastPage.get(h.getLevel().getServer()).save(new CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess());
        h.assertTrue(restored.snapshot().equals(snap), "Saved data should retain the whole inscription");
        h.succeed();
    }
}
