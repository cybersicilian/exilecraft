package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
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
 * District pegs (#2466): a field pegged to beetroot sows only beetroot though wheat seed lies beside it, and a woodlot
 * pegged to spruce replants a felled oak's stump with a spruce sapling.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class PegGameTest {
    private static final BlockPos CENTER = new BlockPos(6, 1, 6), BOX = new BlockPos(6, 1, 7), OAK = new BlockPos(3, 1, 9);

    private PegGameTest() {
    }

    @SuppressWarnings("unchecked")
    private static EntityType<TownspersonEntity> townsperson() {
        return (EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("exile_commons:townsperson"));
    }

    /** A town with one district of {@code kind} over x 1-5, z 6-10, pegged to {@code peg}, and a barrel at {@link #BOX}. */
    private static BarrelBlockEntity district(GameTestHelper h, String name, DistrictKind kind, String peg) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, x == 6 ? Blocks.STONE : Blocks.DIRT);
        BlockPos c = h.absolutePos(CENTER), a = h.absolutePos(new BlockPos(1, 1, 6)), b = h.absolutePos(new BlockPos(6, 1, 10));
        SettlementData.Town town = SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), c, name);
        Districts.District d = town.districts.paint(kind, a.getX(), a.getZ(), b.getX(), b.getZ(), (x, z) -> true, c.getX(), c.getZ())
                .orElseThrow();
        town.districts.peg(d.id, peg);
        RoleGameTest.workingHours(town);   // district hands work by day, and the test stands wherever the sun happens to be
        h.setBlock(BOX, Blocks.BARREL);
        return (BarrelBlockEntity) h.getBlockEntity(BOX);
    }

    private static TownspersonEntity hand(GameTestHelper h, String outfit) {
        TownspersonEntity hand = h.spawn(townsperson(), new BlockPos(3, 1, 3));
        hand.setOutfit(outfit);
        Roles.set(hand, RoleKind.DISTRICT);
        return hand;
    }

    @GameTest(template = "field", timeoutTicks = 2400, skyAccess = true)
    public static void aFieldPeggedToBeetrootSowsOnlyBeetroot(GameTestHelper h) {
        BarrelBlockEntity box = district(h, "Beetby", DistrictKind.FIELD, "minecraft:beetroot_seeds");
        box.setItem(0, new ItemStack(Items.IRON_HOE));
        box.setItem(1, new ItemStack(Items.WHEAT_SEEDS, 40));
        box.setItem(2, new ItemStack(Items.BEETROOT_SEEDS, 40));
        hand(h, "farmer");
        h.succeedWhen(() -> {
            for (int x = 1; x <= 5; x++) for (int z = 6; z <= 10; z++) h.assertBlockPresent(Blocks.BEETROOTS, new BlockPos(x, 1, z));
        });
    }

    @GameTest(template = "field", timeoutTicks = 1200, skyAccess = true)
    public static void aWoodlotPeggedToSpruceReplantsAnOakStumpWithSpruce(GameTestHelper h) {
        BarrelBlockEntity box = district(h, "Sprucewick", DistrictKind.WOODLOT, "minecraft:spruce_sapling");
        box.setItem(0, new ItemStack(Items.IRON_AXE));
        box.setItem(1, new ItemStack(Items.SPRUCE_SAPLING, 2));
        for (int y = 0; y < 4; y++) h.setBlock(OAK.above(y), Blocks.OAK_LOG);
        BlockPos top = OAK.above(3);
        var leaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
        for (BlockPos p : new BlockPos[] {top.north(), top.south(), top.east(), top.west(), top.above()}) h.setBlock(p, leaf);
        TownspersonEntity cutter = hand(h, "woodcutter");
        h.succeedWhen(() -> {
            if (!h.getBlockState(OAK).is(Blocks.SPRUCE_SAPLING)) {
                int logs = 0;
                for (int y = 0; y < 4; y++) if (h.getBlockState(OAK.above(y)).is(Blocks.OAK_LOG)) logs++;
                h.fail("the oak's stump should hold a spruce sapling, holds " + h.getBlockState(OAK) + " (" + logs
                        + " of 4 logs stand, the box holds " + RoleGameTest.count(box, Items.SPRUCE_SAPLING) + " spruce saplings and "
                        + RoleGameTest.count(box, Items.IRON_AXE) + " axes)" + RoleGameTest.doing(h, cutter));
            }
        });
    }
}
