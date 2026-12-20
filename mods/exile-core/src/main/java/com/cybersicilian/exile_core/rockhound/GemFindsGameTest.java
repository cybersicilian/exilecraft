package com.cybersicilian.exile_core.rockhound;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.bestiary.GemStacks;
import com.cybersicilian.exile_core.pottery.KilnRecipes;
import com.cybersicilian.exile_core.pottery.PotteryTables;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Gem finds (#1512, docs/gemstones.md § Finds), every road at once:
 * <ul>
 *   <li>Every home: each rockhounding row (not a heart, not a block that is itself the find) fits a block of its rock
 *       at its depth, in its biome and ring, and its find is that gem's rough: the uncut gem at no less than its floor,
 *       or its rough or specimen item. A row whose gem, biome or rough this game lacks is reported and passed over
 *       (a mod missing from the test run), never silently.</li>
 *   <li>Baking: a kiln fires an amethyst shard into citrine rough (the vanilla furnace is retired, #2409).</li>
 * </ul>
 * The biome can't be set under a GameTest structure, so a home's fit is asked of its row with that biome's holder;
 * the ring lookup is swapped for the row's ring while the find rolls, and put back.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GemFindsGameTest {
    private GemFindsGameTest() {}

    @GameTest(template = "empty", batch = "rockhound")
    public static void everyGemHomeFindsItsRough(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        ServerPlayer player = MockPlayers.join(helper, "gem_homes");
        BiFunction<ServerLevel, BlockPos, String> rings = ExileServices.ringLookup();
        List<String> failed = new ArrayList<>(), skipped = new ArrayList<>();
        int checked = 0;
        try {
            for (SpecimenTable.Row row : SpecimenTable.rows()) {
                if (row.heart() > 0 || row.itself()) continue;
                Optional<Block> host = BuiltInRegistries.BLOCK.getTag(row.in()).flatMap(t -> t.stream().findFirst()).map(Holder::value);
                Optional<Holder<Biome>> biome = biome(level, at, row);
                if (host.isEmpty() || biome.isEmpty()) { skipped.add(row.result() + (host.isEmpty() ? " (no rock)" : " (no biome)")); continue; }
                if (row.gem() != null && GemStacks.stack(row.gem()).isEmpty()) { skipped.add(row.result() + " (no gem " + row.gem() + ")"); continue; }
                BlockState rock = host.get().defaultBlockState();
                BlockPos band = new BlockPos(at.getX(), Mth.clamp(at.getY(), row.minY(), row.maxY()), at.getZ());
                if (!row.fits(rock, band, biome.get())) { failed.add(row.result() + " does not fit its own rock " + rock); continue; }
                ExileServices.installRings((l, p) -> row.ring());
                if (!row.inRing(level, band)) { failed.add(row.result() + " is not in its own ring"); continue; }
                ItemStack find = SpecimenModifier.find(player, level, band, row, level.getRandom());
                if (find.isEmpty()) { skipped.add(row.result() + " (no such item)"); continue; }
                String wrong = wrong(row, find);
                if (wrong != null) failed.add(wrong);
                checked++;
            }
        } finally {
            ExileServices.installRings(rings);
            MockPlayers.leave(player);
        }
        if (!skipped.isEmpty()) ExileCore.LOGGER.warn("Gem homes passed over (missing in this run): {}", skipped);
        if (!failed.isEmpty()) { helper.fail(String.join("; ", failed)); return; }
        if (checked == 0) { helper.fail("no gem home could be checked"); return; }
        helper.succeed();
    }

    /** What is wrong with a row's find, or null: a gem row's gem at no less than its floor, else the row's own item. */
    private static String wrong(SpecimenTable.Row row, ItemStack find) {
        if (row.gem() == null) {
            return BuiltInRegistries.ITEM.getKey(find.getItem()).equals(row.result()) ? null : row.result() + " found " + find;
        }
        if (!GemStacks.gem(find).map(row.gem()::equals).orElse(false)) return row.result() + " found " + find + ", not " + row.gem();
        int purity = GemStacks.purity(find).map(GemStacks.PURITIES::indexOf).orElse(-1);
        return purity >= row.minPurity() ? null : row.result() + " came at purity " + purity + ", under its floor " + row.minPurity();
    }

    /** The biome the row is found in: its own, the first of its tag, or (for a row found anywhere) the one here. */
    private static Optional<Holder<Biome>> biome(ServerLevel level, BlockPos at, SpecimenTable.Row row) {
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        if (row.biomeKey() != null) return biomes.getHolder(row.biomeKey()).<Holder<Biome>>map(h -> h);
        if (row.biome() != null) return biomes.getTag(row.biome()).flatMap(t -> t.stream().findFirst());
        return Optional.of(level.getBiome(at));
    }

    /**
     * The vanilla furnace is retired and never ticks ({@code RetiredFurnaceMixin}, #2409), so the bake is the kiln's:
     * it fires any smelting recipe its rules don't send elsewhere ({@link KilnRecipes#firing}), in a pit as in a built
     * kiln, and the amethyst recipe is neither metal work nor food.
     */
    @GameTest(template = "empty", batch = "rockhound")
    public static void aKilnBakesAmethystIntoCitrine(GameTestHelper helper) {
        ItemStack shard = new ItemStack(Items.AMETHYST_SHARD);
        net.minecraft.resources.ResourceLocation citrine = BuiltInRegistries.ITEM.getKey(Specimens.ROUGH_CITRINE.get());
        for (boolean built : new boolean[] {false, true}) {
            String kiln = built ? "a built kiln" : "a pit kiln";
            PotteryTables.Firing firing = KilnRecipes.firing(helper.getLevel(), shard, built);
            helper.assertTrue(firing != null, kiln + " turns an amethyst shard away: "
                    + KilnRecipes.refusal(helper.getLevel(), shard, built));
            helper.assertTrue(firing.result().equals(citrine) && firing.count() == 1,
                    kiln + " bakes an amethyst shard into " + firing.count() + " " + firing.result() + ", not one citrine rough");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "rockhound")
    public static void outwashPebblesAndTitansRestBlackOpalRollTheirGems(GameTestHelper helper) {
        if (!net.neoforged.fml.ModList.get().isLoaded("exile_wilderness")
                || !net.neoforged.fml.ModList.get().isLoaded("exile_tinkers")) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        ServerPlayer player = MockPlayers.join(helper, "gem_finds_3272");
        BiFunction<ServerLevel, BlockPos, String> rings = ExileServices.ringLookup();
        try {
            record Check(String id, String gem, String host, String biome, ItemStack tool, ItemStack wrongTool) {}
            for (Check c : List.of(
                    new Check("exile_core:gem/alexandrite_pebble", "exile_tinkers:chrysoberyl/alexandrite",
                            "minecraft:gravel", "exile_wilderness:outwash_plain", new ItemStack(Items.IRON_SHOVEL), new ItemStack(Items.IRON_PICKAXE)),
                    new Check("exile_core:gem/kunzite_pebble", "exile_tinkers:single/kunzite",
                            "minecraft:gravel", "exile_wilderness:outwash_plain", new ItemStack(Items.IRON_SHOVEL), new ItemStack(Items.IRON_PICKAXE)),
                    new Check("exile_core:gem/black_opal", "exile_tinkers:opal/black_opal",
                            "exile_wilderness:opalised_bone", "exile_wilderness:titans_rest", new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_SHOVEL)))) {
                SpecimenTable.Row row = SpecimenTable.row(net.minecraft.resources.ResourceLocation.parse(c.id())).orElse(null);
                if (row == null) { helper.fail("missing specimen row " + c.id()); return; }
                Optional<Block> host = BuiltInRegistries.BLOCK.getOptional(net.minecraft.resources.ResourceLocation.parse(c.host()));
                Optional<Holder<Biome>> biome = biome(level, at, row);
                if (host.isEmpty() || biome.isEmpty() || row.biomeKey() == null
                        || !row.biomeKey().location().toString().equals(c.biome())) {
                    helper.fail("missing or incorrect host/biome for " + c.id()); return;
                }
                if (!row.dugWith(c.tool()) || row.dugWith(c.wrongTool()) || row.chance() <= 0) {
                    helper.fail("incorrect tool or chance for " + c.id()); return;
                }
                if (!row.fits(host.get().defaultBlockState(), at, biome.get())) { helper.fail(c.id() + " refused its host/biome"); return; }
                ExileServices.installRings((l, p) -> row.ring());
                ItemStack find = SpecimenModifier.find(player, level, at, row, level.getRandom());
                String err = wrong(row, find);
                if (err != null || !c.gem().equals(row.gem())) { helper.fail(c.id() + ": expected " + c.gem() + "; " + err); return; }
            }
            helper.succeed();
        } finally {
            ExileServices.installRings(rings);
            MockPlayers.leave(player);
        }
    }
}
