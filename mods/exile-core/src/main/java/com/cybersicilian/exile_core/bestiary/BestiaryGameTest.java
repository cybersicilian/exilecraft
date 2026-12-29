package com.cybersicilian.exile_core.bestiary;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile.rules.bestiary.DietScan;
import com.cybersicilian.exile.rules.bestiary.Ecology;
import com.cybersicilian.exile.rules.bestiary.Specimen.Book;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.fossils.FossilRevivals;
import com.cybersicilian.exile_core.compat.fossils.LegacyFoods;
import com.cybersicilian.exile_core.data.ExileXp;
import com.mojang.authlib.GameProfile;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The book on a real server: pages load from the data packs, studies advance stages and reveal fields. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BestiaryGameTest {
    private static final ResourceLocation ZOMBIE = BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.ZOMBIE);
    private static final ResourceLocation COW = BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.COW);
    private static final String WHEAT = BuiltInRegistries.ITEM.getKey(Items.WHEAT).toString();

    private BestiaryGameTest() {}

    /**
     * A fresh player with its own studies. Not the mock server player: its login runs First Aid's handler, which
     * cannot send its sync payload on the test server's connection.
     */
    private static ServerPlayer player(GameTestHelper helper) {
        return FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "bestiary-test"));
    }

    @GameTest(template = "empty")
    public static void loaderFindsEveryNamespacesPages(GameTestHelper helper) {
        if (BestiaryBook.get(EntityType.ZOMBIE).isEmpty() || BestiaryBook.get(EntityType.SKELETON).isEmpty()) {
            helper.fail("Core's vanilla pages did not load");
            return;
        }
        if (ModList.get().isLoaded("exile_frontier")
                && BestiaryBook.get(ResourceLocation.fromNamespaceAndPath("exile_frontier", "tolling_bell")).isEmpty()) {
            helper.fail("Frontier is loaded but its pages were not");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void fieldGuideDiscoverySurvivesLedgerSync(GameTestHelper helper) {
        ServerPlayer p = player(helper);
        ResourceLocation id = ModList.get().isLoaded("wildernature")
                ? ResourceLocation.parse("wildernature:cassowary") : COW;
        BestiaryView before = BestiaryView.read(Bestiary.view(p).write());
        if (!before.locked().contains(id.toString()) || !before.pages().isEmpty()) {
            helper.fail("Expected a locked entry for " + id);
            return;
        }
        Bestiary.study(p, id, 1);
        BestiaryView after = BestiaryView.read(Bestiary.view(p).write());
        if (after.locked().contains(id.toString()) || after.total() != before.total()
                || after.pages().stream().noneMatch(page -> page.entity().equals(id.toString())
                        && page.shows(Field.NAME) && page.shows(Field.SKETCH) && !page.shows(Field.LORE))) {
            helper.fail("First study did not open the expected entry for " + id);
            return;
        }
        SpecimenView cabinet = SpecimenView.read(Specimens.view(p).write());
        if (!cabinet.locked().get(Book.HERBARIUM).contains("quercus_robur")
                || !cabinet.locked().get(Book.LAPIDARY).contains("diamond") || !cabinet.pages().isEmpty()) {
            helper.fail("Fresh guides should carry the locked oak and diamond without their contents");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void studiesAdvanceStagesAndReveals(GameTestHelper helper) {
        ServerPlayer p = player(helper);
        if (!Bestiary.revealed(p, ZOMBIE).isEmpty()) {
            helper.fail("A page with no study reveals something");
            return;
        }
        Bestiary.study(p, ZOMBIE, 1);
        Set<Field> one = Bestiary.revealed(p, ZOMBIE);
        if (Bestiary.stage(p, ZOMBIE) != 1 || !one.equals(EnumSet.of(Field.NAME, Field.SKETCH))) {
            helper.fail("One study should reveal name and sketch only, got " + one);
            return;
        }
        if (!ExileXp.of(p).progress().seen(BestiaryEntry.firstKey("minecraft:zombie", 1))) {
            helper.fail("Reaching stage 1 did not record its first");
            return;
        }
        Bestiary.study(p, ZOMBIE, 4);
        Set<Field> five = Bestiary.revealed(p, ZOMBIE);
        if (Bestiary.stage(p, ZOMBIE) != 2 || !five.contains(Field.HABITAT) || !five.contains(Field.LEVEL) || five.contains(Field.DROPS)) {
            helper.fail("Five studies should reach stage 2 (habitat and level, not drops), got " + five);
            return;
        }
        BestiaryView.Page page = Bestiary.view(p).pages().get(0);
        if (page.level() <= 0 || !page.drops().isEmpty() || !page.shows(Field.HABITAT) || page.shows(Field.LORE)) {
            helper.fail("The Ledger page leaks or omits fields: " + page);
            return;
        }
        if (page.track().studies() != 5 || page.track().reached() != 2 || page.track().next().map(u -> u.at()).orElse(0) != 10) {
            helper.fail("The Ledger page's bar should stand at 5 of the 10 studies its next unlock needs: " + page.track());
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void explorationNinetyNineFillsAPageInOneStudy(GameTestHelper helper) {
        ServerPlayer p = player(helper);
        ExileXp.of(p).progress().restoreXp(Skill.EXPLORATION, XpCurve.xpForLevel(Bestiary.ONE_STUDY_LEVEL));
        Bestiary.study(p, ZOMBIE, 1);
        if (!Bestiary.revealed(p, ZOMBIE).contains(Field.LORE)) {
            helper.fail("At Exploration 99 one study should fill the page");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void natureIsReadOffTheCreatures(GameTestHelper helper) {
        BestiaryNature.readNow(helper.getLevel().getServer());
        if (!BestiaryNature.traits("minecraft:zombie").contains("sun") || BestiaryNature.traits("minecraft:husk").contains("sun")
                || !BestiaryNature.traits("minecraft:husk").contains("undead")) {
            helper.fail("Zombies burn by day and husks don't, got " + BestiaryNature.traits("minecraft:zombie") + " and " + BestiaryNature.traits("minecraft:husk"));
            return;
        }
        Ecology wolf = BestiaryNature.ecology("minecraft:wolf"), sheep = BestiaryNature.ecology("minecraft:sheep");
        if (!wolf.hunts().known().contains("minecraft:sheep") || !sheep.huntedBy().known().contains("minecraft:wolf")
                || wolf.hunts().known().contains(Ecology.PEOPLE)) {
            helper.fail("Wolves hunt sheep and leave people alone, got " + wolf + " and " + sheep);
            return;
        }
        Ecology creeper = BestiaryNature.ecology("minecraft:creeper"), frog = BestiaryNature.ecology("minecraft:frog");
        if (!creeper.flees().known().contains("minecraft:cat") || !creeper.hunts().known().contains(Ecology.PEOPLE)
                || !frog.hunts().known().contains("minecraft:slime")) {
            helper.fail("Creepers hunt you and flee cats, frogs eat slimes, got " + creeper + " and " + frog);
            return;
        }
        helper.succeed();
    }

    /** #1817: a cow's foods are read off the cow itself (it breeds on wheat, not stone). */
    @GameTest(template = "empty")
    public static void dietReadsWhatACreatureEats(GameTestHelper helper) {
        Cow cow = helper.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        List<String> foods = Diet.of(cow, Diet.everyItem());
        cow.discard();
        if (!foods.contains(WHEAT) || foods.contains(BuiltInRegistries.ITEM.getKey(Items.STONE).toString())) {
            helper.fail("A cow eats wheat and not stone, got " + foods);
            return;
        }
        helper.succeed();
    }

    /** #3489: a diet read a piece a tick names the same foods as one read at once, and stops when its time is up. */
    @GameTest(template = "empty", batch = "bestiary_diet_scan")
    public static void aDietReadInPiecesIsTheSameDiet(GameTestHelper helper) {
        Cow cow = helper.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        List<ItemStack> items = Diet.everyItem();
        List<String> atOnce = Diet.of(cow, items);
        DietScan<ItemStack> scan = Diet.scan(cow, items, null);
        cow.discard();
        int pieces = 1;
        // The time is already up at each look, so every piece is one batch.
        while (!scan.run(() -> 1L, 0L)) pieces++;
        if (pieces < items.size() / DietScan.BATCH) {
            helper.fail("A reading out of time should stop after each batch, took " + pieces + " pieces for " + items.size() + " items");
            return;
        }
        if (!Diet.names(scan.liked()).equals(atOnce) || !atOnce.contains(WHEAT)) {
            helper.fail("Read in pieces a cow eats " + Diet.names(scan.liked()) + ", at once " + atOnce);
            return;
        }
        helper.succeed();
    }

    /**
     * #3489: a Fossils Legacy animal asked only about Legacy's feeder foods eats what it eats when asked about every
     * item. Without Legacy there is nothing to check; with it, no animal narrowed means its names moved.
     */
    @GameTest(template = "empty", batch = "bestiary_diet_scan")
    public static void legacyAnimalsEatTheSameAskedOnlyAboutFeederFoods(GameTestHelper helper) {
        if (!ModList.get().isLoaded(FossilRevivals.MODID)) {
            helper.succeed();
            return;
        }
        LegacyFoods legacy = new LegacyFoods(helper.getLevel().registryAccess());
        List<ItemStack> items = Diet.everyItem();
        int checked = 0;
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (!id.getNamespace().equals(FossilRevivals.MODID) || !(type.create(helper.getLevel()) instanceof LivingEntity body)) continue;
            var mayEat = legacy.mayEat(body);
            if (mayEat == null) continue;
            DietScan<ItemStack> narrow = Diet.scan(body, items, mayEat);
            List<String> few = Diet.names(narrow.finish()), all = Diet.of(body, items);
            if (!few.equals(all)) {
                helper.fail(id + " eats " + all + " but asked about the feeder foods only it eats " + few);
                return;
            }
            if (narrow.asked() > legacy.size()) {
                helper.fail(id + " was asked about " + narrow.asked() + " items, more than the " + legacy.size() + " feeder foods");
                return;
            }
            if (++checked == 2) break;   // each full asking is the slow one; two diets are enough
        }
        if (checked == 0) {
            helper.fail("No Fossils Legacy animal was asked about the feeder foods only (" + legacy.size() + " read): Legacy's names moved");
            return;
        }
        helper.succeed();
    }

    /** #1817: learned foods, counts and first sightings survive a save and load; a fake player learns nothing. */
    @GameTest(template = "empty")
    public static void studiesKeepFoodsThroughSaving(GameTestHelper helper) {
        BestiaryStudies before = new BestiaryStudies();
        before.add(COW, 3);
        if (!before.learnFood(COW, WHEAT) || before.learnFood(COW, WHEAT)) {
            helper.fail("A food is new once, then known");
            return;
        }
        before.noteSeen(COW, "minecraft:plains");
        BestiaryStudies after = new BestiaryStudies();
        after.deserializeNBT(helper.getLevel().registryAccess(), before.serializeNBT(helper.getLevel().registryAccess()));
        if (after.count(COW) != 3 || !after.knowsFood(COW, WHEAT) || after.knowsFood(ZOMBIE, WHEAT)
                || !"minecraft:plains".equals(after.seenIn(COW))) {
            helper.fail("Saving lost the studies: count " + after.count(COW) + ", seen in " + after.seenIn(COW));
            return;
        }
        BestiaryNature.readNow(helper.getLevel().getServer());
        BestiaryEntry page = BestiaryBook.of(COW).orElse(null);
        // a cow folded under another species' page keys its foods there, so only its own page is checked
        if (page != null && page.entity().equals(COW.toString())) {
            List<String> partial = Diet.known(page, after, false), full = Diet.known(page, after, true);
            if (!partial.equals(List.of(WHEAT)) || !full.containsAll(partial)) {
                helper.fail("The page should name only the learned wheat until full, got " + partial + " / " + full);
                return;
            }
        }
        ServerPlayer p = player(helper);
        Cow cow = helper.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        Diet.offer(p, cow, new ItemStack(Items.WHEAT));
        cow.discard();
        if (Bestiary.studies(p).knowsFood(COW, WHEAT) || Bestiary.studies(p).count(COW) != 0) {
            helper.fail("A fake player learned a food by offering it");
            return;
        }
        helper.succeed();
    }

    /** #3243: dying to an armed mob records killer, gear and harmful effects on the player and on that creature's page. */
    @GameTest(template = "empty")
    public static void deathRecapRecordsKillerGearAndEffectsOnBestiaryPage(GameTestHelper helper) {
        ServerPlayer p = player(helper);
        net.minecraft.world.entity.monster.Zombie killer = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        killer.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        killer.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200));
        Bestiary.killedBy(p, helper.getLevel().damageSources().mobAttack(killer));
        killer.discard();

        LastIteration last = Bestiary.lastDeath(p);
        if (!"minecraft:zombie".equals(last.entity())
                || !last.gear().contains("minecraft:iron_sword")
                || !last.gear().contains("minecraft:iron_helmet")
                || !last.effects().contains("minecraft:poison")) {
            helper.fail("LastIteration missed killer, gear or effect: " + last);
            return;
        }
        BestiaryView round = BestiaryView.read(Bestiary.view(p).write());
        BestiaryView.Page page = round.pages().stream().filter(pg -> "minecraft:zombie".equals(pg.entity())).findFirst().orElse(null);
        if (page == null || !page.lastDeath().equals(last)) {
            helper.fail("Bestiary page did not carry the LastIteration recap: " + page);
            return;
        }
        helper.succeed();
    }
}
