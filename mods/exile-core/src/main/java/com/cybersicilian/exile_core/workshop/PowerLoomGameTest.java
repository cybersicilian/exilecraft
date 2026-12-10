package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.station.StationLadder;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.FormedStress;
import com.cybersicilian.exile_core.crafting.tier.StationLadders;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The power loom's done criteria (#2300): built from its own file and struck with a forming hammer, it forms; the loom
 * table set against it counts it as its tier 4 part ({@code formed:exile_core:power_loom}, textile.json); string loads on
 * the warp (an iron ingot doesn't); a pass with no drive weaves nothing and a pass at 64 RPM weaves a bolt of wool onto
 * the cloth beam; an empty hand takes it; breaking the frame unforms it, keeps the shaft and drops the warp's yarn. The
 * drive is given to the pass directly, as Create's speed has its own tests. Without Create, Chipped or a hammer the test
 * passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PowerLoomGameTest {
    private PowerLoomGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "power_loom", timeoutTicks = 100)
    public static void aPowerLoomFormsWeavesAndUnforms(GameTestHelper h) {
        Block table = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("chipped", "loom_table"));
        if (!FormGameTest.placeable(PowerLoom.ID) || table == Blocks.AIR) {
            ExileCore.LOGGER.warn("Power loom GameTest skipped: {} not placeable here, or no Chipped loom table", PowerLoom.ID);
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        FormedBehaviour loom = FormBehaviours.of(PowerLoom.ID).orElseThrow(() -> new AssertionError("no power loom behaviour"));
        FormGameTest.Frame f = FormGameTest.build(h, PowerLoom.ID, FormGameTest.hammer());
        BlockPos station = f.controller().south();   // the loom table against the frame's front
        try {
            h.setBlock(station, table);
            StationLadder textile = StationLadders.INSTANCE.family("textile").orElseThrow(() -> new AssertionError("no textile ladder"));
            String part = StationTiers.FORMED + PowerLoom.ID;
            h.assertTrue(textile.tier(textile.top()).parts().contains(part), "the textile ladder's top tier names the power loom");
            h.assertFalse(StationTiers.kinds(level, h.absolutePos(station), textile).contains(part), "an unformed frame is no power loom");
            h.assertTrue(FormGameTest.strike(h, f) == FormService.Outcome.FORMED, "the power loom didn't form");
            h.assertTrue(StationTiers.kinds(level, h.absolutePos(station), textile).contains(part), "the formed loom is the loom table's part");

            BlockPos controller = h.absolutePos(f.controller());
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the frame");
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            BlockPos warp = controller.west(), cloth = controller.east(), shaft = controller.north();
            ItemStack iron = new ItemStack(Items.IRON_INGOT, 4);
            loom.use(master, PowerLoom.WARP, player, InteractionHand.MAIN_HAND, iron, hit(warp));
            h.assertTrue(iron.getCount() == 4, "the warp takes no iron");
            ItemStack string = new ItemStack(Items.STRING, 6);
            loom.use(master, PowerLoom.WARP, player, InteractionHand.MAIN_HAND, string, hit(warp));
            h.assertTrue(string.isEmpty(), "string loads on the warp");

            h.assertTrue(PowerLoom.pass(master, 0f, 1) == 0, "no drive, no weaving");
            h.assertTrue(PowerLoom.pass(master, 64f, 1) == 1, "a pass at 64 RPM weaves the one bolt six string make");
            FormedStock s = PowerLoom.stock(master);
            h.assertTrue(s.count() == 2 && s.table().get(0).is(Items.WHITE_WOOL), "four string become a bolt of white wool on the cloth beam");
            PowerLoom.INSTANCE.serverTick(master);
            h.assertTrue(FormedStress.at(level, shaft) == 0f, "two string are no bolt: the shaft carries no load");

            loom.use(master, PowerLoom.CLOTH, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, hit(cloth));
            h.assertTrue(player.getInventory().items.stream().anyMatch(i -> i.is(Items.WHITE_WOOL)), "an empty hand takes the cloth");

            level.destroyBlock(warp, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking the warp beam unforms the loom");
            h.assertTrue(level.getBlockState(shaft).is(BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:shaft"))), "the shaft stays");
            int yarn = level.getEntitiesOfClass(ItemEntity.class, new AABB(controller).inflate(3)).stream()
                    .filter(e -> e.getItem().is(Items.STRING)).mapToInt(e -> e.getItem().getCount()).sum();
            h.assertTrue(yarn == 2, "the warp's yarn drops");
            h.succeed();
        } finally {
            h.setBlock(station, Blocks.AIR);
            FormGameTest.clear(h, f);
        }
    }

    private static BlockHitResult hit(BlockPos at) {
        return new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
    }
}
