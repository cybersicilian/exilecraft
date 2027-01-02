package com.cybersicilian.exile_core.food.husbandry.abattoir;

import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A body overlapping the floor is not evidence that the animal is in custody. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AbattoirCustodyGameTest {
    private AbattoirCustodyGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "abattoir_custody", timeoutTicks = 100)
    public static void outsideOverlapIsNotStock(GameTestHelper h) {
        var level = h.getLevel();
        MultiblockPattern p = MultiblockTable.INSTANCE.get(Abattoir.ID)
                .map(d -> d.pattern()).orElseThrow(() -> new AssertionError("abattoir definition missing"));
        h.assertTrue(TestMultiblocks.canBuild(p), "abattoir frame blocks missing");
        ItemStack hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()))
                .orElseThrow(() -> new AssertionError("forming hammer missing"));
        var b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        Animal cow = null;
        try {
            TestMultiblocks.build(level, p, controller);
            h.assertTrue(FormService.strike(level, controller.offset(-1, 0, 0),
                    h.makeMockPlayer(GameType.SURVIVAL), hammer) == FormService.Outcome.FORMED, "formation failed");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master))
                throw new AssertionError("master missing");
            AABB floor = Abattoir.floor(master);
            cow = EntityType.COW.create(level);
            if (cow == null) throw new AssertionError("cow missing");
            cow.setNoAi(true);
            cow.moveTo(floor.minX - 0.1, floor.minY, floor.getCenter().z, 0, 0);
            h.assertTrue(level.addFreshEntity(cow), "cow spawn failed");
            h.assertTrue(cow.getBoundingBox().intersects(floor), "fixture must overlap floor");
            h.assertFalse(floor.contains(cow.position()), "fixture must stand outside");
            h.assertFalse(Abattoir.stock(master, level).contains(cow), "outside animal entered custody");
            var outside = Abattoir.kill(master, level, 1, 0);
            h.assertTrue(outside.carcasses() == 0 && cow.isAlive(), "outside animal was killed");
            cow.moveTo(floor.getCenter().x, floor.minY, floor.getCenter().z, 0, 0);
            h.assertTrue(Abattoir.stock(master, level).contains(cow), "inside animal absent from custody");
            var inside = Abattoir.kill(master, level, 1, 0);
            h.assertTrue(inside.carcasses() == 1 && cow.isDeadOrDying(), "inside animal was not processed");
            h.succeed();
        } finally {
            if (cow != null) cow.discard();
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
        }
    }
}
