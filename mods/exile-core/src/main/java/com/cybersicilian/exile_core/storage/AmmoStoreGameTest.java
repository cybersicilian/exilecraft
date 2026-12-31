package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gear.AmmoRefills;
import com.cybersicilian.exile_core.gear.AmmoSlots;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The ammo stores ({@code docs/ammo-and-turrets.md}): each takes only its tag, nearby storage reads and takes from them,
 * and opening an arrow rack refills the worn arrow slots (top-ups first, then an empty slot takes what the rack holds
 * most of). The munitions rack's tag is Create Big Cannons' and empty here, so it is only shown to refuse the rest.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AmmoStoreGameTest {
    private static final GameProfile ARCHER =
            new GameProfile(UUID.fromString("a3307000-0000-4000-8000-0000000a3308"), "ammo_store_test");

    private AmmoStoreGameTest() {}

    private static IItemHandler place(GameTestHelper helper, Block block, BlockPos rel) {
        helper.setBlock(rel, block);
        return helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(rel), null);
    }

    private static boolean takes(IItemHandler h, ItemStack s) {
        return h.insertItem(0, s, true).getCount() < s.getCount();
    }

    @GameTest(template = "empty")
    public static void eachStoreTakesOnlyItsTag(GameTestHelper helper) {
        IItemHandler arrows = place(helper, StorageRegistry.ARROW_RACK.get(), new BlockPos(0, 1, 0));
        IItemHandler bullets = place(helper, StorageRegistry.AMMO_CRATE.get(), new BlockPos(1, 1, 0));
        IItemHandler munitions = place(helper, StorageRegistry.MUNITIONS_RACK.get(), new BlockPos(2, 1, 0));
        if (arrows == null || bullets == null || munitions == null) {
            helper.fail("An ammo store has no item handler");
            return;
        }
        if (!takes(arrows, new ItemStack(Items.ARROW, 16)) || !takes(arrows, new ItemStack(Items.SPECTRAL_ARROW))
                || !takes(arrows, new ItemStack(Items.FIREWORK_ROCKET))) {
            helper.fail("The arrow rack refused arrows or rockets");
            return;
        }
        for (ItemStack wrong : List.of(new ItemStack(Items.STICK), new ItemStack(Items.BREAD))) {
            if (takes(arrows, wrong) || takes(bullets, wrong) || takes(munitions, wrong)) {
                helper.fail("An ammo store took " + wrong);
                return;
            }
        }
        if (takes(bullets, new ItemStack(Items.ARROW)) || takes(munitions, new ItemStack(Items.ARROW))) {
            helper.fail("The ammo crate or munitions rack took arrows");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nearbyStorageReadsAndTakesFromAmmoStores(GameTestHelper helper) {
        IItemHandler rack = place(helper, StorageRegistry.ARROW_RACK.get(), new BlockPos(0, 1, 0));
        rack.insertItem(0, new ItemStack(Items.ARROW, 30), false);
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        Map<ResourceLocation, Long> near = StockpileService.INSTANCE.contentsNear(helper.getLevel(), at, 4);
        if (near.getOrDefault(ResourceLocation.withDefaultNamespace("arrow"), 0L) != 30L) {
            helper.fail("Nearby storage read " + near + ", expected 30 arrows in the rack");
            return;
        }
        ItemStack got = StockpileService.INSTANCE.takeNear(helper.getLevel(), at, 4, s -> s.is(Items.ARROW), 10, false);
        if (got.getCount() != 10 || rack.getStackInSlot(0).getCount() != 20) {
            helper.fail("Taking 10 arrows returned " + got + " and left " + rack.getStackInSlot(0));
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void openingTheArrowRackRefillsTheAmmoSlots(GameTestHelper helper) {
        if (!AmmoSlots.installed()) {   // no Curios: no slots to refill
            helper.succeed();
            return;
        }
        ServerPlayer p = FakePlayerFactory.get(helper.getLevel(), ARCHER);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        List<ItemStack> slots = AmmoSlots.stacks(p, Ammo.Kind.ARROWS);
        if (slots.isEmpty()) {
            helper.fail("The test player has no arrow slots");
            return;
        }
        slots.get(0).setCount(0);
        helper.setBlock(new BlockPos(0, 1, 0), StorageRegistry.ARROW_RACK.get());
        if (!(helper.getBlockEntity(new BlockPos(0, 1, 0)) instanceof StorageBoxBlockEntity rack)) {
            helper.fail("The arrow rack has no storage block entity");
            return;
        }
        rack.setItem(0, new ItemStack(Items.ARROW, 20));
        rack.setItem(1, new ItemStack(Items.SPECTRAL_ARROW, 30));

        // The equipment backend may limit a slot below the item's stack limit.
        ItemStack offered = new ItemStack(Items.SPECTRAL_ARROW, 30);
        int accepted = AmmoSlots.put(p, Ammo.Kind.ARROWS, 0, offered);
        ItemStack held = AmmoSlots.stacks(p, Ammo.Kind.ARROWS).get(0);
        if (offered.getCount() != 30 || accepted != held.getCount() || accepted != Math.min(30, AmmoSlots.limit(p, Ammo.Kind.ARROWS, 0, offered)) || accepted < 1) {
            helper.fail("Adapter retained " + held + " and reported " + accepted + "; input " + offered);
            return;
        }
        held.setCount(0);
        int moved = AmmoRefills.fromStore(p, Ammo.Kind.ARROWS, rack);
        held = AmmoSlots.stacks(p, Ammo.Kind.ARROWS).get(0);
        if (!held.is(Items.SPECTRAL_ARROW) || moved != accepted || moved != held.getCount()
                || held.getCount() + rack.getItem(1).getCount() != 30 || rack.getItem(0).getCount() != 20) {
            helper.fail("Refill moved " + moved + "; slot " + held + ", rack " + rack.getItem(0) + ", " + rack.getItem(1));
            return;
        }
        AmmoSlots.stacks(p, Ammo.Kind.ARROWS).get(0).setCount(0);
        helper.succeed();
    }
}
