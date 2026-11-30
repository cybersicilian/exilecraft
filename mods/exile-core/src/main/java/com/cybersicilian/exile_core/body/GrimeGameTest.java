package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.FoodTier;
import com.cybersicilian.exile.rules.body.Hygiene;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Handling rot makes you grimy, soap washes it off, and grimy hands poison hand food more often (#855). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GrimeGameTest {
    private GrimeGameTest() {}

    @GameTest(template = "empty")
    public static void rotSoilsSoapWashes(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper, "grimy");
        try {
            helper.assertFalse(Grime.grimy(player), "clean to start");
            double clean = Hygiene.poisonChance(0.05, FoodTier.RAW, Grime.grimy(player));
            Grime.used(player, new ItemStack(Items.ROTTEN_FLESH));
            helper.assertTrue(Grime.grimy(player), "handling rotten flesh makes you grimy");
            double dirty = Hygiene.poisonChance(0.05, FoodTier.RAW, Grime.grimy(player));
            helper.assertTrue(dirty > clean, "grimy hands roll a higher poisoning chance: " + clean + " -> " + dirty);
            ItemStack soap = BuiltInRegistries.ITEM.getTag(Grime.SOAPS)
                    .flatMap(t -> t.stream().findFirst()).map(h -> new ItemStack(h)).orElse(ItemStack.EMPTY);
            if (soap.isEmpty()) Grime.wash(player); // no soap mod in this run: the wash itself
            else Grime.used(player, soap);
            helper.assertFalse(Grime.grimy(player), "washed clean");
            helper.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }

    /** A client told a player is grimy tints their skin brown, and back to white once told they washed (#908). */
    @GameTest(template = "empty")
    public static void grimySkinTints(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper, "tinted");
        try {
            GrimeSync.received(new GrimeSync.Sync(player.getUUID(), true));
            helper.assertTrue(GrimeSync.tint(player, -1) == GrimeSync.TINT, "grimy skin renders brown");
            helper.assertTrue(GrimeSync.tint(player, 0x80FFFFFF) >>> 24 == 0x80, "the tint keeps alpha (invisibility)");
            GrimeSync.received(new GrimeSync.Sync(player.getUUID(), false));
            helper.assertTrue(GrimeSync.tint(player, -1) == -1, "washed skin renders white");
            helper.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }
}
