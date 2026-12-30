package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.role.work.CampNeeds;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Recipe resolution only. No town, item or worker is created. The separate founding test observes real deliveries. */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CampCraftGameTest {
    private CampCraftGameTest() {}

    private static ResourceLocation key(Item item) { return BuiltInRegistries.ITEM.getKey(item); }

    @GameTest(template = "field", batch = "pioneer_chain")
    public static void shelterOrdersUseOnlyAvailableInputs(GameTestHelper h) {
        if (ModList.get().isLoaded("exile_tinkers") && ModList.get().isLoaded("meadow")) {
            for (String wood : java.util.List.of("birch", "oak")) run(h, wood);
        }
        h.succeed();
    }

    private static void run(GameTestHelper h, String wood) {
        var level = h.getLevel();
        var log = ResourceLocation.parse("minecraft:" + wood + "_log");
        var planks = CampNeeds.item("minecraft:" + wood + "_planks");
        var steps = CampNeeds.item("minecraft:" + wood + "_stairs");
        var blade = ResourceLocation.parse(CampNeeds.BLADE);
        var fibre = ResourceLocation.parse(CampNeeds.FIBRE);
        var stock = new HashMap<ResourceLocation, Long>();
        stock.put(log, 128L);
        stock.put(fibre, 160L);
        var order = Map.of(planks, 88, steps, 96, CampNeeds.item("exile_core:workbench"), 2,
                CampNeeds.item("meadow:straw_bed"), 4, CampNeeds.item("exile_core:wattle_door"), 4,
                Items.COMPOSTER, 1, Items.TORCH, 6);
        h.assertTrue(BuildCrafts.quote(level, order, Map.of(), Map.of(), new CampWorkshop(Map.of())).isEmpty(),
                "quoted a free shelter");
        var need = new CampNeeds(true, true, true, true, true, true, true, true, true, 2, true);
        h.assertTrue(new CampWorkshop(Map.of(key(Items.FLINT), 1L)).first(level, need, k -> false).isEmpty(),
                "one piece doubled as hammer and blade");
        var blank = Map.of(key(Items.FLINT), 1L, ResourceLocation.parse("exile_tinkers:loose_stone"), 1L);
        var knife = new CampWorkshop(blank).first(level, need, k -> false).orElseThrow();
        h.assertTrue(CampNeeds.blade(knife.product()) && knife.took().values().stream().mapToInt(n -> n).sum() == 2,
                "wrong first tool " + knife);
        var cord = ResourceLocation.parse(CampNeeds.CORD);
        var handle = Map.of(log, 1L, key(Items.STICK), 3L, fibre, 4L, cord, 1L);
        var held = new CampWorkshop(handle).forFittings(need);
        h.assertTrue(held.equals(Map.of(key(Items.STICK), 1L, fibre, 1L)) && handle.size() == 4,
                "door spent the last tool inputs " + held);
        var furnished = new CampNeeds(true, false, false, false, false, false, false, false, false, 0, false);
        h.assertTrue(new CampWorkshop(handle).forFittings(furnished).equals(handle), "stale tool hold");
        var bark = ResourceLocation.parse(CampNeeds.BARK);
        var stripped = ResourceLocation.parse("minecraft:stripped_" + wood + "_log");
        var shortage = Map.of(log, 75L, blade, 2L, key(Items.STICK), 4L,
                ResourceLocation.parse("exile_tinkers:loose_granite"), 3L,
                ResourceLocation.parse("exile_tinkers:loose_stone"), 3L);
        var pick = new CampNeeds(true, false, false, true, false, false, false, false, true, 0, false);
        var peel = new CampWorkshop(shortage).first(level, pick, k -> false).orElseThrow();
        h.assertTrue(peel.item() == CampNeeds.item(CampNeeds.BARK) && peel.gave() == 2
                && peel.took().equals(Map.of(BuiltInRegistries.ITEM.get(log), 2))
                && peel.remainder().is(BuiltInRegistries.ITEM.get(stripped)) && peel.remainder().getCount() == 2,
                "lost wood or free bark " + peel);
        var next = new HashMap<>(shortage);
        next.put(log, 73L);
        next.put(stripped, 2L);
        next.put(bark, 2L);
        var formed = new CampWorkshop(next).first(level, pick, k -> false).orElseThrow();
        h.assertTrue(formed.product().is(CampNeeds.item("tconstruct:pickaxe")) && formed.whittle()
                && formed.took().getOrDefault(CampNeeds.item(CampNeeds.BARK), 0) == 2
                && !formed.took().containsKey(CampNeeds.item(CampNeeds.CORD)), "unpaid pick " + formed);
        next.remove(log);
        next.put(bark, 1L);
        h.assertTrue(new CampWorkshop(next).first(level, pick, k -> false).isEmpty(), "peeled a stripped log twice");
        h.assertTrue(new CampWorkshop(shortage).first(level, pick, k -> k.equals(CampNeeds.BARK)).isEmpty(),
                "duplicate bark order");
        stock.put(blade, 1L);
        int pegs = 0;
        for (int round = 0; round < 200; round++) {
            Map<Item, Integer> wanted = new HashMap<>();
            order.forEach((item, amount) -> {
                int left = amount - stock.getOrDefault(key(item), 0L).intValue();
                if (left > 0) wanted.put(item, left);
            });
            if (wanted.isEmpty()) {
                h.assertTrue(stock.get(log) < 128 && stock.get(fibre) < 160 && stock.get(blade) == 1 && pegs > 0,
                        "unpaid intermediate goods " + stock);
                return;
            }
            var snapshot = Map.copyOf(stock);
            var batch = BuildCrafts.quote(level, wanted, snapshot, Map.of(), new CampWorkshop(snapshot))
                    .orElseThrow(() -> new IllegalStateException("unpayable " + wanted + " from " + stock));
            h.assertTrue(!batch.took().isEmpty() && batch.gave() > 0, "invalid quote " + batch);
            for (var part : batch.took().entrySet()) {
                var id = key(part.getKey());
                h.assertTrue(part.getValue() > 0 && stock.merge(id, -(long) part.getValue(), Long::sum) >= 0,
                        "overspent " + batch + " from " + snapshot);
            }
            if (batch.whittle()) {
                h.assertTrue(stock.get(blade) == 0, "not borrowed");
                stock.put(blade, 1L);
                pegs += batch.gave();
            }
            stock.merge(key(batch.item()), (long) batch.gave(), Long::sum);
        }
        h.fail("cyclic bill " + stock);
    }
}
