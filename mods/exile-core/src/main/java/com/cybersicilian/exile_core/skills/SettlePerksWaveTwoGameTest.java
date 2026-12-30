package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.SoilNutrients;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.hunt.HuntTrophies;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Settle perk verbs wired in #1818: Trade Haggler branch, Hunting Trophy Hunter branch, and Farming Cover Crops. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SettlePerksWaveTwoGameTest {
    private SettlePerksWaveTwoGameTest() {}

    @GameTest(template = "empty")
    public static void tradeHagglerPerksQuoteAndDiscount(GameTestHelper h) {
        // Trade perks are for real players only (NicheActs.real turns away a FakePlayer), so these two log in.
        ServerPlayer trader = trader(h, "haggler",
                TradePerks.HARD_BARGAIN, TradePerks.BARTER, TradePerks.FENCE, TradePerks.MASTER_TRADER,
                TradePerks.LEDGER_KEEPING, TradePerks.PERSUADE);
        ServerPlayer plain = trader(h, "plain_buyer");
        try {

        h.assertTrue(TradePerks.secondAsk(trader) && !TradePerks.secondAsk(plain), "Hard Bargain reopens a settled price");
        h.assertTrue(TradePerks.haggleBonus(plain) == 0, "Plain buyer should get no Hard Bargain discount");
        h.assertTrue(TradePerks.barterCredit(trader, 100) == 115, "Barter should add 15% credit");
        h.assertTrue(TradePerks.barterCredit(plain, 100) == 100, "Plain buyer should get unchanged barter credit");

        ItemStack wornPick = new ItemStack(Items.IRON_PICKAXE);
        wornPick.setDamageValue(50);
        h.assertTrue(TradePerks.fallbackQuote(trader, wornPick).isPresent(), "Fence should quote damaged gear");
        h.assertTrue(TradePerks.fallbackQuote(plain, wornPick).isEmpty(), "Plain buyer should not fence damaged gear");

        ItemStack dirt = new ItemStack(Items.DIRT, 4);
        h.assertTrue(TradePerks.fallbackQuote(trader, dirt).isPresent(), "Master Trader should quote any unmarked good");
        MarketBook.record(trader,dirt,8,true);
        MarketBook.record(trader,dirt,12,true);
        MarketBook.sold(trader,dirt,dirt.copyWithCount(2),10);
        var row = PerkAction.state(trader).getCompound(MarketBook.KEY).getCompound("minecraft:dirt");
        h.assertTrue(row.getDouble("buy_best")==2 && row.getDouble("buy")==3 && row.getDouble("sell")==5,
                "Keep best and latest asks distinct from actual bids for a partial stack");
        h.assertTrue(TradePerks.fallbackQuote(trader,wornPick).orElseThrow().copper()>=TradePerks.baseFairUnit(wornPick),
                "Fence cannot lower a Master Trader quote");
        h.assertTrue(!TradePerks.waives(trader,java.util.UUID.randomUUID(),true)
                && !PerkAction.active(trader,"appeal"),"An enquiry cannot spend a daily appeal");
        h.assertTrue(TradePerks.fairPrice(trader, dirt) > 0, "Sharp Eye fairPrice should appraise stack value");
        } finally {
            com.cybersicilian.exile_core.api.MockPlayers.leave(trader);
            com.cybersicilian.exile_core.api.MockPlayers.leave(plain);
        }
        h.succeed();
    }

    private static ServerPlayer trader(GameTestHelper h, String name, String... perks) {
        ServerPlayer p = com.cybersicilian.exile_core.api.MockPlayers.join(h, name);
        p.moveTo(h.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 1.5)));
        for (String perk : perks) com.cybersicilian.exile_core.data.ExileXp.of(p).progress().restorePerk(perk);
        return p;
    }

    @GameTest(template = "empty")
    public static void huntingTrophyScoreAndCoverCrops(GameTestHelper h) {
        Cow cow = h.spawn(EntityType.COW, new BlockPos(2, 2, 2));
        FieldHistory history = new FieldHistory();
        var print = new FeatTrails.Print(cow.blockPosition(),"Cow","Wheat",2100,11000,false,1300,
                "minecraft:cow",cow.getStringUUID());
        history.tracks.add(print);
        var reg = h.getLevel().registryAccess();
        var data = history.save(new net.minecraft.nbt.CompoundTag(),reg);
        h.assertTrue(print.equals(FieldHistory.load(data,reg).tracks.getFirst()),
                "A print must retain its own maker, meal and passing time");
        var old = data.getList("records",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0);
        old.remove("animal");
        old.remove("species");
        var restored = FieldHistory.load(data,reg).tracks.getFirst();
        h.assertTrue(restored.animal().isEmpty() && restored.meal().equals("Wheat"),
                "Legacy tracks stay readable without attributing them to another animal");
        ItemStack trophy = HuntTrophies.trophyFor(cow, 10);
        h.assertTrue(HuntTrophies.score(trophy) > 0, "Dropped hunt trophy should carry a positive Trophy Score");

        // Farm perks look for a real player in the level (NicheActs.real, level.players()): one logs in.
        ServerPlayer farmer = trader(h, "cover_farmer", FarmPerks.COVER_CROPS);
        try {
            farmer.teleportTo(h.absolutePos(new BlockPos(2, 2, 2)).getX(), h.absolutePos(new BlockPos(2, 2, 2)).getY(),
                    h.absolutePos(new BlockPos(2, 2, 2)).getZ());
            SoilNutrients baseGives = new SoilNutrients(0.04, 0.0, 0.0);
            SoilNutrients boosted = FarmPerks.coverCropNitrogen(h.getLevel(), h.absolutePos(new BlockPos(2, 2, 2)),
                    Blocks.WHEAT.defaultBlockState(), baseGives);
            h.assertTrue(boosted.nitrogen() >= 0.08 - 1e-6, "Cover Crops should double legume nitrogen replenishment");
        } finally {
            com.cybersicilian.exile_core.api.MockPlayers.leave(farmer);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void miningForagingAndFarmingWaveTwoPerks(GameTestHelper h) {
        ItemStack helmet = new ItemStack(Items.IRON_HELMET);
        h.assertFalse(MiningPerks.hasLamp(helmet), "Fresh helmet has no lamp");
        h.assertTrue(!MiningPerks.oreGrade(new ItemStack(Items.RAW_IRON)).isEmpty(), "Assayer produces a grade string");

        ItemStack bark = ForagePerks.makeTanBark();
        h.assertTrue(ForagePerks.isTanBark(bark), "Tan Bark bundle should be recognized as tanning bark");
        h.assertTrue(ForagePerks.isWildFibre(new ItemStack(Items.SUGAR_CANE)), "Sugar cane counts as wild fibre");

        BlockPos flower = new BlockPos(3, 2, 3);
        h.setBlock(flower, Blocks.LILY_OF_THE_VALLEY);
        BlockPos found = ForagePerks.findRarestHerb(h.getLevel(), h.absolutePos(new BlockPos(2, 2, 2)));
        h.assertTrue(h.absolutePos(flower).equals(found), "Rare Find should locate the lily of the valley");

        ServerPlayer smudgeFarmer = trader(h, "smudge_farmer", FarmPerks.SMUDGE_POTS);
        try {
            BlockPos pot = new BlockPos(2, 2, 2);
            h.setBlock(pot, Blocks.CAMPFIRE);
            h.assertTrue(FarmPerks.smudgePotNear(h.getLevel(), h.absolutePos(new BlockPos(4, 2, 2))),
                    "Lit campfire within 8 blocks should shelter crops for Smudge Pots");
        } finally {
            com.cybersicilian.exile_core.api.MockPlayers.leave(smudgeFarmer);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void loggingHusbandryAndFarmingWaveThreePerks(GameTestHelper h) {
        // Logging perks are for real players only (NicheActs.real): the sawyer logs in, and logs out at the end.
        ServerPlayer sawyer = trader(h, "wave3_sawyer",
                LoggingPerks.FINE_GRAIN, LoggingPerks.QUARTER_SAWING, LoggingPerks.FROE_WORK, LoggingPerks.PITCH_KILN);
        ItemStack planks = new ItemStack(Items.OAK_PLANKS, 6);
        sawyer.setShiftKeyDown(true);
        LoggingPerks.sawn(sawyer, h.getLevel(), h.absolutePos(new BlockPos(2, 2, 2)), planks);
        h.assertTrue(LoggingPerks.isFineGrain(planks), "Fine Grain should mark hand-sawn planks");
        h.assertTrue(LoggingPerks.isQuarterSawn(planks), "Quarter-Sawing while sneaking should mark planks");
        h.assertTrue(planks.getCount() == 7, "Quarter-Sawing should yield one extra plank");

        ItemStack[] riven = LoggingPerks.riveLog(h.getLevel(), Blocks.OAK_LOG.defaultBlockState());
        h.assertTrue(riven.length == 2 && riven[0].getCount() == 3 && riven[1].getCount() == 2
                && (riven[0].is(Items.OAK_SLAB) || net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(riven[0].getItem()).toString().equals("mcwroofs:oak_roof"))
                && (riven[1].is(Items.OAK_FENCE) || net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(riven[1].getItem()).toString().equals("mcwfences:oak_horse_fence")),
                "Froe Work should rive an oak log into oak roofing and fence rails");
        h.assertTrue(LoggingPerks.isPitch(LoggingPerks.makePitch()), "Pitch Kiln pitch item should carry pitch marker");
        h.assertTrue(LoggingPerks.saplingFor(Blocks.BIRCH_LOG.defaultBlockState()) == Blocks.BIRCH_SAPLING,
                "Coppicing should resolve birch sapling from birch log");

        h.setBlock(new BlockPos(1, 2, 1), Blocks.OAK_LOG);
        h.setBlock(new BlockPos(2, 2, 1), Blocks.OAK_LOG);
        h.setBlock(new BlockPos(3, 2, 1), Blocks.OAK_LOG);
        h.assertTrue(!LoggingPerks.shelteredByWindbreak(h.getLevel(), h.absolutePos(new BlockPos(2, 2, 4))),
                "A wall of placed logs must not count as a planted windbreak");

        // On tilled ground: a crop set over air is broken by the next block set beside it (BushBlock.updateShape),
        // so the carrots uprooted the wheat, then went with it, and the wheat stood beside nothing.
        h.setBlock(new BlockPos(2, 1, 2), Blocks.FARMLAND);
        h.setBlock(new BlockPos(3, 1, 2), Blocks.FARMLAND);
        h.setBlock(new BlockPos(2, 2, 2), Blocks.WHEAT);
        h.setBlock(new BlockPos(3, 2, 2), Blocks.CARROTS);
        h.assertBlockPresent(Blocks.WHEAT, new BlockPos(2, 2, 2));
        h.assertBlockPresent(Blocks.CARROTS, new BlockPos(3, 2, 2));
        h.assertTrue(FarmPerks.hasCompanion(h.getLevel(), h.absolutePos(new BlockPos(2, 2, 2)),
                Blocks.WHEAT.defaultBlockState()), "Wheat beside carrots should count as companion planting");

        h.setBlock(new BlockPos(5, 2, 5), Blocks.FARMLAND);
        h.setBlock(new BlockPos(6, 3, 5), Blocks.DIRT);
        h.assertTrue(FarmPerks.isTerraced(h.getLevel(), h.absolutePos(new BlockPos(5, 2, 5))),
                "Farmland stepped beside higher dirt should count as terraced");

        h.setBlock(new BlockPos(4, 2, 4), Blocks.DANDELION);
        h.assertTrue(HusbandryPerks.hasFlowersNear(h.getLevel(), h.absolutePos(new BlockPos(4, 2, 5))),
                "Hive Reading should detect nearby flowers");

        // Settle Wave 4: Farming, Mining, Hunting, Husbandry completion helpers
        h.assertFalse(FarmPerks.isFruitScion(new ItemStack(Items.APPLE)), "A snack is not a grafted seed");
        h.setBlock(new BlockPos(7, 2, 7), Blocks.IRON_ORE);
        h.setBlock(new BlockPos(7, 2, 8), Blocks.DEEPSLATE_IRON_ORE);
        h.setBlock(new BlockPos(6, 2, 7), Blocks.COPPER_ORE);
        var probe = h.absolutePos(new BlockPos(7, 2, 6));
        h.assertTrue(h.absolutePos(new BlockPos(7, 2, 7)).equals(MiningVeins.findNearestOre(h.getLevel(), probe, 2, 1)),
                "Lodestar must find the closer vein even when it lies at an odd offset");
        h.assertTrue(MiningVeins.neighbours(h.getLevel(), h.absolutePos(new BlockPos(7, 2, 7)),
                Blocks.IRON_ORE, 1).isEmpty(), "The first break already fills a one-block limit");
        h.assertTrue(MiningVeins.countVein(h.getLevel(), h.absolutePos(new BlockPos(7, 2, 7)), Blocks.IRON_ORE) == 2,
                "Vein Map should count 2 connected iron ore blocks");
        h.assertTrue(HusbandryPerks.isParlourStation(Blocks.CAULDRON.defaultBlockState()),
                "Cauldron counts as a Milking Parlour station");
        h.assertTrue(!HusbandryPerks.isParlourStation(Blocks.HOPPER.defaultBlockState()),
                "An ordinary storage hopper must not attract livestock");
        var sire = h.spawn(EntityType.COW,new BlockPos(3,2,3));
        var dam = h.spawn(EntityType.COW,new BlockPos(4,2,3));
        var calf = h.spawn(EntityType.COW,new BlockPos(5,2,3));
        StockHandling.inherit(calf,sire,dam,null);
        h.assertTrue(!HusbandryPerks.isDraftStock(calf),"Ordinary parents do not train a cart animal");
        sire.getPersistentData().putBoolean(HusbandryPerks.DRAFT_KEY,true);
        dam.getPersistentData().putBoolean(HusbandryPerks.DRAFT_KEY,true);
        StockHandling.inherit(calf,sire,dam,null);
        h.assertTrue(HusbandryPerks.isDraftStock(calf),"Draft stock breeds true");

        // Settle Wave 5: Foraging & Logging completion helpers
        var berry = Blocks.SWEET_BERRY_BUSH.defaultBlockState();
        var age = net.minecraft.world.level.block.SweetBerryBushBlock.AGE;
        h.assertTrue(!WildSurvey.harvestable(berry.setValue(age,1))
                        && WildSurvey.harvestable(berry.setValue(age,2))
                        && !WildSurvey.harvestable(Blocks.STONE.defaultBlockState()),
                "Season Sense should guide to ripe fruit and skip unripe bushes and stone");
        h.assertTrue(ForagePerks.isGlowJar(ForagePerks.makeGlowJar()), "Glowkeeper Glow Jar should carry marker");
        h.assertTrue(LoggingPerks.isCurvedBeam(LoggingPerks.makeCurvedBeam(Blocks.OAK_LOG.defaultBlockState())),
                "Curved Timber beam should carry curved-beam marker");
        h.assertTrue(LoggingPerks.logForSapling(Blocks.SPRUCE_SAPLING.defaultBlockState()) == Blocks.SPRUCE_LOG,
                "Living Timber should map spruce sapling to spruce log");

        // Settle Wave 6: Agility, Exploration, Trade completion helpers (100% of Settle live)
        h.assertTrue(MovePerks.isRopeOrChain(Blocks.CHAIN.defaultBlockState()), "Chain counts for Rope Climb");
        ItemStack map = new ItemStack(Items.FILLED_MAP);
        h.assertTrue(ExplorationPerks.stampContour(map, 67) == 64, "Contour should quantize elevation to 8-block band");
        h.assertTrue(ExplorationPerks.stampContour(map, -1) == -8, "A negative height must stay in its own contour band");
        com.cybersicilian.exile_core.api.MockPlayers.leave(sawyer);
        h.succeed();
    }
}
