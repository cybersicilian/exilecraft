package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces.Charge;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.world.RoomClimates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class InfinityGameTest {
    private static final ResourceLocation WINTER = ResourceLocation.parse("exile_core:winterheart");
    private static final ResourceLocation INGOT = ResourceLocation.parse("avaritia:infinity_ingot");
    private static final ResourceLocation FROST = ResourceLocation.parse("exile_frontier:frostmaw_core");
    private static final ResourceLocation SINGULARITY = ResourceLocation.parse("avaritia:singularity");

    private InfinityGameTest() {}

    private static ItemStack item(ResourceLocation id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(id));
    }

    private static BlockPos port(FormedMasterBlockEntity master, String part) {
        return master.worldPos(master.layout().cellsOf(part).getFirst());
    }

    private static FormedMasterBlockEntity form(GameTestHelper h, FormGameTest.Frame frame) {
        h.assertTrue(FormGameTest.strike(h, frame) == FormService.Outcome.FORMED, "the frame forms");
        return (FormedMasterBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(frame.controller()));
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "infinity")
    public static void winterheartRequiresBothSocketsAndReturnsTheIngot(GameTestHelper h) {
        if (!FormGameTest.placeable(WINTER) || item(INGOT).isEmpty() || item(FROST).isEmpty()) {
            h.succeed();
            return;
        }
        var frame = FormGameTest.build(h, WINTER, FormGameTest.hammer());
        var level = h.getLevel();
        try {
            var master = form(h, frame);
            ServerPlayer operator = h.makeMockServerPlayerInLevel();
            operator.setGameMode(GameType.SURVIVAL);
            operator.getInventory().selected = 8;
            BlockPos center = master.controllerPos();
            FormGameTest.useOn(level, port(master, "infinity"), operator, item(INGOT));
            h.assertTrue(!InfinityField.contains(level, center, "winterheart"), "ingot alone cannot freeze");
            FormGameTest.useOn(level, port(master, "relic"), operator, item(FROST));
            h.assertTrue(RoomClimates.outdoor(level, center).celsius() == -12, "the cold reaches the climate reader");
            h.assertTrue(!InfinityField.contains(level, center.east(9), "winterheart"), "initial radius is eight");
            FormGameTest.handOn(level, center, operator);
            h.assertTrue(InfinityField.contains(level, center.east(16), "winterheart"), "the dial extends the field");
            FormGameTest.handOn(level, port(master, "infinity"), operator);
            h.assertTrue(!InfinityField.contains(level, center, "winterheart"), "withdrawal stops it immediately");
            h.assertTrue(operator.getInventory().countItem(item(INGOT).getItem()) == 1, "one ingot returned");
            FormGameTest.handOn(level, port(master, "infinity"), operator);
            h.assertTrue(operator.getInventory().countItem(item(INGOT).getItem()) == 1, "a second click cannot duplicate");
        } finally {
            FormGameTest.clear(h, frame);
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "infinity")
    public static void combinedWingsNeedBracingAndCharge(GameTestHelper h) {
        if (!FormGameTest.placeable(WorldEngine.ID) || item(INGOT).isEmpty() || item(SINGULARITY).isEmpty()) {
            h.succeed();
            return;
        }
        var frame = FormGameTest.buildAt(h, WorldEngine.ID, FormGameTest.hammer(), new BlockPos(4, 0, 1));
        var level = h.getLevel();
        var extra = new java.util.ArrayList<BlockPos>();
        try {
            var master = form(h, frame);
            var engine = FormBehaviours.of(WorldEngine.ID).orElseThrow();
            var center = master.controllerPos();
            var data = master.data();
            data.put("singularity", item(SINGULARITY).save(level.registryAccess()));
            data.put("weather", item(INGOT).save(level.registryAccess()));
            data.put("daylight", item(INGOT).save(level.registryAccess()));
            data.putInt("power", 40_000);
            var prism = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_frontier:prismium_block"));
            for (int direction : new int[]{-1, 1}) {
                for (int x = 5; x <= 7; x++) {
                    for (int z = -1; z <= 1; z++) {
                        var pos = center.offset(x * direction, 0, z);
                        level.setBlockAndUpdate(pos, (direction < 0 ? Blocks.BLUE_ICE : prism).defaultBlockState());
                        extra.add(pos);
                        if (z == 0) {
                            level.setBlockAndUpdate(pos.above(), Blocks.SEA_LANTERN.defaultBlockState());
                            extra.add(pos.above());
                        }
                    }
                }
            }
            engine.serverTick(master);
            h.assertTrue(Charge.stored(master, "power") == 40_000, "unstable ring spends nothing");
            for (var brace : master.layout().cellsOf("brace").subList(0, 2)) {
                var pos = master.worldPos(brace).above();
                level.setBlockAndUpdate(pos, Blocks.BEACON.defaultBlockState());
                extra.add(pos);
            }
            engine.serverTick(master);
            h.assertTrue(Charge.stored(master, "power") == 0, "both wings pay one combined pulse");
            h.assertTrue(InfinityField.contains(level, center, "daylight")
                    && InfinityField.weather(level, center) != null, "both wings operate");
            engine.serverTick(master);
            h.assertTrue(InfinityField.contains(level, center, "daylight"), "no second debit in the same tick");
            level.setBlockAndUpdate(extra.getFirst(), Blocks.AIR.defaultBlockState());
            engine.serverTick(master);
            h.assertTrue(!InfinityField.contains(level, center, "daylight"), "an incomplete wing stops the ring");
        } finally {
            extra.forEach(pos -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
            FormGameTest.clear(h, frame);
        }
        h.succeed();
    }
}
