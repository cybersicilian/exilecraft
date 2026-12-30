package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile.rules.district.WoodlotPlan.Plant;
import com.cybersicilian.exile.rules.work.WorkPriority;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsRoles.Home;
import com.cybersicilian.exile_command.compat.CoreTrees;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class WoodlotGameTest {
    private WoodlotGameTest() {}

    @GameTest(template = "field", batch = "pioneer_trees", timeoutTicks = 200, skyAccess = true)
    public static void paidRenewal(GameTestHelper h) {
        if (!ModList.get().isLoaded("exile_commons")) { h.succeed(); return; }
        var level = h.getLevel();
        var at = new BlockPos(8, 2, 8);
        var p = h.absolutePos(at);
        var home = new Home(UUID.randomUUID(), p);
        var book = new Districts();
        var lot = book.paint(DistrictKind.WOODLOT, p.getX() - 4, p.getZ() - 4, p.getX() + 4, p.getZ() + 4,
                (x,z) -> true, p.getX(), p.getZ()).orElseThrow();
        var worker = h.spawn(EntityType.VILLAGER, at.east());
        worker.setNoAi(true);
        h.setBlock(at.below(), Blocks.DIRT);
        h.setBlock(at, Blocks.AIR);
        var birch = new Plant(p.asLong(), "minecraft:birch_log", false);
        h.assertTrue(lot.renew(birch), "no planting order");
        h.assertTrue(!Planting.matches(birch, new ItemStack(Items.OAK_SAPLING)), "wrong family");
        h.assertTrue(Planting.next(level, lot, home, p).isEmpty() && lot.plantings().size() == 1, "free seed");
        var drop = new ItemEntity(level, p.getX() + 1.5, p.getY(), p.getZ() + 0.5, new ItemStack(Items.BIRCH_SAPLING, 2));
        drop.setNoPickUpDelay();
        level.addFreshEntity(drop);
        book.priority(lot.id, WorkPriority.NORMAL, WorkPriority.OFF);
        h.assertTrue(Planting.next(level, lot, home, p).isEmpty(), "paused");
        book.priority(lot.id, WorkPriority.OFF, WorkPriority.NORMAL);
        var planting = Planting.next(level, lot, home, p).orElseThrow();
        planting.harvest = new Harvest(home, Optional.empty());
        h.assertTrue(planting.stroke(level, worker) == DistrictJob.Stroke.MORE && planting.harvest.pack.size() == 1,
                "did not pick up one sapling");
        h.assertTrue(planting.stroke(level, worker) == DistrictJob.Stroke.LAST && planting.harvest.pack.isEmpty()
                && drop.getItem().getCount() == 1 && level.getBlockState(p).is(Blocks.BIRCH_SAPLING)
                && lot.plantings().isEmpty(), "did not spend exactly one sapling");
        h.assertTrue(planting.stroke(level, worker) == DistrictJob.Stroke.NONE && drop.getItem().getCount() == 1, "double pay");
        if (ModList.get().isLoaded("dynamictrees") && ModList.get().isLoaded("exile_core")) {
            var rooty = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("dynamictrees:rooty_dirt"));
            var branch = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("dynamictrees:birch_branch"));
            var seed = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("dynamictrees:birch_seed")));
            var radius = (IntegerProperty) branch.getStateDefinition().getProperty("radius");
            h.setBlock(at.below(), rooty);
            for (int i = 0; i < 5; i++) h.setBlock(at.above(i), branch.defaultBlockState().setValue(radius, 8));
            h.setBlock(at.above(5), branch.defaultBlockState().setValue(radius, 1));
            var top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
            // Thin twigs do not block movement. The height map sees the last solid section of trunk.
            h.assertTrue(level.getBlockState(top.below()).is(branch) && top.getY() > p.getY() && top.getY() <= p.getY() + 6,
                    "test canopy masked by " + level.getBlockState(top.below()) + " at " + top);
            var tree = CoreTrees.inspect(level, p, q -> true, 256);
            h.assertTrue(tree.isPresent(), "native survey failed at " + p + " on " + level.getBlockState(p.below())
                    + " stem " + level.getBlockState(p) + " radius " + CoreTrees.radius(level.getBlockState(p))
                    + " log " + com.cybersicilian.exile_core.compat.TreeWork.timber(level.getBlockState(p))
                    + " root " + com.cybersicilian.exile_core.compat.TreeWork.root(level, p));
            h.assertTrue(CoreTrees.inspect(level, p, q -> !q.equals(p.above(2)), 256).isEmpty(), "partial tree accepted");
            var stock = Felling.timber(level, lot, 100);
            h.assertTrue(stock.getOrDefault("birch", 0) == 5, "expected five logs in stand " + stock + " survey " + tree);
            Prospecting.failed(level, lot, p);
            h.assertTrue(Felling.next(level, lot, 1, p, p).isEmpty(), "retried unreachable tree");
            var copy = new Districts().paint(DistrictKind.WOODLOT, p.getX() - 4, p.getZ() - 4, p.getX() + 4, p.getZ() + 4,
                    (x,z) -> true, p.getX(), p.getZ()).orElseThrow();
            var cut = Felling.next(level, copy, 1, p, p).orElseThrow();
            cut.harvest = new Harvest(home, Optional.empty());
            for (int i = 0; i < 8 && cut.units == 0; i++) cut.stroke(level, worker);
            long logs = cut.harvest.pack.stream().filter(s -> s.is(Items.BIRCH_LOG)).mapToLong(ItemStack::getCount).sum();
            h.assertTrue(cut.units == 1 && logs > 0 && !level.getBlockState(p).is(branch), "native harvest " + cut.made);
            h.assertTrue(cut.stroke(level, worker) == DistrictJob.Stroke.NONE && Felling.timber(level, copy, 100).isEmpty(),
                    "tree charged twice");
            h.setBlock(at.below(), Blocks.DIRT);
            h.setBlock(at, Blocks.AIR);
            var nativeTree = new Plant(p.asLong(), "minecraft:birch_log", true);
            h.assertTrue(!Planting.matches(nativeTree, new ItemStack(Items.BIRCH_SAPLING))
                    && Planting.plant(level, nativeTree, seed) && !level.isEmptyBlock(p), "provider seed failed");
        }
        h.succeed();
    }
}
