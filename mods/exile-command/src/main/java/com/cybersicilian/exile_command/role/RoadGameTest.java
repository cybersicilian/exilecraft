package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.compat.RampsCompat;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Roads (docs/plans/districts.md D4, #2446): a mason paves a 20-block road, three wide, over a 2-block rise, cutting
 * and filling it to a ramp's slope, with Exile Ramps' units up the climbs, from the stores' cobblestone and stairs.
 * (Charting needs Via Romana, which the test run doesn't load; {@code CommonsDistricts.chart} is called as it ends.)
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class RoadGameTest {
    private static final BlockPos CENTER = new BlockPos(12, 3, 1), STORES = new BlockPos(12, 3, 0), BOX = new BlockPos(20, 3, 5);
    private static final int Z = 4, FROM = 1, TO = 20, RISE = 10;

    private RoadGameTest() {
    }

    @SuppressWarnings("unchecked")
    private static EntityType<TownspersonEntity> townsperson() {
        return (EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("exile_commons:townsperson"));
    }

    /** The highest road surface block in the column at (x, Z), or -1. */
    private static int surfaceY(GameTestHelper h, int x, Block surface) {
        for (int y = 5; y >= 0; y--) if (h.getBlockState(new BlockPos(x, y, Z)).is(surface)) return y;
        return -1;
    }

    /** Each column's top block's height along the road's middle: paved bare, with "r" where a ramp stands on it, "-" unpaved. */
    private static String profile(GameTestHelper h, Block surface) {
        StringBuilder out = new StringBuilder(", road ");
        for (int x = FROM; x <= TO; x++) {
            int y = surfaceY(h, x, surface);
            out.append(y < 0 ? "-" : y + (RampsCompat.isRamp(h.getBlockState(new BlockPos(x, y + 1, Z))) ? "r" : "")).append(' ');
        }
        return out.toString();
    }

    @GameTest(template = "lane", timeoutTicks = 6000, skyAccess = true, batch = "road")
    public static void aMasonPavesARoadOverARiseWithARamp(GameTestHelper h) {
        for (int x = 0; x < 24; x++) {
            for (int z = 0; z < 8; z++) {
                h.setBlock(x, 0, z, x < RISE ? Blocks.GRASS_BLOCK : Blocks.DIRT);
                if (x >= RISE) {
                    h.setBlock(x, 1, z, Blocks.DIRT);
                    h.setBlock(x, 2, z, Blocks.GRASS_BLOCK);
                }
            }
        }
        // Off the lane a mason stands in the next test's town, or on its roof, and has no road there to pave.
        com.cybersicilian.exile_command.role.growth.RaiseGameTest.fence(h, BlockPos.ZERO, new BlockPos(23, 0, 7));
        BlockPos c = h.absolutePos(CENTER), a = h.absolutePos(new BlockPos(FROM, 0, Z)), b = h.absolutePos(new BlockPos(TO, 0, Z));
        SettlementData.Town town = SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), c, "Paveton");
        town.districts.road(List.of(new int[] {a.getX(), a.getZ()}, new int[] {b.getX(), b.getZ()}), 3, (x, z) -> true, c.getX(), c.getZ());
        RoleGameTest.workingHours(town);   // the road is paved by day, and the test stands wherever the sun happens to be
        h.setBlock(STORES, Blocks.BARREL);
        BarrelBlockEntity stores = (BarrelBlockEntity) h.getBlockEntity(STORES);
        stores.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
        stores.setItem(1, new ItemStack(Items.COBBLESTONE, 64));
        stores.setItem(2, new ItemStack(Items.COBBLESTONE_STAIRS, 16));
        h.setBlock(BOX, Blocks.BARREL);
        ((BarrelBlockEntity) h.getBlockEntity(BOX)).setItem(0, new ItemStack(Items.IRON_SHOVEL));
        TownspersonEntity mason = h.spawn(townsperson(), new BlockPos(1, 1, 1));
        mason.setOutfit("mason");
        Roles.set(mason, RoleKind.DISTRICT);
        Block surface = CommonsDistricts.roadSurface().getBlock();
        h.succeedWhen(() -> {
            if (h.getTick() % 200 == 0) {
                net.minecraft.world.level.pathfinder.Path path = mason.getNavigation().createPath(h.absolutePos(BOX), 2);
                com.mojang.logging.LogUtils.getLogger().info("road: tick {}{} on {} in {}, can walk to the box {}", h.getTick(),
                        RoleGameTest.doing(h, mason), h.getLevel().getBlockState(mason.blockPosition().below()), h.getLevel().getBlockState(mason.blockPosition()),
                        (path == null ? "no path" : path.canReach() + ", ends at " + h.relativePos(path.getEndNode().asBlockPos())) + profile(h, surface));
            }
            int ramps = 0;
            for (int x = FROM; x <= TO; x++) {
                int y = surfaceY(h, x, surface);
                if (y < 0) {
                    int paved = 0;
                    for (int k = FROM; k <= TO; k++) if (surfaceY(h, k, surface) >= 0) paved++;
                    h.fail("the road should be paved at x " + x + " (" + paved + " of " + (TO - FROM + 1) + " columns paved with "
                            + surface + ", the stores hold " + RoleGameTest.count(stores, Items.COBBLESTONE) + " cobblestone)"
                            + RoleGameTest.doing(h, mason));
                }
                if (x > FROM) h.assertTrue(Math.abs(y - surfaceY(h, x - 1, surface)) <= 1, "no step over one block at x " + x);
                if (RampsCompat.isRamp(h.getBlockState(new BlockPos(x, y + 1, Z)))) ramps++;
            }
            h.assertTrue(surfaceY(h, FROM, surface) <= 1 && surfaceY(h, TO, surface) >= 1, "the road should climb the rise");
            h.assertTrue(!RampsCompat.loaded() || ramps >= 8, "two ramps should take it up, has " + ramps + " ramp cells");
        });
    }
}
