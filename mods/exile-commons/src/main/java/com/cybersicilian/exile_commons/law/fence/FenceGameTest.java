package com.cybersicilian.exile_commons.law.fence;

import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.TownShop;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.world.TownShopGameTest;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.pickpocket.LiftedMark;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.FieldSociety;
import com.cybersicilian.exile_core.shop.ShopValues;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Stolen goods and the fence (docs/crime/stores.md): an honest herder turns away grain bearing an owner's mark, and the
 * town's fence buys it for less than the herder pays for clean grain; at Pickpocketing 99 the fence pays more for it
 * (#1447). The shop fixture is {@link TownShopGameTest#shop}.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FenceGameTest {
    private static final GameProfile SELLER =
            new GameProfile(UUID.fromString("7c0d0000-0000-4000-8000-0000000fe7c1"), "fence_test");
    private static final GameProfile THIEF =
            new GameProfile(UUID.fromString("7c0d0000-0000-4000-8000-0000000fe7c2"), "fence_thief");
    /** Where the fence stands, beside the fixture's herder. */
    private static final BlockPos FENCE_AT = new BlockPos(3, 2, 1);
    private static final int GRAIN = 16;

    private FenceGameTest() {}

    @GameTest(template="empty",batch="perk_verbs")
    public static void cashOnlyPaysLooseOnce(GameTestHelper h) {
        var shop=TownShopGameTest.shop(h,"butcher");
        var seller=com.cybersicilian.exile_core.api.MockPlayers.join(h,"cash_only");
        try {
            var fence=fence(h,shop);
            com.cybersicilian.exile_core.api.MockPlayers.trained(seller,fence.blockPosition(),
                    Skill.named("tax_evasion"),99,"tax_evasion.cash_only");
            seller.getInventory().clearContent();
            var menu=new MerchantMenu(2,seller.getInventory(),fence);
            seller.containerMenu=menu;
            FenceSale.begin(seller,menu,fence.getUUID(),shop.town().settlement.id);
            var stack=marked(new ItemStack(grain(),GRAIN));
            long before=Purse.balance(seller);
            long quote=ShopValues.quote(seller,menu,stack).map(ShopValues.Quote::copper).orElse(0L);
            h.assertTrue(quote>0 && TownShopGameTest.coinsIn(seller)==0,"Quote paid or failed");
            long paid=ShopValues.sell(seller,menu,stack);
            h.assertTrue(paid==quote && stack.isEmpty() && TownShopGameTest.coinsIn(seller)==paid
                    && Purse.balance(seller)==before,"Loose payment did not match quote");
            h.assertTrue(ShopValues.sell(seller,menu,stack)==0,"Sold twice");
            for (int i=0;i<9;i++) seller.getInventory().setItem(i,new ItemStack(grain(),1));
            Purse.payInHand(seller,103);
            h.assertTrue(Purse.balance(seller)==before+103,"Full hotbar must bank the exact overflow");
        } finally {
            seller.containerMenu=seller.inventoryMenu;
            com.cybersicilian.exile_core.api.MockPlayers.leave(seller);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void handSignSkipsWashingAndReusedWindowsCannotSell(GameTestHelper h) {
        var shop = TownShopGameTest.shop(h, "butcher");
        var fence = fence(h, shop);
        var p = com.cybersicilian.exile_core.api.MockPlayers.join(h, "fence_sign");
        try {
            var host = com.cybersicilian.exile_core.skills.FieldSociety.host;
            com.cybersicilian.exile_core.api.MockPlayers.trained(p, fence.blockPosition(), Skill.named("fencing"), 99, "fencing.hand_sign");
            var goods = marked(new ItemStack(grain(), GRAIN));
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, goods);
            long before = Purse.balance(p);
            h.assertTrue(host.isFence(p, fence) && !host.isFence(p, shop.entity()) && host.deal(p, fence, "fence"),
                    "signal only the resident fence");
            var window = (MerchantMenu) p.containerMenu;
            h.assertTrue(fence.getOffers().stream().anyMatch(o->o.getResult().is(net.minecraft.world.item.Items.INK_SAC))
                    && fence.getOffers().stream().anyMatch(o->RoleMaterials.blankSheet(o.getResult()) && o.getResult().getCount()==3),
                    "Hand Sign should reveal ink and three blank sheets on the back shelf");
            h.assertTrue(ShopValues.quote(p, window, goods).isPresent() && Purse.balance(p) == before && Law.stolen(goods),
                    "opening the counter must not wash the goods");
            var other = new MerchantMenu(window.containerId, p.getInventory(), shop.entity());
            p.containerMenu = other;
            h.assertTrue(ShopValues.quote(p, other, goods).isEmpty() && ShopValues.sell(p, other, goods) == 0
                    && goods.getCount() == GRAIN, "a different counter reused the window number");
            p.containerMenu = window;
            p.closeContainer();
        } finally {
            com.cybersicilian.exile_core.api.MockPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void aFenceCommissionPaysOnce(GameTestHelper h) {
        var shop = TownShopGameTest.shop(h, "butcher");
        var town = shop.town().settlement.id;
        var fence = fence(h,shop);
        var p = com.cybersicilian.exile_core.api.MockPlayers.join(h,"fence_job");
        try {
            com.cybersicilian.exile_core.api.MockPlayers.trained(p,fence.blockPosition(),Skill.named("doing_time"),99,"doing_time.connections");
            FenceJob.post(p,town);
            h.assertTrue(!FenceJob.take(p,UUID.randomUUID()),"Other town accepted the commission");
            h.assertTrue(FenceJob.take(p,town) && !FenceJob.take(p,town),"Accept once");
            h.assertTrue(FenceJob.price(p,town,fence.getUUID(),0,true)==0,"Clean goods paid a bonus");
            h.assertTrue(FenceJob.price(p,town,UUID.randomUUID(),5,true)==5,"Wrong fence paid");
            h.assertTrue(FenceJob.price(p,town,fence.getUUID(),5,false)==9,"Missing quote");
            h.assertTrue(FenceJob.price(p,town,fence.getUUID(),5,true)==9,"Missing payout");
            h.assertTrue(FenceJob.price(p,town,fence.getUUID(),5,true)==5,"Duplicate payout");
        } finally {
            com.cybersicilian.exile_core.api.MockPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void chalkSignFollowsTheResidentFence(GameTestHelper helper) {
        var shop = TownShopGameTest.shop(helper, "butcher");
        var level = helper.getLevel();
        var wall = shop.entity().blockPosition();
        var host = FieldSociety.host;
        helper.assertTrue(host != null && !host.hasFence(level, wall), "a shopkeeper is not a fence");
        var specialist = new Townsperson(UUID.randomUUID(), Fences.ID);
        shop.town().settlement.people.add(specialist);
        try {
            helper.assertTrue(host.hasFence(level, wall), "the sign should work without a nearby loaded fence entity");
        } finally {
            shop.town().settlement.people.remove(specialist);
        }
        helper.assertTrue(!host.hasFence(level, wall), "a departed fence should no longer be advertised");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anHonestShopRefusesStolenGoodsAndAFenceBuysThemForLess(GameTestHelper helper) {
        TownShopGameTest.Shop1 s = TownShopGameTest.shop(helper, "butcher");
        ServerPlayer p = seller(helper, SELLER);
        ItemStack clean = new ItemStack(grain(), GRAIN), marked = marked(clean);
        s.entity().setTradingPlayer(p);
        MerchantMenu honest = new MerchantMenu(1, p.getInventory(), s.entity());
        p.containerMenu = honest;
        try {
            long fair = ShopValues.quote(p, honest, clean).map(ShopValues.Quote::copper).orElse(0L);
            ItemStack offered = marked.copy();
            if (fair <= 0) helper.fail("The herder should buy clean grain");
            else if (ShopValues.quote(p, honest, marked).isPresent() || !ShopValues.refuses(p, honest, marked))
                helper.fail("The herder quoted grain bearing an owner's mark");
            else if (ShopValues.sell(p, honest, offered) != 0 || offered.getCount() != GRAIN)
                helper.fail("The herder bought grain bearing an owner's mark");
            else fenceBuys(helper, s, p, marked, clean, fair);
        } finally {
            s.entity().setTradingPlayer(null);
            p.containerMenu = p.inventoryMenu;
        }
    }

    /** The town's fence quotes the marked grain under {@code fair}, won't touch clean grain, and pays its quote. */
    private static void fenceBuys(GameTestHelper helper, TownShopGameTest.Shop1 s, ServerPlayer p, ItemStack marked,
            ItemStack clean, long fair) {
        TownspersonEntity fence = fence(helper, s);
        UUID town = s.town().settlement.id;
        MerchantMenu window = new MerchantMenu(2, p.getInventory(), fence);
        p.containerMenu = window;
        FenceSale.begin(p, window, fence.getUUID(), town);
        long pays = ShopValues.quote(p, window, marked).map(ShopValues.Quote::copper).orElse(0L);
        long before = Purse.balance(p) + TownShopGameTest.coinsIn(p);
        ItemStack sold = marked.copy();
        long got = ShopValues.sell(p, window, sold);
        long gained = Purse.balance(p) + TownShopGameTest.coinsIn(p) - before;
        if (!Fences.fenceIn(helper.getLevel(), town).equals(Optional.of(fence.getUUID())))
            helper.fail("fenceIn didn't name the town's fence");
        else if (pays <= 0 || pays >= fair) helper.fail("The fence should pay less than the herder's " + fair + "c, quoted " + pays);
        else if (ShopValues.quote(p, window, clean).isPresent()) helper.fail("The fence quoted clean grain");
        else if (got != pays || !sold.isEmpty() || gained != pays)
            helper.fail("The fence quoted " + pays + "c, paid " + got + "c (purse up " + gained + "c), " + sold.getCount() + " left");
        else helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aFencePaysMoreForLiftedGoodsAtPickpocketing99(GameTestHelper helper) {
        TownShopGameTest.shop(helper, "butcher");
        ServerPlayer p = seller(helper, THIEF);
        Optional<Skill> pickpocketing = Skill.byId("pickpocketing");
        if (pickpocketing.isEmpty()) {
            helper.fail("The pack has no Pickpocketing skill");
            return;
        }
        Progress progress = ExileXp.of(p).progress();
        long had = progress.xp(pickpocketing.get());
        ItemStack marked = marked(new ItemStack(grain(), GRAIN));
        try {
            progress.restoreXp(pickpocketing.get(), 0);
            long plain = FenceSale.price(p, marked);
            progress.restoreXp(pickpocketing.get(), XpCurve.xpForLevel(99));
            long lifted = FenceSale.price(p, marked), honest = FenceSale.honest(p, marked);
            if (ExileSkills.bonus(p, "pickpocketing.lifted_items_sell") <= 0)
                helper.fail("Pickpocketing 99 gave no lifted-goods bonus");
            else if (plain <= 0 || lifted <= plain || lifted > honest)
                helper.fail("At Pickpocketing 99 the fence paid " + lifted + "c against " + plain + "c (honest " + honest + "c)");
            else helper.succeed();
        } finally {
            progress.restoreXp(pickpocketing.get(), had);
        }
    }

    private static ServerPlayer seller(GameTestHelper helper, GameProfile profile) {
        ServerPlayer p = FakePlayerFactory.get(helper.getLevel(), profile);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.getInventory().clearContent();
        p.setData(Purse.COPPER, 0L);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(FENCE_AT.east(1)));
        p.moveTo(at.x, at.y, at.z);
        return p;
    }

    /** A fence living in the fixture's town, standing at {@code FENCE_AT}. */
    private static TownspersonEntity fence(GameTestHelper helper, TownShopGameTest.Shop1 s) {
        ServerLevel level = helper.getLevel();
        Townsperson person = new Townsperson(UUID.randomUUID(), Fences.ID);
        s.town().settlement.people.add(person);
        TownspersonEntity e = CommonsRegistries.TOWNSPERSON.get().create(level);
        e.setUUID(person.id);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(FENCE_AT));
        e.moveTo(at.x, at.y, at.z, 0F, 0F);
        e.setNoAi(true);
        level.addFreshEntity(e);
        return e;
    }

    private static ItemStack marked(ItemStack clean) {
        ItemStack stack = clean.copy();
        stack.set(LiftedMark.TYPE.get(), new LiftedMark(UUID.randomUUID(), "Test Mark"));
        return stack;
    }

    private static Item grain() {
        return TownShop.goods("grain").orElseThrow(() -> new IllegalStateException("no item for grain"));
    }
}
