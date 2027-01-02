package com.cybersicilian.exile_core.contamination;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.world.Contamination;
import com.cybersicilian.exile.rules.world.Contamination.Kind;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.AreaExposure;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.body.ExposureTable;
import com.cybersicilian.exile_core.body.ExposureTable.Source;
import com.cybersicilian.exile_core.body.SicknessSources;
import com.cybersicilian.exile_core.mixin.AbstractFurnaceAccess;
import com.mojang.authlib.GameProfile;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.husbandry.abattoir.Abattoir;
import com.cybersicilian.exile_core.world.SaltLicks;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import com.cybersicilian.exile_core.smelting.ThermalRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * #2524, land contamination: written to a chunk, it halves on its kind's half-life (fallout 8 days, a spill 40), a
 * player standing there takes dose by the pack's land row (exile/exposure/nuclear.json), scraping a column's topsoil
 * takes a share once and the soil carries it, scraping every column takes most of it, and rain washes it. The tests run
 * in their own batch and clear their chunk, so no other test's Geiger counter hears them.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ContaminationGameTest {
    private static final GameProfile STANDER =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-000000002524"), "land_contamination_test");
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    private static final long DAY = (long) Contamination.TICKS_PER_DAY;

    private ContaminationGameTest() {}

    @GameTest(template = "empty", batch = "contamination")
    public static void itHalvesOnItsKindsHalfLife(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long chunk = LandContamination.chunk(helper.absolutePos(AT));
        ContaminationData data = ContaminationData.get(level);
        long t0 = LandContamination.now(level);
        try {
            data.add(chunk, Kind.FALLOUT, 100, t0);
            close(helper, data.level(chunk, Kind.FALLOUT, t0 + 8 * DAY), 50, "fallout after 8 days");
            close(helper, data.level(chunk, Kind.FALLOUT, t0 + 24 * DAY), 12.5, "fallout after 24 days");
            data.add(chunk, Kind.SPILL, 100, t0);
            close(helper, data.level(chunk, Kind.SPILL, t0 + 40 * DAY), 50, "a spill after 40 days");
            close(helper, data.level(chunk, t0 + 40 * DAY), 100 / 32.0 + 50, "both together after 40 days");
            data.add(chunk, Kind.FALLOUT, 10, t0 + 8 * DAY);
            close(helper, data.level(chunk, Kind.FALLOUT, t0 + 8 * DAY), 60, "a write settles the decay first");
        } finally {
            data.clear(chunk);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "contamination")
    public static void standingOnItDosesAndScrapingLowersIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Source land = ExposureTable.INSTANCE.sources(ExposureTable.Trigger.AREA).stream()
                .filter(s -> s.where() != null && s.where().minContamination() > 0).findFirst().orElse(null);
        helper.assertTrue(land != null, "a land-contamination area source in the data");
        for (int y = 2; y <= 12; y++) helper.setBlock(new BlockPos(1, y, 1), Blocks.AIR);
        ServerPlayer player = FakePlayerFactory.get(level, STANDER);
        clean(player);
        BlockPos at = helper.absolutePos(AT);
        player.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        long chunk = LandContamination.chunk(at);
        ContaminationData data = ContaminationData.get(level);
        try {
            helper.assertTrue(AreaExposure.bands(player, land) == 0, "clean ground doses nothing");
            LandContamination.add(level, at, Kind.SPILL, 10);
            int bands = AreaExposure.bands(player, land);
            helper.assertTrue(bands == 10, "ten units, ten bands; got " + bands);
            double before = ExileBody.data(player).sicknesses().exposure(land.sickness());
            SicknessSources.expose(player, land, land.amount() * bands);
            close(helper, ExileBody.data(player).sicknesses().exposure(land.sickness()) - before, land.amount() * 10,
                    "a second's dose on ten units");
            helper.assertTrue(AreaExposure.contaminationDose(player) > 0, "the Geiger counter hears the ground");

            double was = LandContamination.at(level, at);
            BlockPos soil = top(level, at);
            double taken = LandContamination.scrape(level, soil, Blocks.DIRT.defaultBlockState());
            close(helper, taken, was * Contamination.scrapeShare(), "one column's topsoil takes its share");
            close(helper, LandContamination.at(level, at), was - taken, "and the chunk keeps the rest");
            helper.assertTrue(LandContamination.scrape(level, soil, Blocks.DIRT.defaultBlockState()) == 0,
                    "a column is scraped once");
            helper.assertTrue(LandContamination.scrape(level, soil.below(8), Blocks.DIRT.defaultBlockState()) == 0,
                    "deep soil is not topsoil");
            helper.assertTrue(LandContamination.scrape(level, top(level, at.east()), Blocks.STONE.defaultBlockState()) == 0,
                    "stone is not topsoil");

            ItemStack dirt = new ItemStack(Items.DIRT);
            LandContamination.carry(dirt, taken);
            helper.assertTrue(LandContamination.load(dirt) > 0, "the scraped soil carries it off");

            double left = LandContamination.at(level, at);
            ChunkPos cp = new ChunkPos(chunk);
            for (int x = cp.getMinBlockX(); x <= cp.getMaxBlockX(); x++) {
                for (int z = cp.getMinBlockZ(); z <= cp.getMaxBlockZ(); z++) {
                    LandContamination.scrape(level, top(level, new BlockPos(x, 0, z)), Blocks.DIRT.defaultBlockState());
                }
            }
            double whole = 1 - Contamination.SCRAPED_WHOLE;
            close(helper, LandContamination.at(level, at), left * whole / (1 - Contamination.scrapeShare()),
                    "every column scraped leaves a fifth of the start");

            double wet = LandContamination.at(level, at);
            LandContamination.wash(level, chunk, Contamination.WASH_HALF_LIFE_DAYS * 1200);
            close(helper, LandContamination.at(level, at), wet / 2, "two days of rain halve it");
        } finally {
            data.clear(chunk);
        }
        helper.succeed();
    }

    /**
     * #2767, done when: wheat harvested on a contaminated chunk carries a load (its seed none), bread baked from it
     * keeps it, and eating either raises radiation exposure; a clean chunk's wheat carries none. Livestock there slow.
     */
    @GameTest(template = "empty", batch = "contamination")
    public static void hotWheatCarriesALoadAndEatingItDoses(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(AT);
        BlockState ripe = ((CropBlock) Blocks.WHEAT).getStateForAge(7);
        long chunk = LandContamination.chunk(at);
        ContaminationData data = ContaminationData.get(level);
        ServerPlayer eater = FakePlayerFactory.get(level, STANDER);
        try {
            data.clear(chunk);
            helper.assertTrue(loadOf(Block.getDrops(ripe, level, at, null), Items.WHEAT) == 0, "a clean chunk's wheat carries none");

            LandContamination.add(level, at, Kind.SPILL, 20);
            List<ItemStack> drops = Block.getDrops(ripe, level, at, null);
            double each = Contamination.foodLoad(LandContamination.at(level, at));
            close(helper, loadOf(drops, Items.WHEAT), each, "hot wheat carries a twentieth of the chunk");
            helper.assertTrue(loadOf(drops, Items.WHEAT_SEEDS) == 0, "its seed stays clean");

            ItemStack wheat = new ItemStack(Items.WHEAT);
            LandContamination.carry(wheat, each);
            double before = exposure(eater);
            LandContamination.eat(eater, wheat);
            close(helper, exposure(eater) - before, Contamination.eatenDose(each), "eating hot wheat doses");

            ItemStack bread = new ItemStack(Items.BREAD);
            LandContamination.carryFrom(bread, List.of(wheat, wheat, wheat));
            close(helper, LandContamination.load(bread), 3 * each, "bread keeps its wheat's load");
            before = exposure(eater);
            NeoForge.EVENT_BUS.post(new LivingEntityUseItemEvent.Finish(eater, bread, 0, ItemStack.EMPTY));
            close(helper, exposure(eater) - before, Contamination.eatenDose(3 * each), "eating the bread doses through the event");

            Cow cow = helper.spawn(EntityType.COW, AT);
            LandContamination.graze(level, chunk, LandContamination.at(level, at), 100);
            helper.assertTrue(cow.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "a cow on hot land sickens");
        } finally {
            data.clear(chunk);
        }
        helper.succeed();
    }

    /**
     * #2797, done when: a hot potato baked in a furnace keeps its load. One smelt at a time through the furnace's own
     * step (the vanilla furnace is retired and never ticks, so the test calls {@code burn}): the baked potato carries the
     * potato's load; a clean potato baked onto it shares the slot (no stall) and the load pools, halving; a third, hot,
     * pools two loads over three potatoes.
     */
    @GameTest(template = "empty", batch = "contamination")
    public static void hotPotatoBakesHot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RecipeHolder<?> recipe = level.getRecipeManager()
                .getRecipeFor(ThermalRecipe.FIRING.get(), new SingleRecipeInput(new ItemStack(Items.POTATO)), level).orElse(null);
        if (recipe == null) {
            ExileCore.LOGGER.info("ContaminationGameTest: no potato smelting recipe; the furnace case is skipped");
            helper.succeed();
            return;
        }
        helper.setBlock(AT, Blocks.FURNACE);
        if (!(helper.<BlockEntity>getBlockEntity(AT) instanceof AbstractFurnaceBlockEntity furnace)) {
            helper.fail("no furnace block entity");
            return;
        }
        NonNullList<ItemStack> items = ((AbstractFurnaceAccess) furnace).exile$items();
        ItemStack hot = hotPotato();
        ItemStack[] feed = {hot, new ItemStack(Items.POTATO), hot};
        double[] want = {HOT, HOT / 2, (HOT * 2) / 3};
        for (int i = 0; i < feed.length; i++) {
            items.set(0, feed[i].copy());
            helper.assertTrue(AbstractFurnaceAccess.exile$burn(level.registryAccess(), recipe, items, furnace.getMaxStackSize(), furnace),
                    "smelt " + (i + 1) + " ran (a loaded output must not stall the furnace)");
            ItemStack out = items.get(2);
            helper.assertTrue(out.is(Items.BAKED_POTATO) && out.getCount() == i + 1, "smelt " + (i + 1) + " gave " + out);
            close(helper, LandContamination.load(out), want[i], "baked potatoes after smelt " + (i + 1));
        }
        helper.succeed();
    }

    /**
     * #2797, done when: a hot potato cooked in a pot keeps its load. A Farmer's Delight pot over magma cooks a beef stew
     * from beef, a carrot and a hot potato; the stew carries the potato's load. Passes as skipped without the mod
     * (run with -PwithFarmersDelight).
     */
    @GameTest(template = "empty", batch = "contamination", timeoutTicks = 400)
    public static void hotPotatoCooksHotInAPot(GameTestHelper helper) {
        if (!ModList.get().isLoaded("farmersdelight")) {
            helper.succeed();
            return;
        }
        helper.setBlock(AT.below(), Blocks.MAGMA_BLOCK);
        helper.setBlock(AT, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("farmersdelight", "cooking_pot")));
        BlockEntity pot = helper.getBlockEntity(AT);
        IItemHandler in = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(AT), Direction.UP);
        if (pot == null || in == null) {
            helper.fail("no cooking pot block entity or input handler");
            return;
        }
        for (ItemStack s : new ItemStack[] {new ItemStack(Items.BEEF), new ItemStack(Items.CARROT), hotPotato()}) {
            for (int i = 0; i < in.getSlots() && !s.isEmpty(); i++) s = in.insertItem(i, s, false);
            if (!s.isEmpty()) {
                helper.fail("the pot refused " + s);
                return;
            }
        }
        helper.succeedWhen(() -> {
            ItemStack meal = meal(pot);
            helper.assertTrue(!meal.isEmpty(), "no meal yet");
            close(helper, LandContamination.load(meal), HOT / meal.getCount(), "the stew keeps the hot potato's load");
        });
    }

    /**
     * #2798, done when: meat carries a load from time spent on hot land wherever the animal is killed. A cow grazing a
     * day on land at 20 units comes three quarters of the way to the land's load; led off (the land cleared), its beef
     * still carries that; four days later half; a cow that never grazed there drops clean beef.
     */
    @GameTest(template = "empty", batch = "contamination")
    public static void grazedMeatStaysHotOffTheLand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(AT);
        long chunk = LandContamination.chunk(at);
        ContaminationData data = ContaminationData.get(level);
        try {
            data.clear(chunk);
            LandContamination.add(level, at, Kind.SPILL, 20);
            double land = LandContamination.at(level, at);
            Cow grazer = helper.spawn(EntityType.COW, AT);
            Cow stranger = helper.spawn(EntityType.COW, AT.east());
            long now = LandContamination.now(level);
            GrazeDose.set(grazer, 0, now - DAY);
            LandContamination.graze(level, chunk, land, (int) DAY);
            double dose = GrazeDose.of(grazer, now);
            close(helper, dose, Contamination.grazed(0, 0, 1, land), "a day's grazing");
            helper.assertTrue(dose > 0 && dose < Contamination.foodLoad(land), "bounded by the land's own load");

            data.clear(chunk);
            GrazeDose.set(stranger, 0, now);   // never grazed hot land
            helper.assertTrue(meatLoad(level, stranger) == 0, "a cow that never grazed there drops clean beef");
            near(helper, meatLoad(level, grazer), dose, "off the land its beef still carries its load");
            GrazeDose.set(grazer, dose, now - (long) (Contamination.CLEAR_HALF_DAYS * DAY));
            near(helper, meatLoad(level, grazer), dose / 2, "four days off the land, half");
        } finally {
            data.clear(chunk);
        }
        helper.succeed();
    }

    /**
     * #2828, done when: a mob tagged {@code #exile_core:livestock} or {@code #exile_core:grazers} takes a body load
     * from grazing hot land. A mod's tagged mob is preferred (the pack's: Meadow's cattle, Wilder Nature's minisheep,
     * the poultry mods), else a tagged vanilla one, so the test also runs where only Exile Core is loaded. An untagged
     * mob that is not an {@code Animal} (a zombie) carries none.
     */
    @GameTest(template = "empty", batch = "contamination")
    public static void aTaggedMobTakesABodyLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(AT);
        long chunk = LandContamination.chunk(at);
        ContaminationData data = ContaminationData.get(level);
        EntityType<?> tagged = BuiltInRegistries.ENTITY_TYPE.stream()
                .filter(t -> t.is(Abattoir.LIVESTOCK) || t.is(SaltLicks.GRAZERS))
                .min(Comparator.comparing(
                        (EntityType<?> t) -> "minecraft".equals(BuiltInRegistries.ENTITY_TYPE.getKey(t).getNamespace())))
                .orElse(null);
        helper.assertTrue(tagged != null, "the livestock and grazer tags list some mob");
        try {
            data.clear(chunk);
            LandContamination.add(level, at, Kind.SPILL, 20);
            double land = LandContamination.at(level, at);
            Entity grazer = helper.spawn(tagged, AT);
            Entity zombie = helper.spawn(EntityType.ZOMBIE, AT.east());
            helper.assertTrue(grazer instanceof Mob && GrazeDose.bodied(grazer),
                    BuiltInRegistries.ENTITY_TYPE.getKey(tagged) + " is tagged, so it carries a body load");
            helper.assertTrue(!GrazeDose.bodied(zombie), "an untagged mob that is not an animal carries none");
            Mob mob = (Mob) grazer;
            long now = LandContamination.now(level);
            GrazeDose.set(mob, 0, now - DAY);
            LandContamination.graze(level, chunk, land, (int) DAY);
            close(helper, GrazeDose.of(mob, now), Contamination.grazed(0, 0, 1, land),
                    BuiltInRegistries.ENTITY_TYPE.getKey(tagged) + "'s day of grazing");
        } finally {
            data.clear(chunk);
        }
        helper.succeed();
    }

    /**
     * #2798, done when: two stacks with different loads merge with the averaged load. Two beef at 0.6 and two at 0.2
     * merge to four at 0.4; four clean beef join them, eight at 0.2.
     */
    @GameTest(template = "empty", batch = "contamination")
    public static void loadedFoodStacksAverage(GameTestHelper helper) {
        ServerPlayer holder = FakePlayerFactory.get(helper.getLevel(), STANDER);
        Inventory inv = holder.getInventory();
        inv.clearContent();
        try {
            inv.setItem(0, beef(2, 1.2));
            inv.setItem(1, beef(2, 0.4));
            FoodStacks.maintain(inv, helper.getLevel());
            helper.assertTrue(inv.getItem(0).getCount() == 4 && inv.getItem(1).isEmpty(), "two loads merge: " + inv.getItem(0));
            close(helper, LandContamination.load(inv.getItem(0)), 0.4, "the load averaged");
            inv.setItem(1, beef(4, 0));
            FoodStacks.maintain(inv, helper.getLevel());
            helper.assertTrue(inv.getItem(0).getCount() == 8 && inv.getItem(1).isEmpty(), "clean joins loaded: " + inv.getItem(0));
            close(helper, LandContamination.load(inv.getItem(0)), 0.2, "the load spread over the clean");
        } finally {
            inv.clearContent();
        }
        helper.succeed();
    }

    /**
     * #2814, done when: a fed animal clears faster, and a calf of hot parents carries a load. Two cows at 1.0 a day ago:
     * the one fed clean wheat now carries what two days off the land leave, the unfed one one day's; a second feeding at
     * once adds nothing; a cow fed hot wheat comes up to the wheat's load. Two cows at 1.0 bred have a calf at 0.5.
     */
    @GameTest(template = "empty", batch = "contamination")
    public static void fedAnimalsClearFasterAndCalvesInherit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long now = LandContamination.now(level);
        Cow fed = helper.spawn(EntityType.COW, AT);
        Cow unfed = helper.spawn(EntityType.COW, AT.east());
        GrazeDose.set(fed, 1, now - DAY);
        GrazeDose.set(unfed, 1, now - DAY);
        GrazeDose.feed(fed, new ItemStack(Items.WHEAT), now);
        close(helper, GrazeDose.of(fed, now), Contamination.cleared(1, 2), "a clean feeding: a day more cleared");
        close(helper, GrazeDose.of(unfed, now), Contamination.cleared(1, 1), "unfed: the day alone");
        double once = GrazeDose.of(fed, now);
        GrazeDose.feed(fed, new ItemStack(Items.WHEAT), now);
        close(helper, GrazeDose.of(fed, now), once, "fed again at once, nothing more");
        ItemStack hot = new ItemStack(Items.WHEAT);
        LandContamination.carry(hot, 1.2);
        GrazeDose.feed(unfed, hot, now);
        close(helper, GrazeDose.of(unfed, now), 1.2, "hot fodder brings it up to its load");

        Cow ma = helper.spawn(EntityType.COW, AT.south());
        Cow pa = helper.spawn(EntityType.COW, AT.south().east());
        GrazeDose.set(ma, 1, now);
        GrazeDose.set(pa, 1, now);
        ma.spawnChildFromBreeding(level, pa);
        // Looked for round the mother: helper.getEntities sees only the 1x1 template's box, which the calf stands
        // outside of (#2917).
        Cow calf = level.getEntitiesOfClass(Cow.class, ma.getBoundingBox().inflate(3), Cow::isBaby).stream().findFirst().orElse(null);
        helper.assertTrue(calf != null, "the pair bred");
        close(helper, GrazeDose.of(calf, now), Contamination.inherited(1, 1), "the calf carries half its parents' load");
        helper.succeed();
    }

    /** #2814: scraped soil at different loads merges, averaged by count; clean soil keeps its own stack. */
    @GameTest(template = "empty", batch = "contamination")
    public static void scrapedSoilStacksAverage(GameTestHelper helper) {
        ServerPlayer holder = FakePlayerFactory.get(helper.getLevel(), STANDER);
        Inventory inv = holder.getInventory();
        inv.clearContent();
        try {
            ItemStack hot = new ItemStack(Items.DIRT, 2);
            LandContamination.carry(hot, 1.2);
            ItemStack warm = new ItemStack(Items.DIRT, 2);
            LandContamination.carry(warm, 0.4);
            inv.setItem(0, hot);
            inv.setItem(1, warm);
            inv.setItem(2, new ItemStack(Items.DIRT, 4));
            FoodStacks.maintain(inv, helper.getLevel());
            helper.assertTrue(inv.getItem(0).getCount() == 4 && inv.getItem(1).isEmpty(), "two loads merge: " + inv.getItem(0));
            close(helper, LandContamination.load(inv.getItem(0)), 0.4, "the load averaged");
            helper.assertTrue(inv.getItem(2).getCount() == 4, "clean soil never dilutes it: " + inv.getItem(2));
        } finally {
            inv.clearContent();
        }
        helper.succeed();
    }

    /**
     * #2817, done when: a hot item never vanishes into a clean stack. One beef at 0.02 beside 63 clean: pooled, each would
     * round under the floor, so the merge is refused and the hot beef keeps its load.
     */
    @GameTest(template = "empty", batch = "contamination")
    public static void aHotItemNeverVanishesIntoClean(GameTestHelper helper) {
        ServerPlayer holder = FakePlayerFactory.get(helper.getLevel(), STANDER);
        Inventory inv = holder.getInventory();
        inv.clearContent();
        try {
            inv.setItem(0, beef(1, 0.02));
            inv.setItem(1, beef(63, 0));
            FoodStacks.maintain(inv, helper.getLevel());
            helper.assertTrue(inv.getItem(0).getCount() == 1 && inv.getItem(1).getCount() == 63, "merge refused: " + inv.getItem(0));
            close(helper, LandContamination.load(inv.getItem(0)), 0.02, "the hot beef keeps its load");
        } finally {
            inv.clearContent();
        }
        helper.succeed();
    }

    /**
     * #2817, done when: fed modded livestock clear. Food outside vanilla's will-it-eat rule (an apple, which a cow never
     * takes) counts only when the hand's stack shrinks by the player's next tick, as a mod's own feeding would take it.
     */
    @GameTest(template = "empty", batch = "contamination")
    public static void foodTheAnimalTookCountsAsFeeding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long now = LandContamination.now(level);
        ServerPlayer feeder = FakePlayerFactory.get(level, STANDER);
        Cow cow = helper.spawn(EntityType.COW, AT);
        GrazeDose.set(cow, 1, now - DAY);
        feeder.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 4));
        FeedWatch.offer(level, feeder, cow, InteractionHand.MAIN_HAND, feeder.getMainHandItem());
        FeedWatch.settle(feeder);
        close(helper, GrazeDose.of(cow, now), Contamination.cleared(1, 1), "refused (the stack kept its count): no feeding");
        FeedWatch.offer(level, feeder, cow, InteractionHand.MAIN_HAND, feeder.getMainHandItem());
        feeder.getMainHandItem().shrink(1);
        FeedWatch.settle(feeder);
        close(helper, GrazeDose.of(cow, now), Contamination.cleared(1, 2), "taken: a clean feeding, a day more cleared");
        feeder.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.succeed();
    }

    /** #2822: with food in both hands, the off hand's offer no longer drops the main hand's, which the cow took. */
    @GameTest(template = "empty", batch = "contamination")
    public static void foodInBothHandsKeepsTheMainHandsFeeding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long now = LandContamination.now(level);
        ServerPlayer feeder = FakePlayerFactory.get(level, STANDER);
        Cow cow = helper.spawn(EntityType.COW, AT);
        GrazeDose.set(cow, 1, now - DAY);
        feeder.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 4));
        feeder.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BREAD, 4));
        FeedWatch.offer(level, feeder, cow, InteractionHand.MAIN_HAND, feeder.getMainHandItem());
        FeedWatch.offer(level, feeder, cow, InteractionHand.OFF_HAND, feeder.getOffhandItem());
        feeder.getMainHandItem().shrink(1);
        FeedWatch.settle(feeder);
        close(helper, GrazeDose.of(cow, now), Contamination.cleared(1, 2), "the main hand's apple, taken, counts");
        feeder.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        feeder.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        helper.succeed();
    }

    private static ItemStack beef(int count, double total) {
        ItemStack s = new ItemStack(Items.BEEF, count);
        if (total > 0) LandContamination.carry(s, total);
        return s;
    }

    /** The load on the beef {@code cow}'s loot table drops, killed where it stands (global loot modifiers applied). */
    private static double meatLoad(ServerLevel level, Cow cow) {
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, cow)
                .withParameter(LootContextParams.ORIGIN, cow.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic())
                .create(LootContextParamSets.ENTITY);
        List<ItemStack> drops = level.getServer().reloadableRegistries().getLootTable(cow.getLootTable()).getRandomItems(params);
        return loadOf(drops, Items.BEEF);
    }

    /** Within the item load's rounding to the hundredth. */
    private static void near(GameTestHelper helper, double got, double want, String what) {
        helper.assertTrue(Math.abs(got - want) <= 0.0051, what + ": want " + want + ", got " + got);
    }

    /** What the test potatoes carry: a load that survives the 0.01 rounding exactly when halved and pooled. */
    private static final double HOT = 0.6;

    private static ItemStack hotPotato() {
        ItemStack potato = new ItemStack(Items.POTATO);
        LandContamination.carry(potato, HOT);
        return potato;
    }

    /** The pot's meal slot, read by name: Exile Core has no compile dependency on Farmer's Delight. */
    private static ItemStack meal(BlockEntity pot) {
        try {
            return (ItemStack) pot.getClass().getMethod("getMeal").invoke(pot);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("the cooking pot has no getMeal", e);
        }
    }

    private static double loadOf(List<ItemStack> drops, Item item) {
        for (ItemStack s : drops) if (s.is(item)) return LandContamination.load(s);
        return 0;
    }

    private static double exposure(ServerPlayer p) {
        return ExileBody.data(p).sicknesses().exposure(Sickness.RADIATION_SICKNESS);
    }

    /**
     * Takes every trace of radiation out of the body. The class's tests share one fake player, whose body lasts the
     * run, and a sickness that has set in takes no more exposure ({@code Sicknesses.expose}): one test that doses past
     * the threshold of 1 would leave every later one reading a gain of 0.
     */
    private static void clean(ServerPlayer p) {
        ExileBody.data(p).sicknesses().ease(Sickness.RADIATION_SICKNESS, Double.MAX_VALUE, Double.MAX_VALUE);
    }

    /** The top block of the column through {@code pos}. */
    private static BlockPos top(ServerLevel level, BlockPos pos) {
        return new BlockPos(pos.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) - 1, pos.getZ());
    }

    @GameTest(template = "empty", batch = "contamination")
    public static void iodineTabletCutsRadiationDoseGain(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Source land = ExposureTable.INSTANCE.sources(ExposureTable.Trigger.AREA).stream()
                .filter(s -> s.where() != null && s.where().minContamination() > 0).findFirst().orElse(null);
        helper.assertTrue(land != null, "a land-contamination area source in the data");
        ServerPlayer player = FakePlayerFactory.get(level, STANDER);
        // Exposure is a share of the dose that sets the sickness in (1): a dose of 10 set it in at once, which empties
        // the exposure the test reads (a gain of 0) and left the shared body sick for the tests after it. A tenth
        // twice over stays well short of it.
        double dose = 0.1;
        try {
            IodineGuard.clear(player);
            clean(player);
            double beforePlain = exposure(player);
            SicknessSources.expose(player, land, dose);
            double plainGain = exposure(player) - beforePlain;
            helper.assertTrue(plainGain > 0, "unprotected radiation exposure gained nothing");

            IodineGuard.take(player);
            helper.assertTrue(IodineGuard.active(player), "iodine guard did not activate");
            double beforeGuarded = exposure(player);
            SicknessSources.expose(player, land, dose);
            double guardedGain = exposure(player) - beforeGuarded;
            close(helper, guardedGain, plainGain * IodineGuard.DOSE_FACTOR, "iodine-guarded radiation gain");
        } finally {
            IodineGuard.clear(player);
            clean(player);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "contamination")
    public static void heavyContaminationIrradiatesGrassSoilAndLogs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos g = new BlockPos(1, 2, 1), d = new BlockPos(2, 2, 1), l = new BlockPos(3, 2, 1), s = new BlockPos(4, 2, 1);
        helper.setBlock(g, Blocks.GRASS_BLOCK);
        helper.setBlock(d, Blocks.DIRT);
        helper.setBlock(l, Blocks.OAK_LOG);
        helper.setBlock(s, Blocks.STONE);
        helper.assertTrue(LandContamination.irradiateAt(level, helper.absolutePos(g), Blocks.MYCELIUM, Blocks.COARSE_DIRT, Blocks.BASALT) == 1,
                "grass column should irradiate");
        helper.assertTrue(LandContamination.irradiateAt(level, helper.absolutePos(d), Blocks.MYCELIUM, Blocks.COARSE_DIRT, Blocks.BASALT) == 1,
                "dirt column should irradiate");
        helper.assertTrue(LandContamination.irradiateAt(level, helper.absolutePos(l), Blocks.MYCELIUM, Blocks.COARSE_DIRT, Blocks.BASALT) == 1,
                "log column should petrify");
        helper.assertTrue(LandContamination.irradiateAt(level, helper.absolutePos(s), Blocks.MYCELIUM, Blocks.COARSE_DIRT, Blocks.BASALT) == 0,
                "stone must stay untouched");
        helper.assertBlockPresent(Blocks.MYCELIUM, g);
        helper.assertBlockPresent(Blocks.COARSE_DIRT, d);
        helper.assertBlockPresent(Blocks.BASALT, l);
        helper.assertBlockPresent(Blocks.STONE, s);
        helper.succeed();
    }

    private static void close(GameTestHelper helper, double got, double want, String what) {
        helper.assertTrue(Math.abs(got - want) < 1e-6 * Math.max(1, Math.abs(want)), what + ": want " + want + ", got " + got);
    }
}
