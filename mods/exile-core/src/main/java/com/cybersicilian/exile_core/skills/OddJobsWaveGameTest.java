package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.company.CompanyGameTest;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.EatingPerks;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.implant.CyberneticsPerks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Odd-jobs perk verbs wired in #1821: Vampire, Digging, Dyeing, Eating, Clumsiness, and Cybernetics. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class OddJobsWaveGameTest {
    private OddJobsWaveGameTest() {}

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void aCompanionPaysForOneFile(GameTestHelper h) {
        var baker = MockPlayers.join(h,"cake_baker");
        var prisoner = MockPlayers.join(h,"cake_prisoner");
        var base = new BlockPos(2,1,2);
        h.setBlock(base,Blocks.STONE);
        var at = h.absolutePos(base.above());
        MockPlayers.check(h,List.of(baker,prisoner),() -> {
            var level = h.getLevel();
            baker.moveTo(at.west().getCenter());
            MockPlayers.trained(prisoner,at.east(),Skill.named("doing_time"),65,OddJobsWaveSixPerks.FILE_IN_A_CAKE);
            baker.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_NUGGET,2));
            var whole = Blocks.CAKE.defaultBlockState();
            level.setBlockAndUpdate(at,whole);
            if (OddJobsWaveSixPerks.bake(baker,at)) return "Cake accepted without a party";
            CompanyGameTest.party(baker,prisoner);
            ItemStack result = ItemStack.EMPTY;
            try {
                level.setBlockAndUpdate(at,whole.setValue(CakeBlock.BITES,1));
                if (OddJobsWaveSixPerks.bake(baker,at) || baker.getMainHandItem().getCount()!=2)
                    return "Partly eaten cake spent a nugget";
                level.setBlockAndUpdate(at,whole);
                if (!OddJobsWaveSixPerks.bake(baker,at) || !level.isEmptyBlock(at)
                        || baker.getMainHandItem().getCount()!=1 || OddJobsWaveSixPerks.bake(baker,at))
                    return "One cake and one nugget must make one file";
                for (var stack : baker.getInventory().items) if (OddJobsWaveSixPerks.hasFileInCake(stack)) {
                    if (!result.isEmpty() || stack.getCount()!=1) return "Duplicate file";
                    result = stack;
                }
                if (!OddJobsWaveSixPerks.bakedFor(prisoner,result) || OddJobsWaveSixPerks.bakedFor(baker,result))
                    return "Cake not restricted to a different party member";
            } finally {
                CompanyGameTest.part(baker,prisoner);
            }
            return OddJobsWaveSixPerks.bakedFor(prisoner,result) ? "Cake survived departure from the party" : null;
        });
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void exhibitHistory(GameTestHelper h) {
        checkExhibit();
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void saltLineGuardsOnlyTheOpening(GameTestHelper h) {
        var pos=net.minecraft.core.BlockPos.ZERO;
        var a=new net.minecraft.world.phys.Vec3(-1,0,.5);
        var b=new net.minecraft.world.phys.Vec3(2,0,.5);
        h.assertTrue(SaltThreshold.crosses(a,b,pos,true) && SaltThreshold.crosses(b,a,pos,true),
                "a single sprint crosses the ward from either side");
        h.assertFalse(SaltThreshold.crosses(a,b,pos,false) || SaltThreshold.crosses(a,b.subtract(2,0,0),pos,true),
                "walking along it or stopping short is safe");
        h.assertFalse(SaltThreshold.crosses(a.add(0,2,0),b.add(0,2,0),pos,true)
                || SaltThreshold.crosses(a.add(0,0,1),b.add(0,0,1),pos,true), "no wall or upper-floor spillover");
        h.succeed();
    }

    static void checkExhibit() {
        var a = new java.util.UUID(1,1);
        var b = new java.util.UUID(1,2);
        var c = new java.util.UUID(1,3);
        var data = new net.minecraft.nbt.CompoundTag();
        data.putString("piece","amber");
        var original = data.copy();
        if (CollectionBook.transfer(data,a,"A",a) || !CollectionBook.transfer(data,a,"A",b))
            throw new AssertionError("Invalid loan");
        var borrowed = data.copy();
        if (CollectionBook.transfer(data,b,"B",c) || !borrowed.equals(data)
                || !CollectionBook.transfer(data,b,"B",a) || !original.equals(data))
            throw new AssertionError("Only the original lender can receive the returned piece intact");
        if (CuratedFrames.displayLight(0,0) != 0xf000f0 || CuratedFrames.displayLight(144000,0x600040) != 0x600040
                || CuratedFrames.displayLight(36000,0) <= 0 || CuratedFrames.displayLight(36000,0) >= 0xf000f0)
            throw new AssertionError("Full colour and accumulated dust");
    }

    @GameTest(template = "empty")
    public static void smokeSlowsSpoilageWithoutRefreshingAMeal(GameTestHelper h) {
        ItemStack cut = new ItemStack(Items.BEEF);
        var food = FoodStacks.food(cut);
        var raw = FoodStacks.shelf(cut, food);
        h.assertTrue(raw.rots(), "beef should spoil");
        CustomData.update(DataComponents.CUSTOM_DATA, cut, t -> t.putBoolean("SmokerProcessed", true));
        var smoked = FoodStacks.shelf(cut, food);
        h.assertTrue(smoked.equals(raw.times(4)), "a real smoke stamp should quadruple shelf life");
        var old = com.cybersicilian.exile_core.food.FoodStamp.of(0, 1, 5, raw);
        long today = (long) Math.ceil(raw.rotDays());
        h.assertTrue(old.afterSmoking(smoked, today).stage(today) == com.cybersicilian.exile.rules.Spoilage.Stage.ROTTEN,
                "smoking must never make rotten meat edible");
        OddJobsWaveNinePerks.markPreserved(cut, OddJobsWaveNinePerks.JERKY_KEY);
        h.assertTrue(FoodStacks.shelf(cut, food).equals(raw.times(5)), "jerky replaces the smoke factor");
        ItemStack bread = new ItemStack(Items.BREAD);
        OddJobsWaveNinePerks.markPreserved(bread, OddJobsWaveNinePerks.JERKY_KEY);
        h.assertFalse(FoodStacks.jerky(bread), "legacy markers on bread must not grant the meat bonus");
    }

    @GameTest(template = "empty")
    public static void casualFridayIncludesFirstWeekAndLimitsRepeatVisits(GameTestHelper h) {
        var data = new net.minecraft.nbt.CompoundTag();
        h.assertTrue(OddJobsWaveEightPerks.claimCasualWeek(data, 0), "First visit in week zero must work");
        h.assertFalse(OddJobsWaveEightPerks.claimCasualWeek(data, 0), "Repeat visit in week zero must wait");
        h.assertTrue(OddJobsWaveEightPerks.claimCasualWeek(data, 1), "First visit in the next week must work");
        h.assertFalse(OddJobsWaveEightPerks.claimCasualWeek(data, 1), "Repeat visit in the same week must wait");
        h.assertTrue(OddJobsWaveEightPerks.claimCasualWeek(data, 2), "Later weeks must work too");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void colourfastAndCamouflageMatchRules(GameTestHelper h) {
        ItemStack tunic = new ItemStack(Items.LEATHER_CHESTPLATE);
        h.assertFalse(DyePerks.isColourfast(tunic), "Fresh tunic should not be colourfast");
        DyePerks.stampColourfast(tunic, 0x3B7A28);
        h.assertTrue(DyePerks.isColourfast(tunic), "Stamped tunic should read as colourfast");
        h.assertTrue(DyePerks.matchesBiome(0x3B7A28, 0.7f), "Forest green should match temperate biome");
        h.assertTrue(DyePerks.matchesBiome(0xE8F0FF, 0.0f), "Pale ice should match cold biome");
        h.assertTrue(DyePerks.matchesBiome(0xD8A850, 2.0f), "Sand gold should match hot biome");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void eatingLeftoversAndCyberneticsHelpers(GameTestHelper h) {
        ItemStack stew = new ItemStack(Items.MUSHROOM_STEW);
        var whole = FoodStacks.food(stew);
        h.assertFalse(EatingPerks.isLeftover(stew), "Fresh stew should not be a leftover");
        CustomData.update(DataComponents.CUSTOM_DATA, stew, tag -> tag.putBoolean(EatingPerks.LEFTOVER_KEY, true));
        h.assertTrue(EatingPerks.isLeftover(stew), "Marked stew should read as leftover");
        h.assertTrue(whole != null && whole.remainder().equals(FoodStacks.food(stew)), "Leftovers paid a second full dish");
        h.assertFalse(CyberneticsPerks.isTerminal(Blocks.STONE.defaultBlockState()),
                "Stone should not count as a terminal");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void affinityAndHelmHelpers(GameTestHelper h) {
        h.assertFalse(SkinPerks.isAcid(new ItemStack(Items.WATER_BUCKET)), "Water bucket must not count as acid");
        var boat = new net.minecraft.world.entity.vehicle.Boat(h.getLevel(), 0, 0, 0);
        boat.setYRot(90F);
        boat.setDeltaMovement(0, 0, 0.5);
        HelmPerks.carveIce(boat);
        h.assertTrue(boat.getDeltaMovement().x < -0.45 && Math.abs(boat.getDeltaMovement().z) < 0.05,
                "Ice Run should align boat velocity along facing vector");

        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        var payload = rocket.get(net.minecraft.core.component.DataComponents.FIREWORKS);
        h.assertTrue(FireworkPerks.setHeight(rocket, -90) == 64 && FireworkPerks.height(rocket.copy()) == 64, "Maximum height");
        h.assertTrue(FireworkPerks.setHeight(rocket, 90) == 1 && FireworkPerks.height(rocket.copy()) == 1, "Minimum height");
        h.assertTrue(payload == rocket.get(net.minecraft.core.component.DataComponents.FIREWORKS), "Do not change flight or stars");
        h.assertTrue(OddJobsWaveThreePerks.isSmashable(Blocks.OAK_FENCE.defaultBlockState()), "Fences should smash in Demolition Derby");
        h.assertTrue(OddJobsWaveThreePerks.DROP_BESTIARY.containsKey(Items.ROTTEN_FLESH), "Rotten flesh maps to Bestiary entry");
        h.assertTrue(FieldObjects.bin(new ItemStack(Items.ROTTEN_FLESH))==-1, "Rot belongs with compost");
        h.assertTrue(FieldObjects.bin(new ItemStack(Items.IRON_NUGGET))==0, "Metal goes in the middle");
        h.assertTrue(FieldObjects.bin(new ItemStack(Items.COAL))==1, "Fuel goes on the right");
        h.assertTrue(FieldObjects.bin(new ItemStack(Items.COBBLESTONE))==2, "Leave other drops alone");
        h.assertTrue(OddJobsWaveFourPerks.isHat(new ItemStack(Items.LEATHER_HELMET)), "Leather helmet counts as a hat for Hats Off");
        h.assertFalse(OddJobsWaveFourPerks.isHat(new ItemStack(Items.STICK)), "Stick must not count as a hat");
        h.assertTrue(OddJobsWaveFivePerks.isIou(OddJobsWaveFivePerks.makeIou(14L)), "Bribery IOU note should carry marker");
        h.assertTrue(OddJobsWaveFivePerks.isTavernMug(OddJobsWaveFivePerks.makeTavernMug()), "On the House mug should carry marker");
        h.assertTrue(OddJobsWaveFivePerks.isWorthlessDecoy(new ItemStack(Items.COBBLESTONE)), "Cobblestone counts as a Burglary Swap decoy");
        h.assertTrue(OddJobsWaveFivePerks.isDrink(new ItemStack(Items.HONEY_BOTTLE)), "Honey bottle counts as a drink for Carousing");
        ItemStack specimen = new ItemStack(Items.PAPER);
        OddJobsWaveSixPerks.stampProvenance(specimen, "Maren", 12L);
        OddJobsWaveSixPerks.markPinned(specimen);
        h.assertTrue(OddJobsWaveSixPerks.hasProvenance(specimen) && OddJobsWaveSixPerks.isPinned(specimen), "Curating provenance and pin markers stick");
        ItemStack cake = new ItemStack(Items.CAKE);
        OddJobsWaveSixPerks.bakeFileInCake(cake);
        h.assertTrue(OddJobsWaveSixPerks.hasFileInCake(cake), "File in a Cake marker sticks");
        h.assertTrue(OddJobsWaveSixPerks.isDisguiseHead(new ItemStack(Items.ZOMBIE_HEAD)), "Zombie head counts as a disguise head");
        ItemStack writ = new ItemStack(Items.PAPER);
        OddJobsWaveSevenPerks.forgePaper(writ, true, true);
        h.assertTrue(OddJobsWaveSevenPerks.isForged(writ), "Forged trade writ marker sticks");
        ItemStack gift = new ItemStack(Items.BREAD);
        OddJobsWaveSevenPerks.wrapGift(gift, "Maren", true, true);
        h.assertTrue(OddJobsWaveSevenPerks.isGiftWrapped(gift), "Wrapped gift marker sticks");
        ItemStack pkg = new ItemStack(Items.PAPER);
        OddJobsWaveEightPerks.sealPackage(pkg, "Bram");
        h.assertTrue(OddJobsWaveEightPerks.isSealedPackage(pkg), "Logistics sealed package marker sticks");
        h.assertTrue(OddJobsWaveEightPerks.isBrokenBottleShiv(OddJobsWaveEightPerks.makeBrokenBottleShiv()), "Broken bottle shiv marker sticks");
        h.assertTrue(OddJobsWaveEightPerks.isPanOrPot(new ItemStack(Items.BOWL)), "Bowl counts as an improvised pan/pot");
        h.assertTrue(OddJobsWaveEightPerks.isInstrument(new ItemStack(Items.GOAT_HORN)), "Goat horn counts as an instrument");
        ItemStack pot = new ItemStack(Items.DECORATED_POT);
        OddJobsWaveNinePerks.markKintsugi(pot);
        h.assertTrue(OddJobsWaveNinePerks.isKintsugi(pot), "Kintsugi marker sticks on decorated pot");
        ItemStack fish = new ItemStack(Items.COD);
        OddJobsWaveNinePerks.markPreserved(fish, OddJobsWaveNinePerks.BRINED_KEY);
        h.assertTrue(OddJobsWaveNinePerks.isPreserved(fish, OddJobsWaveNinePerks.BRINED_KEY), "Brined marker sticks on fish");
        h.assertTrue(OddJobsWaveNinePerks.isRummageJunk(new ItemStack(Items.ROTTEN_FLESH)), "Rotten flesh counts as rummaging junk");
        ItemStack receipt = new ItemStack(Items.PAPER);
        OddJobsWaveTenPerks.stampTaxDocument(receipt, true);
        h.assertTrue(OddJobsWaveTenPerks.hasTaxStamp(receipt, true), "Cooked books ledger stamp sticks");
        h.assertTrue(OddJobsWaveTenPerks.isTrapBlock(Blocks.TRIPWIRE.defaultBlockState()), "Tripwire counts as a trap block");
        h.assertTrue(OddJobsWaveTenPerks.isIceOrSnow(Blocks.ICE.defaultBlockState()), "Ice counts as skateable ground");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void reaimedImprovisedArmourHelpers(GameTestHelper h) {
        h.assertTrue(OddJobsWaveThreePerks.dentDamage(0F) == 0F, "Zero hit stores no dent");
        h.assertTrue(OddJobsWaveThreePerks.dentDamage(2F) == 2F, "Small hit stores minimum dent");
        h.assertTrue(OddJobsWaveThreePerks.dentDamage(8F) == 4F, "Mid hit stores half damage");
        h.assertTrue(OddJobsWaveThreePerks.dentDamage(20F) == 6F, "Heavy hit caps dent bonus");
        h.assertTrue(OddJobsWaveThreePerks.salvageFor(new ItemStack(Items.BARREL)).is(Items.OAK_PLANKS),
                "Barrel salvage drops planks");
        h.assertTrue(OddJobsWaveThreePerks.salvageFor(new ItemStack(Items.FLOWER_POT)).is(Items.BRICK),
                "Flower pot salvage drops brick");
        h.assertTrue(OddJobsWaveThreePerks.salvageFor(new ItemStack(Items.BUCKET)).is(Items.IRON_NUGGET),
                "Bucket salvage drops iron nugget");
        h.succeed();
    }
}
