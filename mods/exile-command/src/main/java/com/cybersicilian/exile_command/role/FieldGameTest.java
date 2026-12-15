package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.work.WorkCrateBlock;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.WorkRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Fields (docs/plans/districts.md D3, #2445): a farmer with the field's hoe tills and sows a 5x5 of bare dirt from the
 * seed kept in the field, and once it has grown harvests it into the out crate and sows it again. The fallow half
 * (out of season) is the rules' {@code FieldPlanTest}: without Serene Seasons every crop is in season here.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class FieldGameTest {
    private static final BlockPos CENTER = new BlockPos(6, 1, 6), BOX = new BlockPos(6, 1, 7), OUT = new BlockPos(6, 1, 9);

    private FieldGameTest() {
    }

    @SuppressWarnings("unchecked")
    private static EntityType<TownspersonEntity> townsperson() {
        return (EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("exile_commons:townsperson"));
    }

    private static int wheat(WorkCrateBlockEntity crate) {
        int n = 0;
        for (int i = 0; i < crate.getContainerSize(); i++) if (crate.getItem(i).is(Items.WHEAT)) n += crate.getItem(i).getCount();
        return n;
    }

    @GameTest(template = "field", timeoutTicks = 2400, skyAccess = true)
    public static void aFarmerSowsGrowsAndHarvestsAFieldIntoTheOutCrate(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, x == 6 ? Blocks.STONE : Blocks.DIRT);
        BlockPos c = h.absolutePos(CENTER), a = h.absolutePos(new BlockPos(1, 1, 6)), b = h.absolutePos(new BlockPos(6, 1, 10));
        SettlementData.Town town = SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), c, "Wheatley");
        town.districts.paint(DistrictKind.FIELD, a.getX(), a.getZ(), b.getX(), b.getZ(), (x, z) -> true, c.getX(), c.getZ());
        RoleGameTest.workingHours(town);   // the field is tended by day, and the test stands wherever the sun happens to be
        h.setBlock(BOX, Blocks.BARREL);
        BarrelBlockEntity box = (BarrelBlockEntity) h.getBlockEntity(BOX);
        box.setItem(0, new ItemStack(Items.IRON_HOE));
        box.setItem(1, new ItemStack(Items.WHEAT_SEEDS, 40));
        h.setBlock(OUT, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.OUT));
        WorkCrateBlockEntity out = (WorkCrateBlockEntity) h.getBlockEntity(OUT);
        TownspersonEntity farmer = h.spawn(townsperson(), new BlockPos(3, 1, 3));
        farmer.setOutfit("farmer");
        Roles.set(farmer, RoleKind.DISTRICT);
        boolean[] grown = {false};
        h.succeedWhen(() -> {
            if (!grown[0]) {
                sown(h, "sowing the bare field", farmer, out);
                for (int x = 1; x <= 5; x++) {
                    for (int z = 6; z <= 10; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
                }
                grown[0] = true;
                h.assertTrue(false, "the field is sown; now it has grown");
            }
            h.assertTrue(wheat(out) >= 25, "the harvest should be in the out crate, has " + wheat(out) + RoleGameTest.doing(h, farmer));
            sown(h, "sowing it again after the harvest", farmer, out);
        });
    }

    /** Every cell of the field holds wheat; the message says which pass, how many cells do, and what the farmer is at. */
    private static void sown(GameTestHelper h, String pass, TownspersonEntity farmer, WorkCrateBlockEntity out) {
        int wheat = 0, farmland = 0;
        BlockPos first = null;
        for (int x = 1; x <= 5; x++) {
            for (int z = 6; z <= 10; z++) {
                BlockPos p = new BlockPos(x, 1, z);
                if (h.getBlockState(p).is(Blocks.WHEAT)) wheat++;
                else if (first == null) first = p;
                if (h.getBlockState(p.below()).is(Blocks.FARMLAND)) farmland++;
            }
        }
        if (first != null) {
            h.fail(pass + ": expected wheat at " + first.toShortString() + ", got " + h.getBlockState(first) + " (" + wheat
                    + " of 25 cells sown, " + farmland + " tilled, " + wheat(out) + " wheat in the out crate)" + RoleGameTest.doing(h, farmer));
        }
    }
}
