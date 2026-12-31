package com.cybersicilian.exile_core.compat.curios;

import com.cybersicilian.exile.rules.Accessories;
import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile_core.gear.AmmoSlots;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

import static com.cybersicilian.exile.rules.Ammo.Kind.ARROWS;
import static com.cybersicilian.exile.rules.Ammo.Kind.BULLETS;

/** The bodies of {@link AmmoSlotGameTest}; loaded only with Curios. */
final class AmmoSlotChecks {
    private static final GameProfile ARCHER =
            new GameProfile(UUID.fromString("a3307000-0000-4000-8000-0000000a3307"), "ammo_slot_test");

    private AmmoSlotChecks() {}

    // a FakePlayer, not makeMockServerPlayerInLevel: the mock's connection rejects NeoForge's attachment sync
    private static ServerPlayer archer(GameTestHelper helper) {
        ServerPlayer p = FakePlayerFactory.get(helper.getLevel(), ARCHER);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.getInventory().clearContent();
        resize(p, Ammo.BASE);
        for (Ammo.Kind kind : Ammo.Kind.values()) handler(p, kind).getStacks().setStackInSlot(0, ItemStack.EMPTY);
        return p;
    }

    private static ICurioStacksHandler handler(ServerPlayer p) { return handler(p, ARROWS); }

    private static ICurioStacksHandler handler(ServerPlayer p, Ammo.Kind kind) {
        return CuriosApi.getCuriosInventory(p).flatMap(inv -> inv.getStacksHandler(kind.slot()))
                .orElseThrow(() -> new IllegalStateException("players have no '" + kind.slot() + "' Curios slot"));
    }

    /** Resizes as the once-a-second tick would, then lets Curios apply it (it does so on the entity's own tick). */
    private static void resize(ServerPlayer p, int slots) {
        for (Ammo.Kind kind : Ammo.Kind.values()) {
            new CuriosAmmo().resize(p, kind, slots);
            handler(p, kind).update();
        }
    }

    private static void ammo(ServerPlayer p, ItemStack stack) {
        handler(p).getStacks().setStackInSlot(0, stack);
    }

    static void slotsGrowFromOneToThree(GameTestHelper helper) {
        ServerPlayer p = archer(helper);
        if (AmmoSlots.stacks(p, ARROWS).size() != 1 || AmmoSlots.stacks(p, BULLETS).size() != 1) {
            helper.fail("A new player has " + AmmoSlots.stacks(p, ARROWS).size() + " ammo and "
                    + AmmoSlots.stacks(p, BULLETS).size() + " bullet slots, expected 1 each");
            return;
        }
        for (Ammo.Kind kind : Ammo.Kind.values()) {
            helper.assertTrue(Accessories.playerHas(kind.slot()) && !Accessories.poolTakes(kind.slot()),
                    "Expected separate worn storage for " + kind);
            helper.assertTrue(AmmoSlots.stacks(p, kind).size() == Ammo.BASE, "Missing initial row for " + kind);
        }
        resize(p, 3);
        if (AmmoSlots.stacks(p, BULLETS).size() != 3) {
            helper.fail("Both growth perks gave " + AmmoSlots.stacks(p, BULLETS).size() + " bullet slots, expected 3");
            return;
        }
        if (AmmoSlots.stacks(p, ARROWS).size() != 3) {
            helper.fail("Both growth perks gave " + AmmoSlots.stacks(p, ARROWS).size() + " ammo slots, expected 3");
            return;
        }
        var rockets=Ammo.Kind.ROCKETS;
        helper.assertTrue(AmmoSlots.stacks(p,rockets).size()==3,"both perks also expand the rocket row");
        handler(p,rockets).getStacks().setStackInSlot(0,new ItemStack(Items.FIREWORK_ROCKET,3));
        helper.assertTrue(p.getProjectile(new ItemStack(Items.CROSSBOW)).is(Items.FIREWORK_ROCKET),
                "a crossbow can use the dedicated row");
        helper.assertTrue(!p.getProjectile(new ItemStack(Items.BOW)).is(Items.FIREWORK_ROCKET),
                "a bow still rejects rockets");
        handler(p,rockets).getStacks().setStackInSlot(0,ItemStack.EMPTY);
        resize(p, 9);
        if (AmmoSlots.stacks(p, ARROWS).size() != Ammo.MAX) {
            helper.fail("Asking for 9 gave " + AmmoSlots.stacks(p, ARROWS).size() + " ammo slots, expected the cap " + Ammo.MAX);
            return;
        }
        resize(p, 1);
        if (AmmoSlots.stacks(p, ARROWS).size() != 1) {
            helper.fail("Losing the perks left " + AmmoSlots.stacks(p, ARROWS).size() + " ammo slots, expected 1");
            return;
        }
        helper.succeed();
    }

