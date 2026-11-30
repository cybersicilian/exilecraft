package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile.rules.units.XpPrice;
import com.cybersicilian.exile_core.compat.XpBridge;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #142: a paid screen lends levels worth the Resonance held, each charge it makes (raw points as Apothic Enchanting and
 * Apotheosis take them, levels as the vanilla anvil does, a direct level drop as the vanilla table does) comes out of
 * Resonance, and closing it zeroes the bar. The dev run has no magic mod, so the test holds its own Resonance.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ResonanceCostsGameTest {
    private static final GameProfile BUYER =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-00000000a142"), "resonance_test");

    private ResonanceCostsGameTest() {
    }

    /** Resonance for one player; everyone else keeps the body that was installed. */
    private static final class Held implements ResonancePool.Body {
        private final UUID who;
        private final ResonancePool.Body others;
        private float r;

        Held(UUID who, ResonancePool.Body others, float r) {
            this.who = who;
            this.others = others;
            this.r = r;
        }

        @Override public float amount(Player player) { return mine(player) ? r : others.amount(player); }

        @Override public float capacity(Player player) { return mine(player) ? 1000f : others.capacity(player); }

        @Override public void set(Player player, float amount) {
            if (mine(player)) r = amount; else others.set(player, amount);
        }

        private boolean mine(Player player) { return player.getUUID().equals(who); }
    }

    @GameTest(template = "empty")
    public static void screensArePaidInResonance(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), BUYER);
        ResonancePool.Body before = ResonancePool.installed();
        ResonancePool.install(new Held(player.getUUID(), before, 50f));
        try {
            AnvilMenu anvil = new AnvilMenu(0, player.getInventory());
            player.containerMenu = anvil;
            ResonanceCosts.open(player, anvil);
            helper.assertTrue(XpBridge.isOpen(player), "the anvil opens the bridge");
            expect(helper, player, 50, 50, "50 R lends 50 levels");

            player.giveExperiencePoints(-(int) XpPrice.pointsForLevel(5));
            expect(helper, player, 45, 45, "a five-level charge in points costs 5 R");
            player.giveExperienceLevels(-3);
            expect(helper, player, 42, 42, "a three-level charge costs 3 R");
            player.giveExperiencePoints(500);
            expect(helper, player, 42, 42, "a screen never gives XP or Resonance");
            player.onEnchantmentPerformed(new ItemStack(Items.BOOK), 2);
            ResonanceCosts.tick(player);
            expect(helper, player, 40, 40, "vanilla's direct level drop is paid on the next tick");

            ResonanceCosts.settle(player);
            helper.assertFalse(XpBridge.isOpen(player), "closing ends the bridge");
            expect(helper, player, 40, 0, "closing zeroes the bar and keeps what is left");

            ChestMenu chest = ChestMenu.threeRows(1, player.getInventory());
            player.containerMenu = chest;
            ResonanceCosts.open(player, chest);
            helper.assertFalse(XpBridge.isOpen(player), "a chest is not a paid screen");
            player.giveExperienceLevels(5);
            expect(helper, player, 40, 0, "outside a paid screen XP stays removed");
        } finally {
            ResonanceCosts.settle(player);
            player.containerMenu = player.inventoryMenu;
            ResonancePool.install(before);
        }
        helper.succeed();
    }

    private static void expect(GameTestHelper helper, ServerPlayer player, int r, int levels, String what) {
        int held = ResonancePool.amount(player);
        helper.assertTrue(held == r && player.experienceLevel == levels,
                what + ": " + held + " R and level " + player.experienceLevel + ", not " + r + " R and level " + levels);
    }
}
