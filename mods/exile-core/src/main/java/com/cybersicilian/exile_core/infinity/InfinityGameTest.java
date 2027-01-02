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
    private static final ResourceLocation SINGULARITY = EnginePart.ARTIFICIAL_SINGULARITY.id;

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
            h.assertTrue(RoomClimates.outdoor(level, center).tempC() == -12, "the cold reaches the climate reader");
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
    public static void supplyMustRemainConnectedAndPaid(GameTestHelper h) {
        var silence = ResourceLocation.parse("exile_core:deep_silence");
        var carapace = item(ResourceLocation.parse("exile_frontier:warden_carapace"));
        var wire = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_frontier:fulgurium_wire"));
        if (!FormGameTest.placeable(WorldEngine.ID) || !FormGameTest.placeable(silence)
                || item(INGOT).isEmpty() || carapace.isEmpty() || wire == Blocks.AIR) {
            h.succeed();
            return;
        }
        var ring = FormGameTest.buildAt(h, WorldEngine.ID, FormGameTest.hammer(), new BlockPos(2, 0, 1));
        var field = FormGameTest.buildAt(h, silence, FormGameTest.hammer(), new BlockPos(14, 0, 0));
        var airId = ResourceLocation.parse("exile_core:atmospheric_engine");
        var gimbal = item(ResourceLocation.parse("exile_frontier:orrery_gimbal"));
        var air = FormGameTest.buildAt(h, airId, FormGameTest.hammer(), new BlockPos(14, 0, 6));
        var level = h.getLevel();
        var route = new java.util.ArrayList<BlockPos>();
        try {
            var engine = form(h, ring);
            var source = form(h, field);
            var atmosphere = form(h, air);
            // A pre-service save has neither of the stock keys. Reload it twice before wiring.
            source.data().putString("legacyMarker", "preserve");
            for (int i = 0; i < 2; i++)
                source.loadWithComponents(source.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            h.assertTrue(ServiceMedia.of(source).units() == 0 && source.data().getString("legacyMarker").equals("preserve"),
                    "legacy data and empty service stock survive reload");
            source.data().put("infinity", item(INGOT).save(level.registryAccess()));
            source.data().put("relic", carapace.save(level.registryAccess()));
            source.data().putInt(SupplyNetwork.POWER, 2_000);
            var silenceStock = ServiceMedia.of(source);
            var shard = new ItemStack(net.minecraft.world.item.Items.AMETHYST_SHARD);
            h.assertTrue(silenceStock.insertItem(0, shard, true).isEmpty() && silenceStock.units() == 0,
                    "simulated stock is free of side effects");
            silenceStock.insertItem(0, shard, false);
            BlockPos from = port(source, "service");
            BlockPos to = engine.worldPos(engine.layout().cellsOf("service").stream()
                    .filter(cell -> cell.dx() == 4 && cell.dz() == -3).findFirst().orElseThrow());
            h.assertTrue(from.getZ() == to.getZ() && from.getY() == to.getY(), "aligned contacts");
            for (int x = to.getX() + 1; x < from.getX(); x++) {
                BlockPos wirePos = new BlockPos(x, from.getY(), from.getZ());
                level.setBlockAndUpdate(wirePos.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(wirePos, wire.defaultBlockState());
                route.add(wirePos);
            }
            var required = java.util.Set.of(com.cybersicilian.exile.rules.infinity.SupplyPlan.Wing.WEATHER);
            h.assertTrue(!SupplyNetwork.serve(engine, required, true), "no atmosphere, no debit");
            h.assertTrue(Charge.stored(source, SupplyNetwork.POWER) == 2_000, "an incomplete set costs nothing");
            var single = java.util.Set.of(com.cybersicilian.exile.rules.infinity.SupplyPlan.Wing.DAYLIGHT);
            h.assertTrue(!SupplyNetwork.serve(engine, single, true), "no hearth, no debit");
            h.assertTrue(Charge.stored(source, SupplyNetwork.POWER) == 2_000, "charge retained");
            var services = java.util.Set.of(com.cybersicilian.exile.rules.infinity.SupplyPlan.Service.CONTAINMENT);
            h.assertTrue(SupplyNetwork.connected(engine, services), "a live wire reaches containment");
            var gap = route.getFirst();
            level.setBlockAndUpdate(gap, Blocks.AIR.defaultBlockState());
            h.assertTrue(!SupplyNetwork.connected(engine, services), "a severed wire stops the service");
            level.setBlockAndUpdate(gap, wire.defaultBlockState());
            h.assertTrue(SupplyNetwork.connected(engine, services), "reconnection restores the service");
            atmosphere.data().put("infinity", item(INGOT).save(level.registryAccess()));
            atmosphere.data().put("relic", gimbal.save(level.registryAccess()));
            atmosphere.data().putInt(SupplyNetwork.POWER, 3_000);
            var inlet = port(atmosphere, "service");
            for (int x = to.getX() + 1; x < inlet.getX(); x++) {
                var pos = new BlockPos(x, inlet.getY(), inlet.getZ());
                level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(pos, wire.defaultBlockState());
                route.add(pos);
            }
            SupplyNetwork.invalidate(engine);
            h.assertTrue(!SupplyNetwork.serve(engine, required, true), "a dry atmosphere port stalls the ring");
            h.assertTrue(silenceStock.units() == 20 && Charge.stored(source, SupplyNetwork.POWER) == 2_000,
                    "the first service is not charged for an incomplete pulse");
            var airStock = ServiceMedia.of(atmosphere);
            airStock.insertItem(0, new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE), false);
            h.assertTrue(SupplyNetwork.serve(engine, required, true), "both services paid");
            h.assertTrue(silenceStock.units() == 19 && airStock.units() == 18, "each service pays its own flow");
            h.assertTrue(Charge.stored(source, SupplyNetwork.POWER) == 0
                    && Charge.stored(atmosphere, SupplyNetwork.POWER) == 0, "exactly one pulse paid");
            engine.data().put("weather", item(INGOT).save(level.registryAccess()));
            engine.data().putLong("paidUntil", level.getGameTime() + 20);
            for (int i = 0; i < 2; i++) {
                source.loadWithComponents(source.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
                atmosphere.loadWithComponents(atmosphere.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
                engine.loadWithComponents(engine.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
            }
            SupplyNetwork.invalidate(engine);
            h.assertTrue(silenceStock.units() == 19 && airStock.units() == 18, "partial cartridges survive two reloads");
            h.assertTrue(SupplyNetwork.serve(engine, required, false), "paid service resumes after reload without debit");
            h.assertTrue(WorldEngine.operating(engine, "weather", engine.controllerPos()), "paid field is active");
            level.setBlockAndUpdate(gap, Blocks.AIR.defaultBlockState());
            h.assertTrue(!WorldEngine.operating(engine, "weather", engine.controllerPos()), "broken wire stops field immediately");
            h.assertTrue(!SupplyNetwork.serve(engine, required, false), "interruption stops the paid service");
            level.setBlockAndUpdate(gap, wire.defaultBlockState());
            h.assertTrue(SupplyNetwork.serve(engine, required, false), "reconnection resumes the paid service");
            h.assertTrue(silenceStock.units() == 19 && airStock.units() == 18
                    && Charge.stored(source, SupplyNetwork.POWER) == 0
                    && Charge.stored(atmosphere, SupplyNetwork.POWER) == 0, "resume takes no extra stock or charge");
            h.assertTrue(!SupplyNetwork.serve(engine, required, true), "depletion interrupts operation");
            source.data().putInt(SupplyNetwork.POWER, 2_000);
            atmosphere.data().putInt(SupplyNetwork.POWER, 3_000);
            h.assertTrue(SupplyNetwork.serve(engine, required, true), "supply resumes on refill");
            h.assertTrue(silenceStock.units() == 18 && airStock.units() == 16
                    && Charge.stored(source, SupplyNetwork.POWER) == 0
                    && Charge.stored(atmosphere, SupplyNetwork.POWER) == 0, "refill pays exactly one new pulse");
            h.assertTrue(!engine.data().contains("serviceFault"), "recovery clears the fault");
            source.data().remove("infinity");
            h.assertTrue(!SupplyNetwork.connected(engine, services), "recovering the ingot stops the service");
        } finally {
            for (var pos : route) {
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(pos.below(), Blocks.AIR.defaultBlockState());
            }
            FormGameTest.clear(h, air);
            FormGameTest.clear(h, field);
            FormGameTest.clear(h, ring);
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "infinity")
    public static void combinedWingsNeedBracingChargeAndLiveServices(GameTestHelper h) {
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
            var terrain = new TerrainFeed(master);
            for (int slot = 0; slot < 4; slot++) {
                var input = new ItemStack(java.util.List.of(net.minecraft.world.item.Items.WHEAT_SEEDS,
                        net.minecraft.world.item.Items.BONE_MEAL, net.minecraft.world.item.Items.WATER_BUCKET,
                        net.minecraft.world.item.Items.OAK_SAPLING).get(slot));
                h.assertTrue(terrain.insertItem(slot, input, true).isEmpty(), "valid simulated delivery");
                h.assertTrue(terrain.getStackInSlot(slot).isEmpty(), "simulation leaves no stock");
                h.assertTrue(terrain.insertItem(slot, input, false).isEmpty(), "terrain feed accepted");
            }
            h.assertTrue(terrain.ready(true), "soil and forest supplies are ready");
            terrain.consume(true);
            h.assertTrue(!terrain.ready(true), "spent materials interrupt planting");
            h.assertTrue(terrain.extractItem(4, 1, false).is(net.minecraft.world.item.Items.BUCKET), "water returns a bucket");
            var assembly = new EngineAssembly(master);
            h.assertTrue(assembly.missing() != null, "empty sockets prevent commissioning");
            var bill = new EnginePart[]{EnginePart.REINFORCED_STARSTEEL_GIRDER, EnginePart.GRAVITATIONAL_BEARING,
                    EnginePart.PRISMIUM_FIELD_COIL, EnginePart.CRYOGENIC_CONDUIT, EnginePart.RESONANCE_CAPACITOR,
                    EnginePart.QUANTUM_REGULATOR, EnginePart.CONTAINMENT_LENS};
            int[] quantities = {32, 8, 8, 16, 12, 4, 6};
            for (int i = 0; i < bill.length; i++) {
                var input = bill[i].stack().copyWithCount(quantities[i] + 1);
                h.assertTrue(assembly.insertItem(i, input, true).getCount() == 1, "simulation respects the bill");
                h.assertTrue(assembly.getStackInSlot(i).isEmpty(), "simulation installs nothing");
                h.assertTrue(assembly.insertItem(i, input, false).getCount() == 1, "surplus stays in the feeder");
            }
            h.assertTrue(assembly.missing() == null, "every component is present");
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
            h.assertTrue(Charge.stored(master, "power") == 40_000, "a missing service spends nothing");
            h.assertTrue(!InfinityField.contains(level, center, "daylight")
                    && InfinityField.weather(level, center) == null, "no service, no field");
            h.assertTrue(!master.data().getString("serviceFault").isEmpty(), "the missing service is reported");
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