    static void bowDrawsFromTheAmmoSlotBeforeTheBag(GameTestHelper helper) {
        ServerPlayer p = archer(helper);
        ItemStack bow = new ItemStack(Items.BOW);
        p.getInventory().setItem(1, new ItemStack(Items.SPECTRAL_ARROW, 10));   // hotbar: always open
        ammo(p, new ItemStack(Items.ARROW, 5));
        if (!p.getProjectile(bow).is(Items.ARROW)) {
            helper.fail("The bow drew " + p.getProjectile(bow) + ", not the ammo slot's arrows");
            return;
        }
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TIPPED_ARROW, 2));
        if (!p.getProjectile(bow).is(Items.TIPPED_ARROW)) {
            helper.fail("With arrows in the off hand the bow drew " + p.getProjectile(bow));
            return;
        }
        p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        ammo(p, ItemStack.EMPTY);
        // Both the original ammo row and any dedicated row carrying fireworks must keep the stack intact.
        ItemStack rockets = new ItemStack(Items.FIREWORK_ROCKET, 3);
        for (Ammo.Kind kind : Ammo.Kind.values()) {
            var tag = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("curios", kind.slot()));
            if (kind != ARROWS && !rockets.is(tag)) continue;
            var row = handler(p, kind).getStacks();
            helper.assertTrue(AmmoSlots.put(p, kind, 0, rockets) == 3
                    && ItemStack.matches(row.getStackInSlot(0), rockets), "Three rockets must fit in " + kind);
            var saved = row.serializeNBT(p.registryAccess());
            row.setStackInSlot(0, ItemStack.EMPTY);
            helper.assertTrue(row.getStackInSlot(0).isEmpty(), "Failed to clear " + kind);
            row.deserializeNBT(p.registryAccess(), saved);
            helper.assertTrue(rockets.getCount() == 3 && ItemStack.matches(row.getStackInSlot(0), rockets),
                    "Expected three rockets after loading " + kind);
            helper.assertTrue(p.getProjectile(bow).is(Items.SPECTRAL_ARROW), "A bow must ignore rockets in " + kind);
            helper.assertTrue(p.getProjectile(new ItemStack(Items.CROSSBOW)).is(Items.FIREWORK_ROCKET),
                    "A crossbow must draw from " + kind);
            row.setStackInSlot(0, ItemStack.EMPTY);
        }
        helper.succeed();
    }

    static void pickupsTopUpTheAmmoSlot(GameTestHelper helper) {
        ServerPlayer p = archer(helper);
        ammo(p, new ItemStack(Items.ARROW, 5));
        p.getInventory().add(new ItemStack(Items.ARROW, 3));
        if (AmmoSlots.stacks(p, ARROWS).get(0).getCount() != 8 || p.getInventory().countItem(Items.ARROW) != 0) {
            helper.fail("Picking up 3 arrows left the slot at " + AmmoSlots.stacks(p, ARROWS).get(0)
                    + " and " + p.getInventory().countItem(Items.ARROW) + " in the bag");
            return;
        }
        p.getInventory().add(new ItemStack(Items.SPECTRAL_ARROW, 4));
        if (p.getInventory().countItem(Items.SPECTRAL_ARROW) != 4) {
            helper.fail("Other ammo went somewhere other than the bag");
            return;
        }
        int full = new ItemStack(Items.ARROW).getMaxStackSize();   // the pack's stack size (#386), not vanilla's 64
        ammo(p, new ItemStack(Items.ARROW, full - 1));
        boolean took = p.getInventory().add(new ItemStack(Items.ARROW, 3));
        if (!took || AmmoSlots.stacks(p, ARROWS).get(0).getCount() != full || p.getInventory().countItem(Items.ARROW) != 2) {
            helper.fail("3 arrows into a slot one short of " + full + " left " + AmmoSlots.stacks(p, ARROWS).get(0) + " and "
                    + p.getInventory().countItem(Items.ARROW) + " in the bag (add returned " + took + ")");
            return;
        }
        ammo(p, ItemStack.EMPTY);
        p.getInventory().add(new ItemStack(Items.ARROW, 3));
        if (!AmmoSlots.stacks(p, ARROWS).get(0).isEmpty()) {
            helper.fail("An empty ammo slot filled itself with " + AmmoSlots.stacks(p, ARROWS).get(0));
            return;
        }
        helper.succeed();
    }

    /** Guns' adapters read the bullet slot through count and spend; pickups top it up like the arrow slot. */
    static void bulletSlotIsCountedSpentAndToppedUp(GameTestHelper helper) {
        ServerPlayer p = archer(helper);
        // Any item stands in for a round here: the gun mods aren't in Core's dev run, and slots take what they're given.
        handler(p, BULLETS).getStacks().setStackInSlot(0, new ItemStack(Items.IRON_NUGGET, 10));
        p.getInventory().add(new ItemStack(Items.IRON_NUGGET, 4));
        if (AmmoSlots.stacks(p, BULLETS).get(0).getCount() != 14 || p.getInventory().countItem(Items.IRON_NUGGET) != 0) {
            helper.fail("4 rounds picked up left the bullet slot at " + AmmoSlots.stacks(p, BULLETS).get(0));
            return;
        }
        int held = AmmoSlots.count(p, BULLETS, s -> s.is(Items.IRON_NUGGET));
        int spent = AmmoSlots.spend(p, BULLETS, 20, (s, n) -> { int k = Math.min(n, s.getCount()); s.shrink(k); return k; });
        if (held != 14 || spent != 14 || !AmmoSlots.stacks(p, BULLETS).get(0).isEmpty()) {
            helper.fail("The bullet slot counted " + held + " and spent " + spent + " of 20, leaving "
                    + AmmoSlots.stacks(p, BULLETS).get(0));
            return;
        }
        helper.succeed();
    }
}
