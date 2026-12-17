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
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Pastures (docs/plans/districts.md D7, #2449): a shepherd closes the pen's last gaps (a fence and the gate on the
 * town's side) from the stores, then breeds its four sheep up to the pasture's head count (49 cells hold 6) with the
 * wheat kept there, and shears them.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class PastureGameTest {
    private static final BlockPos CENTER = new BlockPos(10, 1, 6), STORES = new BlockPos(10, 1, 10), BOX = new BlockPos(2, 1, 5);
    private static final BlockPos GATE = new BlockPos(8, 1, 6), GAP = new BlockPos(2, 1, 8);

    private PastureGameTest() {
    }

    @SuppressWarnings("unchecked")
    private static EntityType<TownspersonEntity> townsperson() {
        return (EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("exile_commons:townsperson"));
    }

    @GameTest(template = "field", timeoutTicks = 2400, skyAccess = true)
    public static void aShepherdFencesBreedsAndShearsAFlock(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.GRASS_BLOCK);
        BlockPos c = h.absolutePos(CENTER), a = h.absolutePos(new BlockPos(2, 1, 2)), b = h.absolutePos(new BlockPos(8, 1, 8));
        SettlementData.Town town = SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), c, "Ewesby");
        town.districts.paint(DistrictKind.PASTURE, a.getX(), a.getZ(), b.getX(), b.getZ(), (x, z) -> true, c.getX(), c.getZ());
        for (int i = 2; i <= 8; i++) {
            for (BlockPos p : new BlockPos[] {new BlockPos(i, 1, 2), new BlockPos(i, 1, 8), new BlockPos(2, 1, i), new BlockPos(8, 1, i)}) {
                if (!p.equals(GATE) && !p.equals(GAP) && !p.equals(BOX)) h.setBlock(p, Blocks.OAK_FENCE);
            }
        }
        h.setBlock(BOX, Blocks.BARREL);
        BarrelBlockEntity box = (BarrelBlockEntity) h.getBlockEntity(BOX);
        box.setItem(0, new ItemStack(Items.SHEARS));
        box.setItem(1, new ItemStack(Items.WHEAT, 16));
        h.setBlock(STORES, Blocks.BARREL);
        BarrelBlockEntity stores = (BarrelBlockEntity) h.getBlockEntity(STORES);
        stores.setItem(0, new ItemStack(Items.OAK_FENCE, 1));
        stores.setItem(1, new ItemStack(Items.OAK_FENCE_GATE, 1));
        for (BlockPos p : new BlockPos[] {new BlockPos(4, 1, 4), new BlockPos(6, 1, 4), new BlockPos(4, 1, 6), new BlockPos(6, 1, 6)}) {
            h.spawn(EntityType.SHEEP, p);
        }
        TownspersonEntity shepherd = h.spawn(townsperson(), new BlockPos(11, 1, 6));
        shepherd.setOutfit("shepherd");
        Roles.set(shepherd, RoleKind.DISTRICT);
        h.succeedWhen(() -> {
            h.assertBlockPresent(Blocks.OAK_FENCE, GAP);
            h.assertBlockPresent(Blocks.OAK_FENCE_GATE, GATE);
            int sheep = h.getEntities(EntityType.SHEEP).size();
            h.assertTrue(sheep >= 6, "the flock should be bred to 6, has " + sheep + h.getEntities(EntityType.SHEEP).stream()
                    .map(e -> (net.minecraft.world.entity.animal.Sheep) e).map(s -> "; at " + h.relativePos(s.blockPosition()).toShortString() + " age "
                            + s.getAge() + (s.isInLove() ? " in love" : "") + (com.cybersicilian.exile_command.compat.CoreWork.fed(s) ? " fed" : "")).toList()
                    + ", wheat left " + RoleGameTest.count(box, Items.WHEAT) + RoleGameTest.doing(h, shepherd));
            int wool = h.getEntities(EntityType.ITEM).stream().map(ItemEntity::getItem)
                    .filter(s -> s.is(ItemTags.WOOL)).mapToInt(ItemStack::getCount).sum();
            long shorn = h.getEntities(EntityType.SHEEP).stream().filter(Sheep::isSheared).count();
            h.assertTrue(wool >= 4 || shorn >= 4, "the four ewes should have been shorn, wool " + wool + ", shorn " + shorn);
        });
    }
}
