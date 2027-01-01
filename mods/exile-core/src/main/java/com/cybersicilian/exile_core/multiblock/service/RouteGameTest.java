package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import com.cybersicilian.exile_core.progress.Progress;
import com.cybersicilian.exile_core.progress.ProgressTabs;
import com.cybersicilian.exile_core.gear.ChargeCells;
import com.google.gson.JsonParser;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RouteGameTest {
    private RouteGameTest() {}

    private static BlockPos install(GameTestHelper h, int x, String station) {
        var pos = h.absolutePos(new BlockPos(x, 1, 1));
        var registry = BuiltInRegistries.BLOCK;
        var core = registry.getOptional(ResourceLocation.parse("exile_core:brass_machine_core")).orElseThrow();
        h.getLevel().setBlockAndUpdate(pos, registry.getOptional(ResourceLocation.parse(station)).orElseThrow().defaultBlockState());
        h.getLevel().setBlockAndUpdate(pos.south(), ServiceGameTest.smartFacing(Direction.NORTH));
        h.getLevel().setBlockAndUpdate(pos.south(2), core.defaultBlockState());
        return pos.south(2);
    }

    private static void use(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        level.getBlockState(pos).useItemOn(player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "service_fittings")
    public static void onlyDeliveredOrdersCreditTheLiveStations(GameTestHelper h) {
        if (!ModList.get().isLoaded("create") || !ModList.get().isLoaded("exile_frontier")) {
            h.succeed();
            return;
        }
        var p = MockPlayers.join(h, "route_operator");
        try {
            var first = install(h, 1, "create:fluid_tank");
            var last = install(h, 4, "create:steam_engine");
            var manager = p.server.getAdvancements();
            String tab = "exile_frontier:shards_and_steam/";
            var root = manager.get(ResourceLocation.parse(tab + "root"));
            for (var c : root.value().criteria().keySet()) p.getAdvancements().award(root, c);
            var tank = manager.get(ResourceLocation.parse(tab + "operate_create_fluid_tank"));
            var engine = manager.get(ResourceLocation.parse(tab + "operate_create_steam_engine"));
            var crafter = manager.get(ResourceLocation.parse(tab + "operate_create_mechanical_crafter"));
            for (var node : java.util.List.of(tank, engine, crafter)) p.getAdvancements().award(node, "after");
            p.getInventory().clearContent();
            var sheets = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("create:copper_sheet")).orElseThrow();
            var shafts = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("create:shaft")).orElseThrow();
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(sheets, 6));
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BOOK));
            p.getInventory().setItem(3, new ItemStack(shafts, 2));
            use(p, first);
            use(p, last);
            var observer = first.north();
            var state = p.level().getBlockState(observer);
            p.level().removeBlock(observer, false);
            use(p, last);
            h.assertTrue(!Progress.has(p, tank.id()) && !Progress.has(p, engine.id()), "Broken route earned credit");
            p.level().setBlockAndUpdate(observer, state);
            use(p, last);
            h.assertTrue(Progress.has(p, tank.id()) && Progress.has(p, engine.id()), "Missing station credit");
            h.assertTrue(!Progress.has(p, crafter.id()), "Unrelated station earned credit");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }


    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "service_fittings")
    public static void routePaysOnceAndRechecksUpstream(GameTestHelper h) {
        if (!ModList.get().isLoaded("create")) { h.succeed(); return; }
        var p = MockPlayers.join(h, "route_test");
        try {
            var first = install(h, 1, "exile_core:chemists_bench");
            var last = install(h, 4, "exile_core:alchemy_bench");
            p.getInventory().clearContent();
            var feed = new ItemStack(CampfireRegistry.DRIED_HERBS.get(), 4);
            p.setItemInHand(InteractionHand.MAIN_HAND, feed);
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BOOK));
            p.getInventory().setItem(3, new ItemStack(RoleMaterials.PARCHMENT.get(), 8));
            use(p, first);
            use(p, last);
            use(p, last);
            h.assertTrue(feed.getCount() == 4, "locked act accepted");
            var tab = ProgressTabs.INSTANCE.tabs().stream().filter(t -> t.isAct() && t.act() == 2).findFirst().orElseThrow();
            var root = p.server.getAdvancements().get(tab.root());
            for (var c : root.value().criteria().keySet()) p.getAdvancements().award(root, c);
            use(p, last);
            use(p, first);
            use(p, last);
            h.assertTrue(feed.getCount() == 4, "charged during setup");
            var eye = first.north();
            var observer = p.level().getBlockState(eye);
            p.level().removeBlock(eye, false);
            use(p, last);
            h.assertTrue(feed.getCount() == 4 && p.getInventory().countItem(RoleMaterials.PARCHMENT.get()) == 8, "broken route charged");
            p.level().setBlockAndUpdate(eye, observer);
            use(p, last);
            use(p, last);
            var bandage = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("exile_core:bandage")).orElseThrow();
            h.assertTrue(feed.getCount() == 2 && p.getInventory().countItem(RoleMaterials.PARCHMENT.get()) == 4
                    && p.getInventory().countItem(bandage) == 3, "payment, delivery or cooldown");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "service_fittings")
    public static void rejectAmbiguousAndFractionalRoutes(GameTestHelper h) {
        var key = ResourceLocation.parse("exile_core:test");
        String job = """
                {"name":"demo","act":2,"ticks":100,"kind":"PRODUCT",
                 "steps":[["minecraft:stone"],["minecraft:dirt"]],
                 "feed":{"item":"minecraft:paper","count":2},
                 "extra":{"item":"minecraft:stick","count":1},
                 "product":{"item":"minecraft:book","count":1}}
                """;
        var root = JsonParser.parseString("{}").getAsJsonObject();
        root.add("a", JsonParser.parseString(job));
        h.assertTrue(ProductionRoutes.read(Map.of(key,root)).size() == 2, "both hosts indexed");
        root.add("b", JsonParser.parseString(job));
        boolean conflict = false;
        try { ProductionRoutes.read(Map.of(key,root)); }
        catch (IllegalArgumentException expected) { conflict = true; }
        h.assertTrue(conflict, "collision accepted");
        root.remove("b");
        root.getAsJsonObject("a").getAsJsonObject("feed").addProperty("count", 0.5);
        boolean fractional = false;
        try { ProductionRoutes.read(Map.of(key,root)); }
        catch (ArithmeticException expected) { fractional = true; }
        h.assertTrue(fractional, "fractional price");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "service_fittings")
    public static void reserveObeysCellLimitAndShutoff(GameTestHelper h) {
        if (!ModList.get().isLoaded("create")) { h.succeed(); return; }
        var p = MockPlayers.join(h, "route_cell");
        try {
            var core = install(h, 1, "exile_core:chemists_bench");
            p.setPos(Vec3.atCenterOf(core.above()));
            p.getInventory().clearContent();
            var host = ResourceLocation.parse("exile_core:chemists_bench");
            h.assertTrue(!RouteCharge.start(p, core, host, 1500), "charged an empty hotbar");
            var cell = new ItemStack(ChargeCells.CELL.get());
            p.getInventory().setItem(2, cell);
            h.assertTrue(RouteCharge.start(p, core, host, 1500), "no charge reservation");
            RouteCharge.pulse(p);
            h.assertTrue(ChargeCells.charge(cell) == 1000 && RouteCharge.remaining(p) == 500, "cell acceptance limit");
            var eye = core.north();
            var state = p.level().getBlockState(eye);
            p.level().removeBlock(eye, false);
            RouteCharge.pulse(p);
            h.assertTrue(ChargeCells.charge(cell) == 1000 && RouteCharge.remaining(p) == 500, "disconnected reserve");
            p.level().setBlockAndUpdate(eye, state);
            RouteCharge.pulse(p);
            h.assertTrue(ChargeCells.charge(cell) == 1500 && RouteCharge.remaining(p) == 0, "lost FE");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "service_fittings")
    public static void rimReadsOnlyAnActiveField(GameTestHelper h) {
        if (!ModList.get().isLoaded("create")) { h.succeed(); return; }
        var p = MockPlayers.join(h, "route_rim");
        try {
            var core = install(h, 2, "minecraft:end_portal_frame");
            p.setPos(Vec3.atCenterOf(core.above()));
            var field = core.north(3);
            var portal = ResourceLocation.parse("minecraft:end_portal");
            h.assertTrue(!RouteWork.stations(p, core).contains(portal), "empty frame counted as a portal");
            h.getLevel().setBlockAndUpdate(field, Blocks.END_PORTAL.defaultBlockState());
            h.assertTrue(RouteWork.stations(p, core).contains(portal), "active field behind rim missing");
            h.assertTrue(ServiceLink.from(h.getLevel(), core, Direction.SOUTH) == null, "rim became a transfer link");
            h.getLevel().removeBlock(field, false);
            h.assertTrue(!RouteWork.stations(p, core).contains(portal), "retained closed field");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }
}
