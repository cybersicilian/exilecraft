package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Woodlots (docs/plans/districts.md D2, #2444): a woodcutter takes the axe kept in the woodlot, fells the grown trees
 * that grew there and plants their saplings on the stumps; a young tree and a log wall a player built stand.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class WoodlotGameTest {
    private static final BlockPos CENTER = new BlockPos(6, 1, 6), STORES = new BlockPos(6, 1, 4);
    private static final BlockPos OAK_A = new BlockPos(3, 1, 9), OAK_B = new BlockPos(8, 1, 9), YOUNG = new BlockPos(5, 1, 10);
    private static final BlockPos AXE_BOX = new BlockPos(1, 1, 8);
    private static final BlockPos[] WALL = {new BlockPos(5, 1, 11), new BlockPos(6, 1, 11), new BlockPos(5, 2, 11), new BlockPos(6, 2, 11)};

    private WoodlotGameTest() {
    }

    @SuppressWarnings("unchecked")
    private static EntityType<TownspersonEntity> townsperson() {
        return (EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("exile_commons:townsperson"));
    }

    /** A trunk of four oak logs, capped and ringed with leaves that grew there. */
    private static void oak(GameTestHelper h, BlockPos stump) {
        for (int y = 0; y < 4; y++) h.setBlock(stump.above(y), Blocks.OAK_LOG);
        BlockPos top = stump.above(3);
        var leaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
        for (BlockPos p : new BlockPos[] {top.north(), top.south(), top.east(), top.west(), top.above()}) h.setBlock(p, leaf);
    }

    @GameTest(template = "field", timeoutTicks = 1200, skyAccess = true)
    public static void aWoodcutterFellsAndReplantsTheGrownOaks(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.DIRT);
        BlockPos c = h.absolutePos(CENTER), a = h.absolutePos(new BlockPos(1, 1, 7)), b = h.absolutePos(new BlockPos(10, 1, 11));
        SettlementData.Town town = SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), c, "Stumpton");
        RoleGameTest.workingHours(town);  // a daytime task, independent of the preceding batch's finishing hour
        town.districts.paint(DistrictKind.WOODLOT, a.getX(), a.getZ(), b.getX(), b.getZ(), (x, z) -> true, c.getX(), c.getZ());
        h.setBlock(STORES, Blocks.BARREL);
        ((BarrelBlockEntity) h.getBlockEntity(STORES)).setItem(0, new ItemStack(Items.OAK_SAPLING, 2));
        h.setBlock(AXE_BOX, Blocks.BARREL);
        ((BarrelBlockEntity) h.getBlockEntity(AXE_BOX)).setItem(0, new ItemStack(Items.IRON_AXE));
        oak(h, OAK_A);
        oak(h, OAK_B);
        h.setBlock(YOUNG, Blocks.OAK_SAPLING);
        for (BlockPos p : WALL) h.setBlock(p, Blocks.OAK_LOG);
        TownspersonEntity cutter = h.spawn(townsperson(), new BlockPos(3, 1, 5));
        cutter.setOutfit("woodcutter");
        Roles.set(cutter, RoleKind.DISTRICT);
        h.succeedWhen(() -> {
            for (BlockPos stump : new BlockPos[] {OAK_A, OAK_B}) {
                h.assertBlockPresent(Blocks.OAK_SAPLING, stump);
                for (int y = 1; y < 4; y++) h.assertBlockNotPresent(Blocks.OAK_LOG, stump.above(y));
            }
            h.assertBlockPresent(Blocks.OAK_SAPLING, YOUNG);
            for (BlockPos p : WALL) h.assertBlockPresent(Blocks.OAK_LOG, p);
        });
    }
}
