package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile.rules.multiblock.form.FormSpec;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Forming in a running server (#2298; {@code runGameTestServer}). Each test builds the first of {@link #IDS} whose
 * every key's first matcher is loaded, facing south, then strikes it with the first item of
 * {@code #exile_core:forming_hammers} (past the tool test where no hammer is loaded). Without such a definition the
 * tests pass as skipped. Each runs in a batch of its own so frames never overlap, and clears its frame at the end.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FormGameTest {
    private FormGameTest() {}

    /**
     * The machines tried, in order: the trip hammer forge, then the 1x1x1 kiln. The forge needs Create's shaft and fan,
     * which a plain Core run doesn't load, so the kiln (bricks and Core's own hatch) carries the tests there.
     */
    private static final List<ResourceLocation> IDS = List.of(
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "trip_hammer_forge"),
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "kiln_1"));

    /**
     * A built frame, in test coordinates: the controller, the replaced cells' blocks, the cell to strike, the hammer.
     * Public with {@link #build}, {@link #strike}, {@link #strikeAt} and {@link #clear} for the machines' own tests
     * (KilnFormGameTest, BloomeryFormGameTest, BenchTierGameTest).
     */
    public record Frame(ResourceLocation id, BlockPos controller, Map<BlockPos, BlockState> placed, BlockPos struck, ItemStack hammer,
                         MultiblockPattern.Bounds bounds) {}

    @GameTest(template = "empty", batch = "exile_form_strike")
    public static void aMortarFrameSpendsItsPartsOnce(GameTestHelper h) {
        ResourceLocation id = ResourceLocation.parse("exile_core:emplacements/mortar");
        ResourceLocation mortar = ResourceLocation.parse("superbwarfare:mortar");
        if (!FormGameTest.placeable(id) || !BuiltInRegistries.ENTITY_TYPE.containsKey(mortar)) {
            h.succeed();
            return;
        }
        var frame = build(h, id, hammer());
        var player = com.cybersicilian.exile_core.api.MockPlayers.join(h, "mortar_builder");
        var level = h.getLevel();
        h.setBlock(frame.controller().below(), Blocks.STONE);
        var center = h.absolutePos(frame.controller());
        player.moveTo(center.getX() + .5, center.getY(), center.getZ() - 3.5);
        try {
            h.assertTrue(FormService.strike(level, center, player, spec -> true) == FormService.Outcome.SHOWN,
                    "A frame without its parts must refuse the strike");
            h.assertTrue(frame.placed().entrySet().stream().allMatch(e -> h.getBlockState(e.getKey()) == e.getValue()),
                    "Refusal changed the frame");
            for (String part : List.of("mortar_barrel", "mortar_bipod", "mortar_base_plate")) {
                var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse("superbwarfare:" + part));
                player.getInventory().add(new ItemStack(item));
            }
            h.assertTrue(FormService.strike(level, center, player, spec -> true) == FormService.Outcome.FORMED,
                    "A paid frame must deploy");
            h.assertTrue(frame.placed().keySet().stream().allMatch(pos -> h.getBlockState(pos).isAir()),
                    "Deployment left a block behind");
            h.assertTrue(player.getInventory().items.stream().noneMatch(stack ->
                    BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().startsWith("mortar_")),
                    "Deployment did not consume the parts");
            var entities = level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(center).inflate(2),
                    e -> BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).equals(mortar));
            h.assertTrue(entities.size() == 1, "Expected one live mortar");
            entities.forEach(net.minecraft.world.entity.Entity::discard);
        } finally {
            com.cybersicilian.exile_core.api.MockPlayers.leave(player);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "exile_form_strike")
    public static void aStruckFrameForms(GameTestHelper h) {
        forEachMachine(h, f -> {
            h.assertTrue(strike(h, f) == FormService.Outcome.FORMED, f.id() + ": a complete frame did not form");
            h.assertBlockPresent(FormRegistry.MASTER.get(), f.controller());
            f.placed().keySet().forEach(p -> { if (!p.equals(f.controller())) h.assertBlockPresent(FormRegistry.PART.get(), p); });
        });
    }

    @GameTest(template = "empty", batch = "exile_form_break")
    public static void breakingOnePartGivesTheFrameBack(GameTestHelper h) {
        forEachMachine(h, f -> {
            h.assertTrue(strike(h, f) == FormService.Outcome.FORMED, f.id() + ": a complete frame did not form");
            h.getLevel().destroyBlock(h.absolutePos(f.struck()), true);
            f.placed().forEach((p, state) -> { if (!p.equals(f.struck())) h.assertBlockPresent(state.getBlock(), p); });
            h.assertBlockNotPresent(FormRegistry.PART.get(), f.struck());
            AABB around = new AABB(h.absolutePos(f.struck())).inflate(2);
            h.assertFalse(h.getLevel().getEntitiesOfClass(ItemEntity.class, around).isEmpty(), f.id() + ": the broken cell's block did not drop");
        });
    }

    @GameTest(template = "empty", batch = "exile_form_incomplete")
    public static void anIncompleteFrameDoesNotForm(GameTestHelper h) {
        forEachMachine(h, f -> {
            BlockPos gap = f.placed().keySet().stream().filter(p -> !p.equals(f.struck()) && !p.equals(f.controller())).reduce((x, y) -> y).orElse(null);
            if (gap == null) return;
            h.setBlock(gap, Blocks.AIR);
            h.assertTrue(strike(h, f) != FormService.Outcome.FORMED, f.id() + ": a frame with a gap formed");
            h.assertBlockNotPresent(FormRegistry.MASTER.get(), f.controller());
        });
    }

    /**
     * A formed machine as a station tier (#2396): a test ladder of a lectern, the lectern again, then the machine formed
     * beside it. The lectern beside the unformed frame stands at tier 2; struck and formed, at tier 3.
     */
    @GameTest(template = "empty", batch = "exile_form_tier")
    public static void aFormedMachineBesideAStationIsItsTier(GameTestHelper h) {
        forEachMachine(h, f -> {
            BlockPos station = beside(h, f);
            h.setBlock(station, Blocks.LECTERN);
            ResourceLocation lectern = ResourceLocation.withDefaultNamespace("lectern");
            String family = "form_test_" + f.id().getPath();
            com.cybersicilian.exile_core.crafting.tier.StationLadders.INSTANCE.put(
                    com.cybersicilian.exile_core.crafting.tier.StationLadders.parse(family, com.google.gson.JsonParser.parseString(
                            "{\"domain\": \"form_test\", \"tiers\": [{\"station\": \"minecraft:lectern\", \"skill\": \"smithing\"},"
                            + " {\"station\": \"minecraft:lectern\", \"skill\": \"smithing\", \"act\": 1},"
                            + " {\"formed\": \"" + f.id() + "\", \"skill\": \"smithing\", \"act\": 2}]}").getAsJsonObject()));
            try {
                h.assertTrue(built(h, station, lectern) == 2, f.id() + ": beside the unformed frame the lectern is tier "
                        + built(h, station, lectern));
                h.assertTrue(strike(h, f) == FormService.Outcome.FORMED, f.id() + ": a complete frame did not form");
                h.assertTrue(built(h, station, lectern) == 3, f.id() + ": beside the formed machine the lectern is tier "
                        + built(h, station, lectern));
            } finally {
                com.cybersicilian.exile_core.crafting.tier.StationLadders.INSTANCE.drop(family);
                h.setBlock(station, Blocks.AIR);
            }
        });
    }

    /**
     * The body (#2547): a struck frame forms now (the client plays the forming from that time) with its definition's
     * look (the trip hammer's signature is its arm); it takes each state, a stopped one with its why-mark and a running
     * one without, as the update a client gets reads them; and breaking a cell unforms it.
     */
    @GameTest(template = "empty", batch = "exile_form_body")
    public static void aFormedBodyTakesEachStateAndUnforms(GameTestHelper h) {
        forEachMachine(h, f -> {
            h.assertTrue(strike(h, f) == FormService.Outcome.FORMED, f.id() + ": a complete frame did not form");
            if (!(h.getLevel().getBlockEntity(h.absolutePos(f.controller())) instanceof FormedMasterBlockEntity master)) {
                h.fail(f.id() + ": no master after forming");
                return;
            }
            h.assertTrue(master.body().formedAt() == h.getLevel().getGameTime(), f.id() + ": forming time not kept");
            h.assertTrue(master.body().look().equals(FormTable.INSTANCE.look(f.id())), f.id() + ": look not copied from the definition");
            if (f.id().getPath().equals("trip_hammer_forge"))
                h.assertTrue(master.body().look().signature().map(s -> s.model().endsWith("trip_hammer_forge_arm")).orElse(false),
                        f.id() + ": the arm is not its signature");
            for (com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind k : com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind.values()) {
                master.body().set(k, com.cybersicilian.exile_core.cue.Why.EMPTY);
                FormedBody sent = new FormedBody();
                sent.load(master.getUpdateTag(h.getLevel().registryAccess()).getCompound("body"));
                boolean stopped = k != com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind.WORKING
                        && k != com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind.IDLE;
                h.assertTrue(sent.state() == k, f.id() + ": state " + k + " read back as " + sent.state());
                h.assertTrue((sent.why() != null) == stopped, f.id() + ": " + k + " has the wrong why-mark " + sent.why());
            }
            h.getLevel().destroyBlock(h.absolutePos(f.struck()), true);
            h.assertBlockNotPresent(FormRegistry.MASTER.get(), f.controller());
            f.placed().forEach((p, state) -> { if (!p.equals(f.struck())) h.assertBlockPresent(state.getBlock(), p); });
        });
    }

    /**
     * The look's body and dressings (#2550): a form block's {@code "body"} and {@code "dress"} are read, a dressing shows
     * by the body's state and the machine's data (a key, a time not yet come, either turned round), a level is the
     * data's number over its measure and a slide that number of steps, and the look a client is sent reads back equal.
     * Every definition that names a body has a scale above 0.
     */
    @GameTest(template = "empty", batch = "exile_form_look")
    public static void aLookReadsItsBodyAndDressings(GameTestHelper h) {
        com.google.gson.JsonObject form = com.google.gson.JsonParser.parseString("""
                { "body": { "scale": 2.5, "at": [8, 24, -8] },
                  "dress": [ { "model": "exile_core:formed/a_fire", "when": ["hot"], "lit": true },
                             { "model": "exile_core:formed/a_level", "level": "silo.count", "of": 200, "base": 16 },
                             { "model": "exile_core:formed/a_sheet", "when": ["key:hanging", "!until:dry_at"] },
                             { "model": "exile_core:formed/a_carriage", "slide": "row", "axis": "z", "step": -16 } ] }
                """).getAsJsonObject();
        FormLook look = FormLook.parse(form);
        h.assertTrue(look.body().map(b -> b.scale() == 2.5f && b.py() == 24f && b.pz() == -8f).orElse(false), "the body's place was not read");
        h.assertTrue(look.dress().size() == 4, "four dressings, read " + look.dress().size());
        h.assertTrue(FormLook.load(look.save()).equals(look), "the look a client is sent reads back different");
        net.minecraft.nbt.CompoundTag data = new net.minecraft.nbt.CompoundTag();
        var working = com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind.WORKING;
        var hot = com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind.HOT;
        FormLook.Dress fire = look.dress().get(0), level = look.dress().get(1), sheet = look.dress().get(2), carriage = look.dress().get(3);
        h.assertTrue(fire.lit() && fire.shows(hot, data, 0) && !fire.shows(working, data, 0), "the fire shows only hot");
        h.assertTrue(level.fill(data) == 0f, "an empty silo shows a level");
        net.minecraft.nbt.CompoundTag silo = new net.minecraft.nbt.CompoundTag();
        silo.putInt("count", 50);
        data.put("silo", silo);
        h.assertTrue(level.fill(data) == 0.25f && level.base() == 16f, "50 of 200 is a quarter, read " + level.fill(data));
        silo.putInt("count", 900);
        h.assertTrue(level.fill(data) == 1f, "a level stops at full");
        h.assertFalse(sheet.shows(working, data, 100), "sheets show with nothing hanging");
        data.putInt("hanging", 3);
        data.putLong("dry_at", 200);
        h.assertFalse(sheet.shows(working, data, 100), "dry sheets show before they are dry");
        h.assertTrue(sheet.shows(working, data, 200), "dry sheets do not show once dry");
        data.putInt("row", 3);
        h.assertTrue(carriage.slid(data) == -48f && carriage.axis() == net.minecraft.core.Direction.Axis.Z, "three rows back is 48 pixels");
        FormTable.INSTANCE.all().keySet().forEach(id -> FormTable.INSTANCE.look(id).body()
                .ifPresent(b -> h.assertTrue(b.scale() > 0f, id + ": a body scale of " + b.scale())));
        h.succeed();
    }

    /** The tier the station at {@code at} stands at now, 0 with no ladder. */
    private static int built(GameTestHelper h, BlockPos at, ResourceLocation station) {
        BlockPos abs = h.absolutePos(at);
        com.cybersicilian.exile_core.crafting.tier.StationTiers.forget(h.getLevel(), abs);
        return com.cybersicilian.exile_core.crafting.tier.StationTiers.at(h.getLevel(), abs, station)
                .map(com.cybersicilian.exile_core.crafting.tier.StationTiers.Standing::built).orElse(0);
    }

    /**
     * An empty cell touching the frame, outside its bounds: an air cell inside them (the kiln's chamber, pattern key
     * "I": "air") is part of the pattern, and a station placed there breaks the frame.
     */
    private static BlockPos beside(GameTestHelper h, Frame f) {
        MultiblockPattern.Bounds b = f.bounds();
        for (BlockPos p : f.placed().keySet()) {
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                BlockPos n = p.relative(d);
                BlockPos r = n.subtract(f.controller());
                boolean inside = r.getX() >= b.minX() && r.getX() <= b.maxX() && r.getY() >= b.minY() && r.getY() <= b.maxY()
                        && r.getZ() >= b.minZ() && r.getZ() <= b.maxZ();
                if (inside) continue;
                if (n.getY() >= 1 && n.getX() >= 0 && n.getZ() >= 0 && !f.placed().containsKey(n) && h.getBlockState(n).isAir()) return n;
            }
        }
        throw new IllegalStateException(f.id() + ": no empty cell beside the frame");
    }

    /** Strikes with the hammer, or past the tool test when this runtime has no hammer item (a Core run without Tinkers). */
    public static FormService.Outcome strike(GameTestHelper h, Frame f) {
        return strikeAt(h, f.struck(), f.hammer());
    }

    /** Strikes the cell at {@code at} (test coordinates) with {@code hammer}, or past the tool test when it is empty. */
    public static FormService.Outcome strikeAt(GameTestHelper h, BlockPos at, ItemStack hammer) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        return hammer.isEmpty() ? FormService.strike(h.getLevel(), h.absolutePos(at), player, spec -> true)
                : FormService.strike(h.getLevel(), h.absolutePos(at), player, hammer);
    }

    /** {@code stack} used on the block at world {@code at}, as a player's click would: a formed cell hands it to its part. */
    public static void useOn(net.minecraft.server.level.ServerLevel level, BlockPos at, Player p, ItemStack stack) {
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        level.getBlockState(at).useItemOn(stack, level, p, net.minecraft.world.InteractionHand.MAIN_HAND, hit(at));
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    /**
     * An empty hand used on the block at world {@code at}. It empties the main hand first, so a test that counts what
     * the block hands over across several calls keeps the hand off the inventory's first free slot (select slot 8).
     */
    public static void handOn(net.minecraft.server.level.ServerLevel level, BlockPos at, Player p) {
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        level.getBlockState(at).useWithoutItem(level, p, hit(at));
    }

    private static net.minecraft.world.phys.BlockHitResult hit(BlockPos at) {
        return new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), net.minecraft.core.Direction.UP, at, false);
    }

    /** The first item of {@code #exile_core:forming_hammers}, or empty where none is loaded. */
    public static ItemStack hammer() {
        return BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value())).orElse(ItemStack.EMPTY);
    }

    /**
     * Runs the check on every machine of {@link #IDS} that can be placed here, one at a time on the same ground, and
     * succeeds; with none placeable the test passes as skipped.
     */
    private static void forEachMachine(GameTestHelper h, Consumer<Frame> check) {
        List<ResourceLocation> ids = IDS.stream().filter(FormGameTest::placeable).toList();
        Optional<ItemStack> hammer = Optional.of(hammer()).filter(s -> !s.isEmpty());
        if (ids.isEmpty()) {
            ExileCore.LOGGER.warn("Form GameTest skipped: none of {} placeable with a form block", IDS);
            h.succeed();
            return;
        }
        if (hammer.isEmpty()) ExileCore.LOGGER.info("Form GameTest: no item in #exile_core:forming_hammers here; striking past the tool test");
        for (ResourceLocation id : ids) {
            ExileCore.LOGGER.info("Form GameTest: {}", id);
            Frame f = build(h, id, hammer.orElse(ItemStack.EMPTY));
            check.accept(f);
            clear(h, f);
        }
        h.succeed();
    }

    /** Builds the machine's frame at rotation 0 from each key's first matcher. */
    public static Frame build(GameTestHelper h, ResourceLocation id, ItemStack hammer) {
        return buildAt(h, id, hammer, BlockPos.ZERO);
    }

    public static Frame buildAt(GameTestHelper h, ResourceLocation id, ItemStack hammer, BlockPos corner) {
        MultiblockPattern pattern = MultiblockTable.INSTANCE.get(id).orElseThrow().pattern();
        FormSpec spec = FormTable.INSTANCE.get(id).orElseThrow();
        MultiblockPattern.Bounds b = pattern.bounds(0);
        BlockPos controller = corner.offset(2 - b.minX(), 1 - b.minY(), 2 - b.minZ());
        place(h, controller, pattern.keys().get(pattern.controller()));
        for (MultiblockPattern.Cell c : pattern.cells(0)) place(h, controller.offset(c.dx(), c.dy(), c.dz()), pattern.keys().get(c.key()));
        Map<BlockPos, BlockState> placed = new LinkedHashMap<>();
        BlockPos struck = controller;
        for (FormLayout.PartCell c : new FormLayout(pattern, 0, spec).cells()) {
            BlockPos p = controller.offset(c.dx(), c.dy(), c.dz());
            BlockState s = h.getBlockState(p);
            if (s.isAir() && !p.equals(controller)) continue;
            placed.put(p, s);
            if (struck.equals(controller) && !p.equals(controller)) struck = p;
        }
        if (net.minecraft.util.GsonHelper.getAsBoolean(MultiblockTable.INSTANCE.get(id).orElseThrow().properties(),
                "strike_controller", false)) struck = controller;
        return new Frame(id, controller, placed, struck, hammer, b);
    }

    /** Whether the definition exists, has a form block, and every key's first matcher names a loaded block. */
    public static boolean placeable(ResourceLocation id) {
        Optional<MultiblockDefinition> def = MultiblockTable.INSTANCE.get(id);
        if (def.isEmpty() || FormTable.INSTANCE.get(id).isEmpty()) return false;
        for (List<BlockMatcher> matchers : def.get().pattern().keys().values()) {
            if (matchers == null || matchers.isEmpty()) continue;
            BlockMatcher m = matchers.get(0);
            ResourceLocation block = ResourceLocation.tryParse(m.value());
            boolean ok = switch (m.kind()) {
                case EXACT -> block != null && BuiltInRegistries.BLOCK.containsKey(block);
                case TAG -> block != null && BuiltInRegistries.BLOCK.getTag(TagKey.create(Registries.BLOCK, block))
                        .map(set -> set.size() > 0).orElse(false);
                case AIR, ANY -> true;
            };
            if (!ok) return false;
        }
        return true;
    }

    /** Puts a cell's first matcher's block there (a tag's first block); air and "any" cells are left empty. */
    public static void place(GameTestHelper h, BlockPos p, @Nullable List<BlockMatcher> matchers) {
        if (matchers == null || matchers.isEmpty()) return;
        BlockMatcher m = matchers.get(0);
        ResourceLocation id = ResourceLocation.tryParse(m.value());
        switch (m.kind()) {
            case EXACT -> { if (id != null) BuiltInRegistries.BLOCK.getOptional(id).ifPresent(block -> h.setBlock(p, block)); }
            case TAG -> { if (id != null) BuiltInRegistries.BLOCK.getTag(TagKey.create(Registries.BLOCK, id))
                    .flatMap(set -> set.stream().findFirst()).ifPresent(block -> h.setBlock(p, block.value())); }
            case AIR -> h.setBlock(p, Blocks.AIR);
            case ANY -> {}
        }
    }

    /** Clears the frame's bounds, the master first, and the drops. */
    public static void clear(GameTestHelper h, Frame f) {
        MultiblockPattern.Bounds b = f.bounds();
        h.setBlock(f.controller(), Blocks.AIR);   // the master first: the machine unforms before its cells are cleared
        for (int x = b.minX(); x <= b.maxX(); x++)
            for (int y = b.minY(); y <= b.maxY(); y++)
                for (int z = b.minZ(); z <= b.maxZ(); z++) h.setBlock(f.controller().offset(x, y, z), Blocks.AIR);
        h.killAllEntitiesOfClass(ItemEntity.class);
    }
}
