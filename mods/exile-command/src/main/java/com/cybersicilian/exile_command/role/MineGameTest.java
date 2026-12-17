package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.PitPlan;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.RampsCompat;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Open-pit mines (docs/plans/districts.md D1, #2443): a miner with the pick kept on the rim digs a 9x9 pit 4 benches
 * deep (as deep as nine cells' rings go) with its ramp laid from the stores' stairs, and seals the water met under its
 * floor; a miner with no pick to take waits and says so.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class MineGameTest {
    /** The stone runs y 0-5, so the ground's top (layer 0) is y 5 and four benches reach down to y 2. */
    private static final int GROUND = 5;
    private static final BlockPos CENTER = new BlockPos(10, 6, 10), STORES = new BlockPos(10, 6, 11), PICK = new BlockPos(9, 6, 5);
    private static final BlockPos SPRING = new BlockPos(5, 1, 5);

    private MineGameTest() {
    }

    @SuppressWarnings("unchecked")
    private static EntityType<TownspersonEntity> townsperson() {
        return (EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("exile_commons:townsperson"));
    }

    /** Stone ground, a town beside it, the pit painted over x 1-9, z 1-9, the stores' stairs and torches, and a miner. */
    private static TownspersonEntity mine(GameTestHelper h, String name) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) for (int y = 0; y <= GROUND; y++) h.setBlock(x, y, z, Blocks.STONE);
        h.setBlock(SPRING, Blocks.WATER);
        BlockPos c = h.absolutePos(CENTER), a = h.absolutePos(new BlockPos(1, 1, 1)), b = h.absolutePos(new BlockPos(9, 1, 9));
        SettlementData.Town town = SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), c, name);
        town.districts.paint(DistrictKind.MINE, a.getX(), a.getZ(), b.getX(), b.getZ(), (x, z) -> true, c.getX(), c.getZ());
        RoleGameTest.workingHours(town);   // the pit is dug by day, and the test stands wherever the sun happens to be
        h.setBlock(STORES, Blocks.BARREL);
        BarrelBlockEntity stores = (BarrelBlockEntity) h.getBlockEntity(STORES);
        stores.setItem(0, new ItemStack(Items.COBBLESTONE_STAIRS, 8));
        stores.setItem(1, new ItemStack(Items.TORCH, 4));
        TownspersonEntity miner = h.spawn(townsperson(), new BlockPos(10, 6, 8));
        miner.setOutfit("miner");
        Roles.set(miner, RoleKind.DISTRICT);
        return miner;
    }

    // A batch of its own: hands of the tests beside it draw on the same stores, and the pit needs all its stairs.
    @GameTest(template = "field", timeoutTicks = 8000, skyAccess = true, batch = "mine_pit")
    public static void aMinerDigsAPitWithItsRampAndSealsTheWater(GameTestHelper h) {
        TownspersonEntity miner = mine(h, "Deepdale");
        h.setBlock(PICK, Blocks.BARREL);
        ((BarrelBlockEntity) h.getBlockEntity(PICK)).setItem(0, new ItemStack(Items.IRON_PICKAXE));
        BlockPos a = h.absolutePos(new BlockPos(1, GROUND, 1)), b = h.absolutePos(new BlockPos(9, GROUND, 9));
        List<PitPlan.Step> plan = PitPlan.plan(a.getX(), a.getZ(), b.getX(), b.getZ(), 6);
        Set<BlockPos> ramps = new HashSet<>();
        for (PitPlan.Step s : plan) if (s.ramp()) ramps.add(new BlockPos(s.x(), a.getY() - s.layer(), s.z()));
        h.succeedWhen(() -> {
            for (PitPlan.Step s : plan) {
                BlockPos p = new BlockPos(s.x(), a.getY() - s.layer(), s.z());
                if (ramps.contains(p)) {
                    h.assertTrue(!RampsCompat.loaded() || RampsCompat.isRamp(h.getLevel().getBlockState(p)),
                            "a ramp cell should hold a ramp at " + RoleGameTest.rel(h, p).toShortString() + RoleGameTest.doing(h, miner));
                } else {
                    h.assertTrue(h.getLevel().getBlockState(p).isAir(), "the pit should be dug out at " + RoleGameTest.rel(h, p).toShortString()
                            + " (layer " + s.layer() + "), holds " + h.getLevel().getBlockState(p) + RoleGameTest.doing(h, miner));
                }
            }
            h.assertBlockPresent(Blocks.COBBLESTONE, SPRING);
        });
    }

    @GameTest(template = "field", timeoutTicks = 200, skyAccess = true)
    public static void aMinerWithNoPickWaitsAndSaysSo(GameTestHelper h) {
        TownspersonEntity miner = mine(h, "Pickless");
        h.succeedWhen(() -> {
            h.assertTrue(Roles.task(miner) == Task.WAITING_FOR_MATERIALS, "the miner should wait for a pick, is " + Roles.task(miner)
                    + RoleGameTest.doing(h, miner));
            h.assertBlockPresent(Blocks.STONE, new BlockPos(5, GROUND, 5));
        });
    }
}
