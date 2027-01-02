package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.Hearths;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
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
    public static void chestPicksMatchContents(GameTestHelper helper) {
        List<String> faults = new ArrayList<>();
        var chest = StorageRegistry.CHESTS.get("oak").get();
        for (ForgeQuality grade : ForgeQuality.values()) {
            ChestLayout layout = new ChestLayout(chest.slots(grade));
            for (Direction face : Direction.Plane.HORIZONTAL) {
                var state = chest.defaultBlockState().setValue(PackChestBlock.FACING, face).setValue(PackChestBlock.OPEN, true);
                for (int i = 0; i < layout.slots(); i++) {
                    Vec3 point = layout.center(i).subtract(8, 8, 8).scale(1.0 / 16)
                            .yRot((float) Math.toRadians(180 - face.toYRot())).add(Vec3.atCenterOf(AT));
                    if (layout.slot(state, new BlockHitResult(point, Direction.UP, AT, false)) != i)
                        faults.add(grade + " " + face + " wrong chest slot " + i);
                    if (layout.slot(state, new BlockHitResult(point, face, AT, false)) != -1)
                        faults.add("side hit took a stack");
                }
            }
        }
        report(helper, faults);
    }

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
        report(helper, faults);
    }

    /**
     * A crate made at each grade (#3436): the item a bench stamps places a crate with that grade's slots, traits and
     * fittings (its block state), names them in its tooltip, and breaks back into an item of the same grade; a Plain
     * one stays unmarked so it stacks with crates made before grades. Below its recipe's level work comes out rougher.
     */
    @GameTest(template = "empty")
    public static void madeCrateCarriesItsGrade(GameTestHelper helper) {
        List<String> faults = new ArrayList<>();
        StorageBoxBlock crate = StorageRegistry.CRATES.get("oak").get();
        String[] traits = {"draughty", null, "sealed", "faced", "carried"};
        for (ForgeQuality g : ForgeQuality.values()) {
            ItemStack made = new ItemStack(crate);
            StorageGrade.stamp(made, g);
            if (StorageGrade.of(made) != g) faults.add("a crate stamped " + g + " reads " + StorageGrade.of(made));
            if ((g == StorageGrade.DEFAULT) != (made.get(StorageGrade.GRADE.get()) == null)) faults.add(g + " crate marked wrongly");
            helper.setBlock(AT, Blocks.AIR);   // a fresh store each time, as a placed item makes
            helper.setBlock(AT, crate.defaultBlockState().setValue(GradedBoxBlock.GRADE, g.ordinal()));
            if (!(helper.getBlockEntity(AT) instanceof StorageBoxBlockEntity box)) { faults.add("the crate has no store"); continue; }
            box.applyComponentsFromItemStack(made);
            if (box.grade() != g) faults.add("a placed " + g + " crate is " + box.grade());
            if (box.openSlots() != 5 + g.ordinal()) faults.add(g + " crate: " + box.openSlots() + " slots");
            if (helper.getBlockState(AT).getValue(GradedBoxBlock.GRADE) != g.ordinal()) faults.add(g + " crate's model shows another grade");
            if (box.spilledKeys().contains("Items") == StorageGrade.carried(g)) faults.add(g + " crate carried wrongly");
            Integer back = box.collectComponents().get(StorageGrade.GRADE.get());
            if (StorageGrade.at(back == null ? StorageGrade.DEFAULT.ordinal() : back) != g) faults.add(g + " crate broke into " + back);
            List<Component> lines = new ArrayList<>();
            StorageGrade.describe(g, lines);
            String said = lines.stream().map(c -> c.getContents().toString()).reduce("", String::concat);
            if (!said.contains("exile_core.storage.grade." + g.name().toLowerCase(java.util.Locale.ROOT))) faults.add(g + " tooltip lacks its grade");
            if (traits[g.ordinal()] != null && !said.contains("exile_core.storage.trait." + traits[g.ordinal()])) faults.add(g + " tooltip lacks " + traits[g.ordinal()]);
        }
        if (StorageGrade.made(ForgeQuality.PLAIN, 3, 5) != ForgeQuality.ROUGH) faults.add("a chest made under Construction 5 isn't Rough");
        if (StorageGrade.made(ForgeQuality.ROUGH, 0, 5) != ForgeQuality.ROUGH) faults.add("rougher than Rough");
        if (StorageGrade.made(ForgeQuality.FINE, 5, 5) != ForgeQuality.FINE) faults.add("a skilled maker lost the bench's grade");
        report(helper, faults);
    }

    /**
     * The small stores show their grade too (#3441): a basket, a hide sack and a bound chest made at each grade stand
     * with that grade's fittings (their block state), and a store regraded where it stands changes its fittings.
     */
    @GameTest(template = "empty")
    public static void smallStoresShowTheirGrade(GameTestHelper helper) {
        List<String> faults = new ArrayList<>();
        StorageBoxBlock[] stores = {StorageRegistry.BASKET.get(), StorageRegistry.HIDE_SACK.get(), StorageRegistry.BOUND_CHEST.get()};
        for (StorageBoxBlock store : stores) {
            if (!store.defaultBlockState().hasProperty(GradedBoxBlock.GRADE)) { faults.add(store + " has no grade to show"); continue; }
            if (store.defaultBlockState().getValue(GradedBoxBlock.GRADE) != StorageGrade.DEFAULT.ordinal()) faults.add(store + " isn't Plain unmarked");
            for (ForgeQuality g : ForgeQuality.values()) {
                ItemStack made = new ItemStack(store);
                StorageGrade.stamp(made, g);
                helper.setBlock(AT, Blocks.AIR);   // a fresh store each time, as a placed item makes
                helper.setBlock(AT, store.defaultBlockState().setValue(GradedBoxBlock.GRADE, StorageGrade.of(made).ordinal()));
                if (!(helper.getBlockEntity(AT) instanceof StorageBoxBlockEntity box)) { faults.add(store + " has no store"); continue; }
                box.applyComponentsFromItemStack(made);
                if (box.grade() != g) faults.add("a placed " + g + " " + store + " is " + box.grade());
                if (helper.getBlockState(AT).getValue(GradedBoxBlock.GRADE) != g.ordinal()) faults.add(g + " " + store + " shows another grade");
                if (box.openSlots() != store.slots(g)) faults.add(g + " " + store + ": " + box.openSlots() + " slots");
            }
            // regraded where it stands (the last one stood is Masterwork): the fittings follow
            if (helper.getBlockEntity(AT) instanceof StorageBoxBlockEntity box) {
                box.setGrade(ForgeQuality.ROUGH);
                if (helper.getBlockState(AT).getValue(GradedBoxBlock.GRADE) != ForgeQuality.ROUGH.ordinal()) faults.add(store + " kept its old fittings when regraded");
            }
        }
        if (!StorageRegistry.HIDE_SACK.get().carried()) faults.add("the hide sack no longer carries its contents");
        report(helper, faults);
    }

    private static void report(GameTestHelper helper, List<String> faults) {
        if (faults.isEmpty()) {
            helper.succeed();
            return;
        }
        ExileCore.LOGGER.error("Graded storage faults: {}", faults);
        helper.fail(String.join("; ", faults.subList(0, Math.min(6, faults.size()))));
    }
}
