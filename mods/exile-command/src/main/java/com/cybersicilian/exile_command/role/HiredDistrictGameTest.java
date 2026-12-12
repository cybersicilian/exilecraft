package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.role.work.DistrictHand;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.work.WorkCrateBlock;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.WorkRegistry;
import java.util.UUID;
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
 * Hired district hands (#2465): a builder ordered onto a woodlot (the WORK order on district ground) is paid from the
 * woodlot's in crate and fells its grown oak; with no coins there the builder waits unpaid and the oak stands.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class HiredDistrictGameTest {
    private static final BlockPos CENTER = new BlockPos(6, 1, 6), OAK = new BlockPos(5, 1, 9), AXE_BOX = new BlockPos(1, 1, 8);
    private static final BlockPos IN = new BlockPos(9, 1, 8), CLICKED = new BlockPos(7, 1, 10);

    private HiredDistrictGameTest() {
    }

    @SuppressWarnings("unchecked")
    private static EntityType<TownspersonEntity> townsperson() {
        return (EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("exile_commons:townsperson"));
    }

    /** A woodlot with an axe, an oak and an in crate holding {@code purse}; the builder on the town's books, hired onto it. */
    private static TownspersonEntity hire(GameTestHelper h, String name, ItemStack... purse) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.DIRT);
        BlockPos c = h.absolutePos(CENTER), a = h.absolutePos(new BlockPos(1, 1, 7)), b = h.absolutePos(new BlockPos(10, 1, 11));
        SettlementData.Town town = SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), c, name);
        town.districts.paint(DistrictKind.WOODLOT, a.getX(), a.getZ(), b.getX(), b.getZ(), (x, z) -> true, c.getX(), c.getZ());
        h.setBlock(AXE_BOX, Blocks.BARREL);
        ((BarrelBlockEntity) h.getBlockEntity(AXE_BOX)).setItem(0, new ItemStack(Items.IRON_AXE));
        h.setBlock(IN, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.IN));
        WorkCrateBlockEntity crate = (WorkCrateBlockEntity) h.getBlockEntity(IN);
        for (int i = 0; i < purse.length; i++) crate.worker().setStackInSlot(i, purse[i]);
        for (int y = 0; y < 4; y++) h.setBlock(OAK.above(y), Blocks.OAK_LOG);
        var leaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1);
        BlockPos top = OAK.above(3);
        for (BlockPos p : new BlockPos[] {top.north(), top.south(), top.east(), top.west(), top.above()}) h.setBlock(p, leaf);
        TownspersonEntity builder = h.spawn(townsperson(), new BlockPos(3, 1, 5));
        builder.setOutfit("builder");
        Townsperson p = new Townsperson(builder.getUUID(), null);
        p.profession = "builder";
        town.settlement.people.add(p);
        BlockPos target = h.absolutePos(CLICKED);
        BlockPos pay = DistrictHand.hiring(h.getLevel(), target).orElse(null);
        if (pay == null || !pay.equals(h.absolutePos(IN).above())) {
            h.fail("The woodlot's in crate should pay a hand hired there, got " + pay);
            return builder;
        }
        Roles.hireForDistrict(builder, target, pay, UUID.randomUUID());
        return builder;
    }

    @GameTest(template = "field", timeoutTicks = 1200, skyAccess = true)
    public static void aPaidBuilderHiredOntoAWoodlotFellsItsOak(GameTestHelper h) {
        TownspersonEntity builder = hire(h, "Hireby", new ItemStack(CommonsRegistries.coin(Coins.Kind.SAPPHIRE)));
        h.succeedWhen(() -> {
            h.assertTrue(Roles.role(builder) == RoleKind.DISTRICT, "the builder should be a district hand, is " + Roles.role(builder));
            for (int y = 1; y < 4; y++) h.assertBlockNotPresent(Blocks.OAK_LOG, OAK.above(y));
        });
    }

    @GameTest(template = "field", timeoutTicks = 200, skyAccess = true)
    public static void anUnpaidHiredHandWaitsAndTheOakStands(GameTestHelper h) {
        TownspersonEntity builder = hire(h, "Stintby");
        h.runAfterDelay(120, () -> {
            if (Roles.task(builder) != Task.UNPAID) {
                h.fail("With no coins in the in crate the hand should wait unpaid, is " + Roles.task(builder));
            } else {
                for (int y = 0; y < 4; y++) h.assertBlockPresent(Blocks.OAK_LOG, OAK.above(y));
                h.succeed();
            }
        });
    }
}
