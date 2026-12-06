package com.cybersicilian.exile_core.storage.pouch;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.storage.StorageRegistry;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The parts pouch (Ian, 2026-12-06): it takes small items only, up to 512 of any mix; lying in a chest it is nearby
 * storage, so what crafting and the nearby panel read counts its contents and taking draws them out of it.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PouchGameTest {
    private static final BlockPos CHEST = new BlockPos(2, 1, 2);

    private PouchGameTest() {}

    @GameTest(template = "stockpile_ground")
    public static void pouchFillsByCountAndServesNearbyStorage(GameTestHelper h) {
        BundleContents c = BundleContents.EMPTY;
        if (PouchContents.fits(c, new ItemStack(Items.DIRT, 10)) != 0) throw new GameTestAssertException("a pouch should refuse dirt");
        if (PouchContents.fits(c, new ItemStack(StorageRegistry.PARTS_POUCH.get())) != 0) throw new GameTestAssertException("a pouch should refuse a pouch");
        c = PouchContents.add(c, new ItemStack(Items.IRON_NUGGET), 300);
        c = PouchContents.add(c, new ItemStack(Items.DIAMOND), 5);
        if (PouchContents.total(c) != 305) throw new GameTestAssertException("pouch should hold 305, holds " + PouchContents.total(c));
        if (PouchContents.fits(c, new ItemStack(Items.GOLD_NUGGET, 256)) != PouchContents.CAPACITY - 305) {
            throw new GameTestAssertException("a pouch should take only up to " + PouchContents.CAPACITY + " in all");
        }

        ItemStack pouch = new ItemStack(StorageRegistry.PARTS_POUCH.get());
        pouch.set(DataComponents.BUNDLE_CONTENTS, c);
        h.setBlock(CHEST, Blocks.CHEST.defaultBlockState());
        if (!(h.getBlockEntity(CHEST) instanceof ChestBlockEntity chest)) throw new GameTestAssertException("no chest");
        chest.setItem(0, pouch);

        BlockPos at = h.absolutePos(CHEST);
        Map<ResourceLocation, Long> near = ExileServices.stockpiles().contentsNear(h.getLevel(), at, 3);
        long nuggets = near.getOrDefault(BuiltInRegistries.ITEM.getKey(Items.IRON_NUGGET), 0L);
        if (nuggets != 300) throw new GameTestAssertException("nearby storage should count the pouch's 300 nuggets, counts " + nuggets);

        ItemStack got = ExileServices.stockpiles().takeNear(h.getLevel(), at, 3, s -> s.is(Items.IRON_NUGGET), 64, false);
        if (got.getCount() != 64) throw new GameTestAssertException("taking should draw 64 nuggets out of the pouch, drew " + got.getCount());
        int left = PouchContents.countOf(PouchContents.of(chest.getItem(0)), new ItemStack(Items.IRON_NUGGET));
        if (left != 236) throw new GameTestAssertException("the pouch in the chest should keep 236 nuggets, keeps " + left);
        h.succeed();
    }
}
