package com.cybersicilian.exile.compat.numismatics;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.purse.Purse;
import dev.ithundxr.createnumismatics.Numismatics;
import dev.ithundxr.createnumismatics.content.backend.BankAccount;
import dev.ithundxr.createnumismatics.content.backend.Coin;
import dev.ithundxr.createnumismatics.content.backend.ReasonHolder;
import dev.ithundxr.createnumismatics.content.depositor.BrassDepositorBlockEntity;
import dev.ithundxr.createnumismatics.content.salepoint.SalepointBlockEntity;
import dev.ithundxr.createnumismatics.content.salepoint.states.SalepointTypes;
import dev.ithundxr.createnumismatics.content.vendor.VendorBlockEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import com.mojang.authlib.GameProfile;

/** The bodies of {@link NumismaticsGameTest}; loaded only with Numismatics, Exile Core and Exile Commons. */
final class NumismaticsChecks {
    private static final TagKey<Item> HIDDEN =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "hidden_from_recipe_viewers"));

    private NumismaticsChecks() {}

    /** A Vendor selling one apple for 2 silver 5 copper: paid from a purse, banked in the owner's Ledger account. */
    static void vendorSellsForCopperFromThePurse(GameTestHelper helper) {
        SettlementData ledger = townLedger(helper);
        ServerPlayer owner = player(helper);
        ServerPlayer buyer = player(helper);
        VendorBlockEntity vendor = vendor(helper, owner, new ItemStack(Items.APPLE, 16));
        vendor.setPrice(Coin.SPROCKET, 2);
        vendor.setPrice(Coin.SPUR, 5);
        helper.assertTrue(vendor.getTotalPrice() == 205, "price 2 silver 5 copper is 205 copper, not " + vendor.getTotalPrice());

        Purse.add(buyer, 100);
        vendor.tryTransaction(buyer, InteractionHand.MAIN_HAND, false);
        helper.assertTrue(Purse.balance(buyer) == 100 && count(buyer, Items.APPLE) == 0, "a purse of 1 silver can't buy it");

        Purse.add(buyer, 200);
        vendor.tryTransaction(buyer, InteractionHand.MAIN_HAND, false);
        helper.assertTrue(Purse.balance(buyer) == 95, "205 copper taken from a purse of 300, left " + Purse.balance(buyer));
        helper.assertTrue(count(buyer, Items.APPLE) == 1, "the buyer got the apple");
        helper.assertTrue(LedgerAccounts.balance(ledger, owner.getUUID()) == 205,
                "the owner banked 205 copper, has " + LedgerAccounts.balance(ledger, owner.getUUID()));
        helper.assertTrue(noNumismaticsCoins(buyer) && noNumismaticsCoins(owner), "no Numismatics coin was made");
        helper.succeed();
    }

    /** A Vendor buying apples at 30 copper pays the seller into their purse from the owner's Ledger account. */
    static void vendorBuyingPaysIntoThePurse(GameTestHelper helper) {
        SettlementData ledger = townLedger(helper);
        ServerPlayer owner = player(helper);
        ServerPlayer seller = player(helper);
        VendorBlockEntity vendor = vendor(helper, owner, ItemStack.EMPTY);
        vendor.setMode(VendorBlockEntity.Mode.BUY);
        vendor.setPrice(Coin.BEVEL, 3);
        Numismatics.BANK.getOrCreateAccount(owner.getUUID(), BankAccount.Type.PLAYER).deposit(50);

        seller.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 2));
        vendor.tryTransaction(seller, InteractionHand.MAIN_HAND, false);
        helper.assertTrue(Purse.balance(seller) == 30, "the seller was paid 30 copper, has " + Purse.balance(seller));
        helper.assertTrue(LedgerAccounts.balance(ledger, owner.getUUID()) == 20, "the owner's account paid it");
        helper.assertTrue(count(seller, Items.APPLE) == 1, "one apple sold");
        vendor.tryTransaction(seller, InteractionHand.MAIN_HAND, false);
        helper.assertTrue(Purse.balance(seller) == 30 && count(seller, Items.APPLE) == 1, "20 copper left can't buy another");
        helper.assertTrue(noNumismaticsCoins(seller), "no Numismatics coin was made");
        helper.succeed();
    }

    /** A Brass Depositor priced at 50 copper powers (opening a train toll) only once a purse pays it. */
    static void brassDepositorOpensATollForCoins(GameTestHelper helper) {
        SettlementData ledger = townLedger(helper);
        ServerPlayer owner = player(helper);
        ServerPlayer rider = player(helper);
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, block("brass_depositor").defaultBlockState());
        BrassDepositorBlockEntity depositor = (BrassDepositorBlockEntity) helper.getBlockEntity(pos);
        depositor.ensureOwned(owner);
        depositor.setPrice(Coin.SPUR, 50);

        Purse.add(rider, 40);
        use(helper, pos, rider);
        helper.assertBlockProperty(pos, BlockStateProperties.POWERED, false);
        helper.assertTrue(Purse.balance(rider) == 40, "a short purse pays nothing");

        Purse.add(rider, 20);
        use(helper, pos, rider);
        helper.assertBlockProperty(pos, BlockStateProperties.POWERED, true);
        helper.assertTrue(Purse.balance(rider) == 10, "the toll took 50 copper, left " + Purse.balance(rider));
        helper.assertTrue(LedgerAccounts.balance(ledger, owner.getUUID()) == 50, "the toll was banked for the owner");
        helper.succeed();
    }

    /** A Numismatics account reads and writes the Ledger: deposits, a Ledger-side change, and a withdrawal. */
    static void bankAccountsAreTheTownLedger(GameTestHelper helper) {
        SettlementData ledger = townLedger(helper);
        UUID id = UUID.randomUUID();
        BankAccount account = Numismatics.BANK.getOrCreateAccount(id, BankAccount.Type.PLAYER);
        helper.assertTrue(account.getBalance() == 0, "a new account starts empty (no starter money)");
        account.deposit(250);
        helper.assertTrue(LedgerAccounts.balance(ledger, id) == 250, "a deposit lands on the Ledger");
        SettlementData.Town town = ledger.towns().iterator().next();
        ledger.deposit(town, id, 100);
        helper.assertTrue(account.getBalance() == 350, "the account sees the Ledger, read " + account.getBalance());
        helper.assertTrue(account.deduct(300, ReasonHolder.IGNORED), "a 300 withdrawal");
        helper.assertTrue(LedgerAccounts.balance(ledger, id) == 50, "the withdrawal left 50 on the Ledger");
        helper.assertFalse(account.deduct(60, ReasonHolder.IGNORED), "no overdraft");
        helper.succeed();
    }

    /** The six denominations are copper amounts, and Numismatics' coin items are hidden from recipe viewers. */
    static void numismaticsCoinsNeverAppear(GameTestHelper helper) {
        int[] copper = {1, 10, 100, 1_000, 10_000, 100_000};
        for (Coin coin : Coin.values()) {
            helper.assertTrue(coin.value == copper[coin.ordinal()], coin + " is worth " + coin.value + " copper");
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("numismatics", coin.getName()));
            helper.assertTrue(item.builtInRegistryHolder().is(HIDDEN), coin.getName() + " is hidden from recipe viewers");
        }
        helper.assertTrue(Coin.SPROCKET.getTranslationKey().startsWith("exile_compat."), "denominations named in copper");
        helper.succeed();
    }

    /** #3283: a town buys a fairly priced lot from a stocked Salepoint on town ground and pays the owner's Ledger. */
    static void townBuysFromAStockedSalepoint(GameTestHelper helper) {
        SettlementData ledger = townLedger(helper);
        SettlementData.Town town = ledger.towns().iterator().next();
        town.settlement.market.addTreasury(500);
        long treasuryBefore = town.settlement.market.treasury();
        ServerPlayer owner = player(helper);

        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, block("salepoint").defaultBlockState());
        SalepointBlockEntity salepoint = (SalepointBlockEntity) helper.getBlockEntity(pos);
        salepoint.ensureOwned(owner);
        salepoint.setPrice(Coin.SPUR, 5);
        CompoundTag stateTag = new CompoundTag();
        stateTag.putString("id", SalepointTypes.ITEM.getId());
        stateTag.putUUID("UUID", UUID.randomUUID());
        stateTag.put("Filter", new ItemStack(Items.WHEAT, 2).save(helper.getLevel().registryAccess()));
        ListTag bufferTag = new ListTag();
        bufferTag.add(new ItemStack(Items.WHEAT, 6).save(helper.getLevel().registryAccess()));
        stateTag.put("Buffer", bufferTag);
        CompoundTag wrapper = new CompoundTag();
        wrapper.put("state", stateTag);
        wrapper.put("pos", NbtUtils.writeBlockPos(BlockPos.ZERO));
        CompoundTag beTag = salepoint.saveWithoutMetadata(helper.getLevel().registryAccess());
        beTag.put("SalepointState", wrapper);
        salepoint.loadWithComponents(beTag, helper.getLevel().registryAccess());

        helper.assertTrue(TownSalepoints.buyOnce(helper.getLevel(), salepoint, owner.getUUID()),
                "town should buy a fairly priced wheat lot from the Salepoint");
        helper.assertTrue(LedgerAccounts.balance(ledger, owner.getUUID()) == 5,
                "owner Ledger account should receive 5 copper, has " + LedgerAccounts.balance(ledger, owner.getUUID()));
        helper.assertTrue(town.settlement.market.treasury() == treasuryBefore - 5,
                "town treasury should pay the 5 copper");
        helper.succeed();
    }

    /** A fake player of its own (FakePlayerFactory caches by profile; mock players can't take mod payloads here). */
    private static ServerPlayer player(GameTestHelper helper) {
        UUID id = UUID.randomUUID();
        return FakePlayerFactory.get(helper.getLevel(), new GameProfile(id, "numis-" + id.toString().substring(0, 8)));
    }

    private static SettlementData townLedger(GameTestHelper helper) {
        SettlementData data = SettlementData.get(helper.getLevel().getServer());
        if (!data.towns().iterator().hasNext()) data.found(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), "Numisburg");
        return data;
    }

    private static VendorBlockEntity vendor(GameTestHelper helper, ServerPlayer owner, ItemStack stock) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, block("vendor").defaultBlockState());
        VendorBlockEntity vendor = (VendorBlockEntity) helper.getBlockEntity(pos);
        vendor.ensureOwned(owner);
        vendor.filterContainer.setItem(0, new ItemStack(Items.APPLE));
        vendor.items.set(0, stock);
        return vendor;
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("numismatics", id));
    }

    /** The player uses the block's front with an empty hand, as at a toll gate. */
    private static void use(GameTestHelper helper, BlockPos rel, ServerPlayer player) {
        BlockPos abs = helper.absolutePos(rel);
        BlockState state = helper.getLevel().getBlockState(abs);
        Direction front = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs).relative(front, 0.5), front, abs, false);
        state.useItemOn(player.getItemInHand(InteractionHand.MAIN_HAND), helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static boolean noNumismaticsCoins(ServerPlayer player) {
        for (ItemStack s : player.getInventory().items) {
            if (!s.isEmpty() && BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("numismatics")) return false;
        }
        return true;
    }
}
