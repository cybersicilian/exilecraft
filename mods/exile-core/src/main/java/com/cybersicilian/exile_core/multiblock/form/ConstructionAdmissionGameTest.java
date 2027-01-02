package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.BlockInfo;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.multiblock.form.FormSearch;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Full-pack acceptance only. A missing registry entry or fixture must not count as a pass. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ConstructionAdmissionGameTest {
    private ConstructionAdmissionGameTest() {}

    private static final ResourceLocation FURNACE = ResourceLocation.parse("exile_core:sintering_furnace");
    private static final Map<Character, List<Block>> LEGACY = Map.of(
            'B', List.of(Blocks.BASALT, Blocks.BLACKSTONE, Blocks.BRICKS, Blocks.NETHER_BRICKS, Blocks.RED_NETHER_BRICKS),
            'F', List.of(Blocks.IRON_BLOCK), 'V', List.of(Blocks.GLASS),
            'G', List.of(Blocks.COPPER_BLOCK), 'A', List.of(Blocks.COPPER_BLOCK),
            'P', List.of(Blocks.PISTON), 'E', List.of(Blocks.REDSTONE_BLOCK),
            'H', List.of(Blocks.MAGMA_BLOCK, Blocks.BLAST_FURNACE));

    private static BlockInfo info(Block b) {
        return MultiblockService.info(b.defaultBlockState());
    }

    private static Set<BlockInfo> options(List<BlockMatcher> choices) {
        var result = new LinkedHashSet<BlockInfo>();
        for (var m : choices) switch (m.kind()) {
            case AIR, ANY -> result.add(BlockInfo.AIR);
            case EXACT -> BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(m.value()))
                    .ifPresent(block -> result.add(info(block)));
            case TAG -> BuiltInRegistries.BLOCK.getTag(TagKey.create(Registries.BLOCK, ResourceLocation.parse(m.value())))
                    .ifPresent(set -> set.forEach(h -> result.add(info(h.value()))));
        }
        return result;
    }

    // Independent expectations from the approved construction map, kept out of gameplay data.
    private record Fixture(List<List<String>> layers, char controller, Map<String,List<String>> keys,
                           String frame, String minimum, Map<String,List<String>> prior, boolean standing,
                           List<List<String>> alternateLayers, Map<String,List<String>> restricted) {
        List<List<String>> drawing(boolean modular) {
            return modular && alternateLayers != null ? alternateLayers : layers;
        }

        Map<String,List<String>> materials(boolean modular) {
            if (!modular) return keys;
            var choices = new LinkedHashMap<>(keys);
            if (restricted != null) choices.putAll(restricted);
            var grades = java.util.Arrays.asList(MachineFrame.GRADES);
            int start = grades.indexOf(minimum);
            if (start < 0) throw new IllegalArgumentException("Unknown frame minimum " + minimum);
            // New support courses introduce a symbol that the conventional plan never uses.
            choices.put(frame, grades.subList(start, grades.size()).stream()
                    .map(g -> "exile_core:" + g + "_machine_frame").toList());
            return choices;
        }

        Set<String> substitutes(String key, boolean modular) {
            var old = new LinkedHashSet<>(prior.getOrDefault(key, List.of()));
            if (modular && restricted != null && restricted.containsKey(key))
                old.addAll(keys.get(key));
            if (modular && key.equals(frame)) {
                old.addAll(keys.getOrDefault(key, List.of()));
                for (var grade : MachineFrame.GRADES) {
                    if (grade.equals(minimum)) break;
                    old.add("exile_core:" + grade + "_machine_frame");
                }
            }
            return old;
        }
    }

    private static void probe(GameTestHelper h, String name, MultiblockPattern pattern, Fixture expect, boolean modular) {
        h.assertTrue(pattern.layers().equals(expect.drawing(modular)) && pattern.controller()==expect.controller(),
                name + " geometry differs from the construction map");
        Map<Character,BlockInfo> examples = new HashMap<>();
        for (var entry : expect.materials(modular).entrySet()) {
            char symbol = entry.getKey().charAt(0);
            String role = name + " / " + symbol;
            var wanted = entry.getValue().stream().map(BlockMatcher::parse).toList();
            var actual = pattern.keys().get(symbol);
            if (wanted.isEmpty() && symbol == pattern.controller()) {
                h.assertTrue(actual == null, role + " expected a separate controller");
                continue;
            }
            h.assertTrue(actual != null && Set.copyOf(wanted).equals(Set.copyOf(actual)), role + " palette mismatch");
            for (var choice : wanted) {
                var registered = options(List.of(choice));
                if (registered.isEmpty()) {
                    h.assertTrue(choice.kind() == BlockMatcher.Kind.TAG, role + " missing block " + choice);
                    ExileCore.LOGGER.warn("Unavailable construction tag at {}: {}", role, choice);
                    continue;
                }
                for (var option : registered) {
                    h.assertTrue(BlockMatcher.anyMatches(actual,option),role + " rejected " + option.id());
                    examples.putIfAbsent(symbol,option);
                }
            }
            h.assertTrue(examples.containsKey(symbol), role + " no installed choice");
        }
        for (int turn=0; turn<4; turn++) {
            var all = new java.util.ArrayList<>(pattern.cells(turn));
            if (examples.containsKey(pattern.controller()))
                all.add(new MultiblockPattern.Cell(0,0,0,pattern.controller()));
            var frame = new HashMap<BlockPos,BlockInfo>();
            for (var c : all) {
                var pos = new BlockPos(c.dx(),c.dy(),c.dz());
                h.assertTrue(frame.put(pos,examples.get(c.key()))==null,name + " overlapping cell " + pos);
            }
            com.cybersicilian.exile.rules.multiblock.BlockLookup at =
                    (x,y,z) -> frame.getOrDefault(new BlockPos(x,y,z), BlockInfo.AIR);
            h.assertTrue(FormSearch.missing(pattern,at,turn).isEmpty(), name + " failed at turn " + turn);
            var tried = new LinkedHashSet<Character>();
            for (var c : all) {
                if (!tried.add(c.key())) continue;
                var choices = pattern.keys().get(c.key());
                if (choices.contains(BlockMatcher.ANY)) continue;
                var invalid = BlockMatcher.anyMatches(choices,BlockInfo.AIR) ? info(Blocks.BEDROCK) : BlockInfo.AIR;
                h.assertTrue(!BlockMatcher.anyMatches(choices,invalid),name + " ambiguous negative control " + c);
                var pos = new BlockPos(c.dx(),c.dy(),c.dz());
                // Old tags can legally intersect a narrower approved tag. Decide that
                // intersection from registered members, independently of state tag lookup.
                var prior = expect.substitutes(Character.toString(c.key()), modular);
                if (!prior.isEmpty()) {
                    var admitted = options(choices);
                    for (String old : prior) {
                        var oldOptions = options(List.of(BlockMatcher.parse(old)));
                        var sample = oldOptions.stream().filter(b -> !admitted.contains(b)).findFirst();
                        if (sample.isEmpty()) {
                            ExileCore.LOGGER.info("No distinct negative sample {} {} {}",name,c.key(),old);
                            continue;
                        }
                        var original = frame.put(pos,sample.get());
                        h.assertTrue(FormSearch.missing(pattern,at,turn).equals(List.of(c)),
                                name + " accepted retired " + sample.get().id() + " at " + c);
                        frame.put(pos,original);
                    }
                }
                var before = frame.put(pos,invalid);
                h.assertTrue(FormSearch.missing(pattern,at,turn).equals(List.of(c)),name + " wrong fault at " + c);
                frame.put(pos,before);
            }
        }
        ExileCore.LOGGER.info("Construction registry probe {} modular={} passed four turns", name, modular);
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "construction_registry")
    public static void installedConstructionMaps(GameTestHelper h) {
        var gson = new com.google.gson.Gson();
        try (var stream = java.util.Objects.requireNonNull(ConstructionAdmissionGameTest.class
                .getResourceAsStream("/exile_core/validation/layouts.json"));
             var reader = new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8)) {
            var fixtures = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
            var table = MultiblockTable.INSTANCE;
            var available = table.ids().stream().map(ResourceLocation::toString).collect(java.util.stream.Collectors.toSet());
            h.assertTrue(!available.isEmpty() && available.equals(fixtures.keySet()),"Construction registry differs from map");
            int offered=0;
            for (var entry : fixtures.entrySet()) {
                var name = entry.getKey();
                var id = ResourceLocation.parse(name);
                var expect = gson.fromJson(entry.getValue(),Fixture.class);
                var def = table.get(id).orElseThrow();
                probe(h,name,def.pattern(),expect,false);
                h.assertTrue(expect.frame() != null, name + " missing frame fixture");
                var variant = expect.standing() ? SiteFrames.variant(id)
                        : FramePlans.alternative(def, FormTable.INSTANCE.get(id).orElseThrow());
                h.assertTrue(variant != null, name + " missing modular pattern");
                // Exercise all historical patterns, including retained installations, for decoding
                // and salvage. Only approved new construction may offer a drawing or strike path.
                probe(h, name, variant.pattern(), expect, true);
                var advertised=FrameDrawings.alternative(def);
                h.assertTrue(advertised.isPresent()==FrameBenefits.structural(id),name+" wrong drawing policy");
                if (advertised.isPresent()) offered++;
                if (!expect.standing()) {
                    var spec=FormTable.INSTANCE.get(id).orElseThrow();
                    var fresh=FramePlans.construction(def,spec);
                    h.assertTrue((fresh!=null)==advertised.isPresent(),name+" wrong new construction policy");
                    if (fresh!=null) h.assertTrue(fresh==variant,name+" installed variant differs");
                }
            }
            h.assertTrue(offered==28,"26 structural drawings plus two basin sizes");
            h.assertTrue(FramePlans.legacyRingAvailable(),"Legacy Fusion ring did not resolve on the deployed palette");
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Cannot read construction fixtures",e);
        }
        h.succeed();
    }

    private static void verify(GameTestHelper h, MultiblockPattern pattern) {
        var choices = new HashMap<Character,Set<BlockInfo>>();
        pattern.keys().forEach((key,list) -> choices.put(key,options(list)));
        h.assertTrue(choices.keySet().containsAll(LEGACY.keySet()), "Expected all historical furnace roles");
        for (var entry : choices.entrySet()) {
            char key = entry.getKey();
            var list = entry.getValue();
            h.assertTrue(!list.isEmpty() && !list.contains(BlockInfo.AIR), "No solid stock for " + key);
            for (var weak : LEGACY.getOrDefault(key,List.of()))
                h.assertTrue(!BlockMatcher.anyMatches(pattern.keys().get(key),info(weak)), "Weak " + key + " via tag or id: " + weak);
        }
        for (int turn = 0; turn < 4; turn++) {
            var frame = new HashMap<BlockPos,BlockInfo>();
            frame.put(BlockPos.ZERO,choices.get(pattern.controller()).iterator().next());
            var cells = pattern.cells(turn);
            for (var c : cells) frame.put(new BlockPos(c.dx(),c.dy(),c.dz()),choices.get(c.key()).iterator().next());
            h.assertTrue(frame.size() == 83, "Unexpected shell or overlapping cell");
            com.cybersicilian.exile.rules.multiblock.BlockLookup at =
                    (x,y,z) -> frame.getOrDefault(new BlockPos(x,y,z),BlockInfo.AIR);
            h.assertTrue(FormSearch.missing(pattern,at,turn).isEmpty(), "Valid frame rejected at " + turn);
            var tried = new LinkedHashSet<Character>();
            for (var c : cells) {
                var pos = new BlockPos(c.dx(),c.dy(),c.dz());
                var orig = frame.put(pos,BlockInfo.AIR);
                h.assertTrue(FormSearch.missing(pattern,at,turn).equals(List.of(c)), "Wrong missing cell " + c);
                if (tried.add(c.key())) {
                    for (var option : choices.get(c.key())) {
                        frame.put(pos,option);
                        h.assertTrue(FormSearch.missing(pattern,at,turn).isEmpty(), "Rejected equivalent " + option.id());
                    }
                    for (var weak : LEGACY.getOrDefault(c.key(),List.of())) {
                        frame.put(pos,info(weak));
                        h.assertTrue(FormSearch.missing(pattern,at,turn).equals(List.of(c)), "Weak replacement " + c);
                    }
                }
                frame.put(pos,orig);
            }
        }
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "strict_sintering")
    public static void strictFurnaceAndFrameChoices(GameTestHelper h) {
        var def = MultiblockTable.INSTANCE.get(FURNACE).orElseThrow();
        verify(h, def.pattern());
        var variant = FramePlans.alternative(def,FormTable.INSTANCE.get(FURNACE).orElseThrow());
        h.assertTrue(variant != null, "Missing modular furnace");
        verify(h, variant.pattern());
        for (String name : List.of("sintering_furnace", "fusion_reactor", "machine_shop", "lumber_factory")) {
            var id = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,name);
            var spec = FormTable.INSTANCE.get(id).orElseThrow();
            var modular = FramePlans.alternative(MultiblockTable.INSTANCE.get(id).orElseThrow(),spec);
            var plan = FramePlans.get(id,spec);
            var weak = info(BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:primitive_machine_frame")).orElseThrow());
            h.assertTrue(!BlockMatcher.anyMatches(modular.pattern().keys().get(plan.frame().charAt(0)),weak),
                    "Primitive frame at " + name);
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "strict_furnace_strike")
    public static void rejectGlassThenForm(GameTestHelper h) {
        var hammer = FormGameTest.hammer();
        h.assertTrue(!hammer.isEmpty() && FormGameTest.placeable(FURNACE), "Unavailable full-pack furnace fixture");
        var frame = FormGameTest.build(h,FURNACE,hammer);
        try {
            var c = MultiblockTable.INSTANCE.get(FURNACE).orElseThrow().pattern().cellsOf('V',0).getFirst();
            var pos = frame.controller().offset(c.dx(),c.dy(),c.dz());
            var glazing = h.getBlockState(pos);
            h.setBlock(pos, Blocks.GLASS);
            h.assertTrue(FormGameTest.strikeAt(h,frame.struck(),hammer) != FormService.Outcome.FORMED, "Plain glass formed");
            h.assertTrue(h.getBlockState(pos).is(Blocks.GLASS), "Failed strike changed glass");
            h.setBlock(pos,glazing);
            h.assertTrue(FormGameTest.strikeAt(h,frame.struck(),hammer) == FormService.Outcome.FORMED, "Repair failed");
            h.assertBlockPresent(FormRegistry.MASTER.get(),frame.controller());
        } finally {
            FormGameTest.clear(h,frame);
        }
        h.succeed();
    }
}
