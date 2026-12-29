package com.cybersicilian.exile_legends.realm.toll;

import com.cybersicilian.exile.rules.realm.trade.TollPost;
import com.cybersicilian.exile.rules.story.Reward;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.factions.CoreFactionHooks;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Toll posts (#1914): a laden traveller pays the share and the boom lifts; an empty-handed one passes free; a short
 * purse leaves it down; a shut road never lifts; a paid pass isn't charged twice; goods in a pack or a ridden chest
 * boat pay as loose goods do (#1940). The law is fixed by hand, since a
 * GameTest world has no history. Walking up is the same {@link TollGate#pass} the post's scan calls; going round is
 * {@link TollPost#atBoom} (JUnit). Going round (#1939): one already through the boom's line pays the way they went;
 * a paid pass, an empty pack or a toll no town keeps is no smuggling (the seen case needs a realm's history and its
 * townsfolk, so it is a play check). Written, not run.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TollGameTest {
    private static final GameProfile TRAVELLER =
            new GameProfile(UUID.fromString("7011c0de-0000-4000-8000-000000001914"), "toll_test");
    private static final BlockPos POST = new BlockPos(0, 1, 0);

    private TollGameTest() {}

    /** A post facing south, its boom across a road running east-west, the law fixed at {@code permille} or shut. */
    private static TollPostEntity post(GameTestHelper h, int permille, boolean shut) {
        for (int z = 0; z <= 2 * TollPost.HALF_BOOM + 1; z++) h.setBlock(new BlockPos(0, 0, z), Blocks.STONE);
        // The template's barrier wall crosses the boom at z 2; a bar is laid only on a free cell (#1995).
        for (BlockPos p : TollPostEntity.boom(POST, Direction.SOUTH)) h.setBlock(p, Blocks.AIR);
        h.setBlock(POST, TollInit.POST.get().defaultBlockState().setValue(TollPostBlock.FACING, Direction.SOUTH));
        TollPostEntity post = (TollPostEntity) h.getBlockEntity(POST);
        post.settle(h.getLevel());
        post.fix(h.getLevel(), permille, shut);
        // Set down between no lands the post reads a free road and lifts its boom, and a law fixed after that leaves
        // the boom as it is (someone may be under it) for the post's next look to lower, at most SCAN_TICKS on. These
        // tests ask within the tick, and past the world border a block entity gets no tick at all (BorderTicks), so
        // the look is taken here ("a tolled boom stands down" and "unpaid, the boom stays down" both met a boom still
        // up from the free reading, 2026-12-14).
        post.look(h.getLevel(), post.getBlockState());
        return post;
    }

    /** A traveller west of the boom (going east, ahead) with a purse and a load of wheat. */
    private static ServerPlayer traveller(GameTestHelper h, long purse, int wheat) {
        return traveller(h, FakePlayerFactory.get(h.getLevel(), TRAVELLER), purse, wheat);
    }

    /** As {@link #traveller(GameTestHelper, long, int)}, for a player of the test's own. */
    private static ServerPlayer traveller(GameTestHelper h, ServerPlayer p, long purse, int wheat) {
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.stopRiding();
        p.getInventory().clearContent();
        p.setData(Purse.COPPER, purse);
        if (wheat > 0) p.getInventory().add(new ItemStack(Items.WHEAT, wheat));
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(POST.south(TollPost.HALF_BOOM + 1).west()));
        p.moveTo(at.x, at.y, at.z);
        return p;
    }

    private static long due(ServerPlayer p, int permille) {
        return due(p.getInventory().countItem(Items.WHEAT), permille);
    }

    private static long due(int wheat, int permille) {
        long base = EconomyData.commodityFor(new ItemStack(Items.WHEAT)).orElseThrow().baseValue();
        return TollPost.due(List.of(new TollPost.Line(wheat, base)), permille);
    }

    private static boolean boomUp(GameTestHelper h, TollPostEntity post) {
        for (BlockPos p : TollPostEntity.boom(post.getBlockPos(), Direction.SOUTH)) {
            BlockState s = h.getLevel().getBlockState(p);
            if (!s.is(TollInit.BAR.get()) || !s.getValue(TollBarBlock.OPEN)) return false;
        }
        return h.getLevel().getBlockState(post.getBlockPos()).getValue(TollPostBlock.OPEN);
    }

    @GameTest(template = "empty")
    public static void aLadenTravellerPaysTheShareAndTheBoomLifts(GameTestHelper h) {
        TollPostEntity post = post(h, 120, false);
        h.assertFalse(boomUp(h, post), "a tolled boom stands down");
        ServerPlayer p = traveller(h, 1000, 20);
        long owed = due(p, 120);
        h.assertTrue(owed > 0, "twenty wheat owe a toll");
        post.pay(p, post.getBlockState(), true);
        h.assertValueEqual(p.getData(Purse.COPPER), 1000 - owed, "the purse after the toll");
        h.assertTrue(boomUp(h, post), "paid, the boom lifts");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void anEmptyHandedTravellerPassesFree(GameTestHelper h) {
        TollPostEntity post = post(h, 120, false);
        ServerPlayer p = traveller(h, 50, 0);
        post.pay(p, post.getBlockState(), true);
        h.assertValueEqual(p.getData(Purse.COPPER), 50L, "nothing carried, nothing paid");
        h.assertTrue(boomUp(h, post), "the boom lifts for someone with no goods");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aShortPurseLeavesTheBoomDown(GameTestHelper h) {
        TollPostEntity post = post(h, 250, false);
        ServerPlayer p = traveller(h, 0, 30);
        post.pay(p, post.getBlockState(), true);
        h.assertValueEqual(p.getData(Purse.COPPER), 0L, "nothing taken from an empty purse");
        h.assertFalse(boomUp(h, post), "unpaid, the boom stays down: pay or go round");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aShutRoadNeverLifts(GameTestHelper h) {
        TollPostEntity post = post(h, 0, true);
        BlockState bar = h.getLevel().getBlockState(TollPostEntity.boom(post.getBlockPos(), Direction.SOUTH).get(2));
        h.assertTrue(bar.is(TollInit.BAR.get()) && bar.getValue(TollBarBlock.SHUT), "a shut road's boom is chained");
        ServerPlayer p = traveller(h, 1000, 0);
        post.pay(p, post.getBlockState(), true);
        h.assertFalse(boomUp(h, post), "no coin lifts a boom the law has shut");
        h.assertValueEqual(p.getData(Purse.COPPER), 1000L, "and none is taken");
        h.succeed();
    }

    /** Integration case for the full pack. A box in a vanilla slot doesn't exercise Curios or the pack backend. */
    @GameTest(template = "empty")
    public static void wornGoodsAndPaperTravelTogether(GameTestHelper h) {
        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(
                net.minecraft.resources.ResourceLocation.parse("sophisticatedbackpacks:backpack"));
        if (item.isEmpty() || !net.neoforged.fml.ModList.get().isLoaded("curios")) {
            // A rules-only server has no Sophisticated packs. It still tests the packed wheat case below.
            h.succeed();
            return;
        }
        ServerPlayer p = MockPlayers.join(h, "pack_toll");
        try {
            traveller(h, p, 1000, 0);
            ItemStack bag = new ItemStack(item.get());
            var handler = com.cybersicilian.exile_core.inventory.PackRows.open(bag);
            if (handler == null) { h.fail("no pack handler"); return; }
            h.assertTrue(handler.insertItem(0, new ItemStack(Items.WHEAT, 20), false).isEmpty(), "wheat rejected");
            var slip = new com.cybersicilian.exile_core.shop.PriceSlip("Fen", 4, List.of());
            h.assertTrue(handler.insertItem(1, slip.write(), false).isEmpty(), "paper rejected");
            p.getInventory().setItem(0, bag);
            h.assertValueEqual(TollPost.due(TollGate.load(p, java.util.Optional.empty()), 120), due(20, 120),
                    "loose pack must pay exactly once");
            h.assertTrue(com.cybersicilian.exile_core.shop.PriceSlip.carried(p).equals(List.of(slip)), "loose slip missing");
            p.getInventory().setItem(0, ItemStack.EMPTY);
            h.assertTrue(com.cybersicilian.exile_core.inventory.BackSlot.wear(p, bag), "cannot equip the pack");
            handler = com.cybersicilian.exile_core.inventory.PackRows.of(p);
            if (handler == null) { h.fail("no worn pack handler"); return; }
            h.assertValueEqual(TollPost.due(TollGate.load(p, java.util.Optional.empty()), 120), due(20, 120),
                    "worn goods must pay exactly once");
            h.assertTrue(com.cybersicilian.exile_core.shop.PriceSlip.carried(p).equals(List.of(slip)), "worn slip missing");
            h.assertTrue(handler.getStackInSlot(0).getCount() == 20, "counting changed the cargo");
            handler.extractItem(0, 20, false);
            handler.extractItem(1, 1, false);
            h.assertTrue(com.cybersicilian.exile_core.shop.PriceSlip.carried(p).isEmpty(), "absent slip retained");
            h.assertValueEqual(TollPost.due(TollGate.load(p, java.util.Optional.empty()), 120), 0L, "empty pack taxed");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }


    /** Twenty wheat in a shulker box pay what twenty loose wheat pay (#1940). */
    @GameTest(template = "empty")
    public static void goodsInAPackPayAsLooseGoodsDo(GameTestHelper h) {
        TollPostEntity post = post(h, 120, false);
        ServerPlayer p = traveller(h, 1000, 0);
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.WHEAT, 20))));
        p.getInventory().add(box);
        long owed = due(20, 120);
        h.assertTrue(owed > 0, "twenty wheat owe a toll");
        post.pay(p, post.getBlockState(), true);
        h.assertValueEqual(p.getData(Purse.COPPER), 1000 - owed, "the packed wheat pays the loose wheat's toll");
        h.succeed();
    }

    /** Twenty wheat in the chest of a boat the traveller rides pay what twenty loose wheat pay (#1940). */
    @GameTest(template = "empty")
    public static void goodsInARiddenChestBoatPayAsLooseGoodsDo(GameTestHelper h) {
        TollPostEntity post = post(h, 120, false);
        // A logged-in player, not the shared traveller: NeoForge's FakePlayer.startRiding returns false whatever is
        // asked, so the traveller never sat in the boat ("the traveller rides the boat", 2026-12-14).
        ServerPlayer p = traveller(h, MockPlayers.join(h, "toll_boatman"), 1000, 0);
        ChestBoat boat = null;
        // Get them out of the boat, take the boat away and log them out whatever happens.
        try {
            p.teleportTo(p.getX(), p.getY(), p.getZ());
            boat = EntityType.CHEST_BOAT.create(h.getLevel());
            h.assertTrue(boat != null, "a chest boat is made");
            boat.moveTo(p.getX(), p.getY(), p.getZ());
            h.assertTrue(h.getLevel().addFreshEntity(boat), "the chest boat joins the level");
            boat.setItem(0, new ItemStack(Items.WHEAT, 20));
            boolean rides = p.startRiding(boat, true);
            h.assertTrue(rides && p.getVehicle() == boat, "the traveller rides the boat (startRiding " + rides
                    + ", vehicle " + p.getVehicle() + ", boat alive " + boat.isAlive() + ")");
            long owed = due(20, 120);
            h.assertTrue(owed > 0, "twenty wheat owe a toll");
            post.pay(p, post.getBlockState(), true);
            h.assertValueEqual(p.getData(Purse.COPPER), 1000 - owed, "the boat's wheat pays the loose wheat's toll");
        } finally {
            p.stopRiding();
            if (boat != null) boat.discard();
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aPaidPassIsNotChargedTwice(GameTestHelper h) {
        TollPostEntity post = post(h, 120, false);
        ServerPlayer p = traveller(h, 1000, 20);
        long owed = due(p, 120);
        post.pay(p, post.getBlockState(), true);
        post.pay(p, post.getBlockState(), true);
        h.assertValueEqual(p.getData(Purse.COPPER), 1000 - owed, "one toll for one crossing");
        h.succeed();
    }

    /** A traveller already past the boom's line when the post looks pays the way they went (#1939). */
    @GameTest(template = "empty")
    public static void oneThroughTheLinePaysTheWayTheyWent(GameTestHelper h) {
        TollPostEntity post = post(h, 120, false);
        ServerPlayer p = traveller(h, 1000, 20);
        long owed = due(p, 120);
        Vec3 past = p.position().add(2 * (TollPost.REACH + 1), 0, 0);   // east of the boom: gone ahead
        p.moveTo(past.x, past.y, past.z);
        h.assertTrue(TollGate.pass(post, h.getLevel(), post.getBlockState(), p, false, 0), "paid, through");
        h.assertValueEqual(p.getData(Purse.COPPER), 1000 - owed, "the toll for going ahead");
        h.succeed();
    }

    /** Going round with a paid pass, with nothing, or where no town keeps the toll is no smuggling (#1939). */
    @GameTest(template = "empty")
    public static void goingRoundPaidEmptyOrUnkeptIsNoCrime(GameTestHelper h) {
        TollPostEntity post = post(h, 120, false);
        ServerPlayer empty = traveller(h, 1000, 0);
        h.assertFalse(TollDodge.dodged(post, h.getLevel(), post.getBlockState(), empty, 0), "empty-handed");
        ServerPlayer laden = traveller(h, 1000, 20);
        h.assertFalse(TollDodge.dodged(post, h.getLevel(), post.getBlockState(), laden, 0),
                "a world with no history has no town keeping the toll, so nobody to tell");
        post.pay(laden, post.getBlockState(), true);
        h.assertFalse(TollDodge.dodged(post, h.getLevel(), post.getBlockState(), laden, 0), "a paid pass");
        h.succeed();
    }

    /** A Friend of the Crown passes a tolled boom free; a Hand of the Crown passes even a shut boom (#3306). */
    @GameTest(template = "empty")
    public static void aFriendOfTheCrownPassesATollPostFree(GameTestHelper h) {
        TollPostEntity post = post(h, 120, false);
        ServerPlayer friend = MockPlayers.join(h, "crown_friend");
        friend.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        friend.getInventory().clearContent();
        friend.setData(Purse.COPPER, 1000L);
        friend.getInventory().add(new ItemStack(Items.WHEAT, 20));
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(POST.south(TollPost.HALF_BOOM + 1).west()));
        friend.moveTo(at.x, at.y, at.z);

        CoreFactionHooks.title(friend, "crown", Reward.Title.Rank.FRIEND);
        post.pay(friend, post.getBlockState(), true);
        h.assertValueEqual(friend.getData(Purse.COPPER), 1000L, "a Friend of the Crown pays no toll");
        h.assertTrue(boomUp(h, post), "and the boom lifts");

        // A shut road stays shut for a Friend, but opens for the Hand of the Crown (council_chancellor).
        post.fix(h.getLevel(), 0, true);
        post.pay(friend, post.getBlockState(), true);
        h.assertFalse(boomUp(h, post), "a shut road still blocks a Friend");
        CoreFactionHooks.title(friend, "crown", Reward.Title.Rank.LEAD);
        post.pay(friend, post.getBlockState(), true);
        h.assertTrue(boomUp(h, post), "a Hand of the Crown lifts even a shut boom");
        MockPlayers.leave(friend);
        h.succeed();
    }

    /**
     * Charitable Foundation (#1501; Ian, 2026-12-14): a toll kept by a town where the traveller has coin on the books
     * is met from that account at two for one, into the town's treasury; without the perk, or with nothing on the
     * books, the purse owes it all. (The keeping town is given by hand: a GameTest world has no realm to name one.)
     */
    @GameTest(template = "empty")
    public static void aGiftFromTheTownsBooksMeetsItsToll(GameTestHelper h) {
        net.minecraft.server.level.ServerLevel level = h.getLevel();
        com.cybersicilian.exile_commons.world.SettlementData towns =
                com.cybersicilian.exile_commons.world.SettlementData.get(level.getServer());
        com.cybersicilian.exile_commons.world.SettlementData.Town town = towns.found(level, h.absolutePos(POST), "Giftwick");
        java.util.Optional<com.cybersicilian.exile_commons.world.SettlementData.Town> keeper = java.util.Optional.of(town);
        ServerPlayer giver = MockPlayers.join(h, "toll_giver");
        UUID who = com.cybersicilian.exile_core.character.Characters.id(giver);
        towns.deposit(town, who, 100);
        String wrong = null;
        try {
            var plain = TollGate.gift(level, giver, keeper, 40);
            if (plain.given() != 0 || plain.owed() != 40) wrong = "without the perk the purse owes the whole toll, not " + plain;
            MockPlayers.trained(giver, giver.blockPosition(), com.cybersicilian.exile.rules.Skill.named("tax_evasion"), 40,
                    TollGate.CHARITABLE_FOUNDATION);
            var gift = TollGate.gift(level, giver, keeper, 40);
            long treasury = town.settlement.market.treasury();
            if (wrong == null && (gift.given() != 20 || gift.owed() != 0)) wrong = "a toll of 40 should take 20 from the books and nothing from the purse, not " + gift;
            if (wrong == null) {
                TollGate.settle(level, who, town, gift);
                wrong = towns.balance(town, who) != 80 ? "the account should hold 80 after the gift, holds " + towns.balance(town, who)
                        : town.settlement.market.treasury() != treasury + 20 ? "the gift did not reach the treasury" : null;
            }
            var none = TollGate.gift(level, giver, java.util.Optional.empty(), 40);
            if (wrong == null && (none.given() != 0 || none.owed() != 40)) wrong = "a toll no town keeps takes no gift";
        } finally {
            towns.deposit(town, who, -towns.balance(town, who));
            MockPlayers.leave(giver);
        }
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }

    /**
     * Round the posts ({@link BorderDodge}): cargo carried into a tolled land off its roads owes the toll it would
     * have paid, and dodging it trains Tax Evasion; an open way, an empty pack or a land with no town to keep a toll
     * is no dodge. (The law and the keeping town are given by hand, and nobody of the realm sees: a GameTest world
     * has no realm, so the crossing itself and the seen case are play checks.)
     */
    @GameTest(template = "empty")
    public static void cargoCarriedRoundThePostsDodgesItsToll(GameTestHelper h) {
        net.minecraft.server.level.ServerLevel level = h.getLevel();
        com.cybersicilian.exile_commons.world.SettlementData towns =
                com.cybersicilian.exile_commons.world.SettlementData.get(level.getServer());
        java.util.Optional<com.cybersicilian.exile_commons.world.SettlementData.Town> keeper =
                java.util.Optional.of(towns.found(level, h.absolutePos(POST), "Roundwick"));
        var entered = new com.cybersicilian.exile.rules.realm.model.Ids.LandId(7);
        var tolled = new com.cybersicilian.exile.rules.realm.trade.TradeLaw.Passage(
                com.cybersicilian.exile.rules.realm.trade.TradeLaw.Kind.TOLLED, 120,
                com.cybersicilian.exile.rules.realm.trade.TradeLaw.Why.STANDING, 0);
        var open = new com.cybersicilian.exile.rules.realm.trade.TradeLaw.Passage(
                com.cybersicilian.exile.rules.realm.trade.TradeLaw.Kind.OPEN, 0,
                com.cybersicilian.exile.rules.realm.trade.TradeLaw.Why.SAME_REALM, 0);
        ServerPlayer p = MockPlayers.join(h, "border_dodger");
        com.cybersicilian.exile.rules.Skill evasion = com.cybersicilian.exile.rules.Skill.named("tax_evasion");
        String wrong = null;
        try {
            long xp = com.cybersicilian.exile_core.data.ExileXp.of(p).xp(evasion);
            if (BorderDodge.dodged(level, p, entered, tolled, keeper) != 0) wrong = "an empty pack dodges nothing";
            p.getInventory().add(new ItemStack(Items.WHEAT, 64));
            if (wrong == null && BorderDodge.dodged(level, p, entered, open, keeper) != 0) wrong = "an open way has no toll to dodge";
            if (wrong == null && BorderDodge.dodged(level, p, entered, tolled, java.util.Optional.empty()) != 0) {
                wrong = "a toll no town keeps is not dodged";
            }
            if (wrong == null && com.cybersicilian.exile_core.data.ExileXp.of(p).xp(evasion) != xp) {
                wrong = "nothing dodged trains nothing";
            }
            long weight = wrong == null ? BorderDodge.dodged(level, p, entered, tolled, keeper) : 0;
            if (wrong == null && weight <= 0) wrong = "sixty-four wheat carried round a tolled post owe a toll";
            if (wrong == null && com.cybersicilian.exile_core.data.ExileXp.of(p).xp(evasion) <= xp) {
                wrong = "a dodged toll trains Tax Evasion";
            }
        } finally {
            p.getInventory().clearContent();
            MockPlayers.leave(p);
        }
        if (wrong != null) h.fail(wrong);
        else h.succeed();
    }
}
