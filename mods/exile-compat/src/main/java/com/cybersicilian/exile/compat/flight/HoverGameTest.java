package com.cybersicilian.exile.compat.flight;

import com.cybersicilian.exile.compat.ExileCompat;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Runs with the real, optional FlightLib and Sable, using the same body and gear on both surfaces. */
@PrefixGameTestTemplate(false)
public final class HoverGameTest {
    private HoverGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID)
    public static void hoverFollowsTheDeckAndStopsAtTheEdge(GameTestHelper h) throws ReflectiveOperationException {
        var level = h.getLevel();
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("create_jetpack:jetpack")).orElseThrow();
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(item));
        h.assertTrue((double) item.getClass().getMethod("elytraBoost").invoke(item) == 0, "boost still active");
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(at, Blocks.IRON_BLOCK.defaultBlockState());
        double x = at.getX() + 0.5, y = at.getY() + 1, z = at.getZ() + 0.5;
        player.setPos(x, y + 7.8, z);
        HoverContext context = context(player);
        h.assertTrue(context.exile$canUseBuilderPack(), "no support below the limit");
        h.assertTrue(Math.abs(context.exile$room() - 0.2) < 1e-5, "wrong distance to top surface");
        var type = context.getClass();
        h.assertTrue(item.getClass().getMethod("heightAboveGroundLimit", type).invoke(item, context) == null,
                "FlightLib still checks a second ground plane");
        double speed = (double) item.getClass().getMethod("verticalSpeed", type).invoke(item, context);
        h.assertTrue(speed > 0 && speed <= 0.11, "full thrust through ceiling");
        player.setPos(x, y + 8.01, z);
        h.assertFalse(context.exile$canUseBuilderPack(), "above the limit");
        h.assertTrue(context.exile$room() == 0, "stale support");
        player.setPos(x + 1, y + 7.8, z);
        h.assertFalse(context.exile$canUseBuilderPack(), "adjacent column granted lift");

        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, at, List.of(at), new BoundingBox3i(at, at));
        h.assertTrue(ship != null, "deck not assembled");
        try {
            player.setPos(x, y + 7.8, z);
            h.assertTrue(context.exile$canUseBuilderPack(), "missing assembled deck");
            h.assertTrue(Math.abs(context.exile$room() - 0.2) < 1e-4, "used the plot altitude");
            player.setPos(x, y + 8.01, z);
            h.assertFalse(context.exile$canUseBuilderPack(), "ship grants a second height allowance");
        } finally {
            ServerSubLevelContainer ships = SubLevelContainer.getContainer(level);
            var plot = ship.getPlot().plotPos;
            var origin = ships.getOrigin();
            ships.removeSubLevel(plot.x - origin.x, plot.z - origin.y, SubLevelRemovalReason.REMOVED);
        }
        h.succeed();
    }

    // FlightLib is bundled by Create Jetpack. Keep the reflective lookup in this optional test only.
    private static HoverContext context(Player player) throws ReflectiveOperationException {
        var api = Class.forName("com.possible_triangle.flightlib.init.FlightApiImpl");
        return (HoverContext) api.getMethod("findJetpack", LivingEntity.class)
                .invoke(api.getField("INSTANCE").get(null), player);
    }
}
