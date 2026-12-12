package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.Hearths;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Graded storage (#3436), the pack's chest and barrel (#3437) and the hearth (#3438), docs/plans/graded-storage-and-hearths.md:
 * each grade opens its slots and traits, a barrel takes one kind, the chests and barrels are in the wooden c: tags, and
 * a chimney breast of masonry behind a mouth forms its hearth.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GradedStorageGameTest {
    private static final BlockPos AT = new BlockPos(1, 1, 1);

    private GradedStorageGameTest() {}

    @GameTest(template = "empty")
    public static void gradesOpenSlotsAndTraits(GameTestHelper helper) {
        List<String> faults = new ArrayList<>();
        int[][] want = {{5, 6, 7, 8, 9}, {9, 11, 13, 15, 17}, {11, 13, 15, 17, 19}};
        StorageBoxBlock[] boxes = {StorageRegistry.CRATES.get("oak").get(), StorageRegistry.CHESTS.get("oak").get(),
                StorageRegistry.BARRELS.get("oak").get()};
        for (int b = 0; b < boxes.length; b++) {
            helper.setBlock(AT, boxes[b]);
            if (!(helper.getBlockEntity(AT) instanceof StorageBoxBlockEntity box)) { faults.add(boxes[b] + " has no store"); continue; }
            for (ForgeQuality g : ForgeQuality.values()) {
                box.setGrade(g);
                if (box.openSlots() != want[b][g.ordinal()]) faults.add(boxes[b] + " at " + g + ": " + box.openSlots() + " slots");
                if (box.carried() != (g == ForgeQuality.MASTERWORK)) faults.add(boxes[b] + " at " + g + " carried " + box.carried());
                if (box.faced() != g.atLeast(ForgeQuality.SUPERIOR)) faults.add(boxes[b] + " at " + g + " faced " + box.faced());
            }
        }
        // the barrel takes one kind
        helper.setBlock(AT, StorageRegistry.BARRELS.get("oak").get());
        if (helper.getBlockEntity(AT) instanceof StorageBoxBlockEntity barrel) {
            barrel.setItem(0, new ItemStack(Items.ARROW, 16));
            if (barrel.canPlaceItem(1, new ItemStack(Items.STICK))) faults.add("the barrel took a second kind");
            if (!barrel.canPlaceItem(1, new ItemStack(Items.ARROW))) faults.add("the barrel refused more of its kind");
        }
        // sealed and draughty
        if (StorageGrade.keeps(Spoilage.Storage.HOT, ForgeQuality.FINE) != Spoilage.Storage.CELLAR) faults.add("a Fine store isn't sealed");
        if (StorageGrade.keeps(Spoilage.Storage.COLD_ROOM, ForgeQuality.ROUGH) != Spoilage.Storage.WARM) faults.add("a Rough store isn't draughty");
        // tags
        if (!StorageRegistry.CHESTS.get("oak").get().defaultBlockState().is(Tags.Blocks.CHESTS_WOODEN)) faults.add("oak_chest not in #c:chests/wooden");
        if (!StorageRegistry.BARRELS.get("oak").get().defaultBlockState().is(Tags.Blocks.BARRELS_WOODEN)) faults.add("oak_barrel not in #c:barrels/wooden");
        // a hearth: a mouth (no facing here: any side) with a breast of three bricks behind it
        helper.setBlock(AT, Blocks.AIR);
        BlockPos mouth = helper.absolutePos(AT);
        if (Hearths.gaps(helper.getLevel(), mouth).size() != Hearths.FLUE + 1) faults.add("an open mouth isn't missing its whole breast");
        for (int up = 0; up <= Hearths.FLUE; up++) helper.setBlock(AT.north().above(up), Blocks.BRICKS);
        if (!Hearths.formed(helper.getLevel(), mouth)) faults.add("a brick breast didn't form the hearth");
        if (faults.isEmpty()) {
            helper.succeed();
            return;
        }
        ExileCore.LOGGER.error("Graded storage faults: {}", faults);
        helper.fail(String.join("; ", faults.subList(0, Math.min(6, faults.size()))));
    }
}
