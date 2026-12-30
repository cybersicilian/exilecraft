package com.cybersicilian.exile_core.compat.create;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.box.PackageEntity;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.depot.DepotBehaviour;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.trains.schedule.Schedule;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Registered by CreateCompat only in profiles with real Create. */
@PrefixGameTestTemplate(false)
public final class FreightGameTest {
    private FreightGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void thumpClearsOnlyAStalledLoad(GameTestHelper h) {
        var at = new BlockPos(1,2,1);
        h.setBlock(at.below(),Blocks.BARREL);
        h.setBlock(at,AllBlocks.CHUTE.getDefaultState());
        var barrel = (BarrelBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(at.below()));
        for (int i=0;i<barrel.getContainerSize();i++) barrel.setItem(i,new ItemStack(Items.STONE,64));
        h.runAfterDelay(2,() -> {
            var chute = (com.simibubi.create.content.logistics.chute.ChuteBlockEntity)
                    h.getLevel().getBlockEntity(h.absolutePos(at));
            var p = com.cybersicilian.exile_core.api.MockPlayers.join(h,"chute_user");
            try {
                var load = (Obstruction)chute;
                int start = p.getInventory().countItem(Items.WHEAT);
                chute.setItem(new ItemStack(Items.WHEAT,11),.5F);
                h.assertFalse(load.exile$clear(p),"no extraction before a refusal");
                chute.tick();
                h.assertTrue(load.exile$clear(p) && chute.getItem().isEmpty(),"stalled stack cleared");
                h.assertTrue(!load.exile$clear(p) && p.getInventory().countItem(Items.WHEAT)==start+11,
                        "one intact stack, never a repeated payout");
                h.assertTrue(barrel.getItem(0).getCount()==64,"blocked inventory untouched");
            } finally { com.cybersicilian.exile_core.api.MockPlayers.leave(p); }
            h.succeed();
        });
    }

    private static ItemStack box(ItemStack... stacks) {
        var box = PackageItem.containing(List.of(stacks));
        PackageItem.addAddress(box, "Mill");
        return box;
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void twoParcelsKeepTheNinthStackAndTheLabel(GameTestHelper h) {
        var named = new ItemStack(Items.IRON_INGOT, 9);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Bridge Pins"));
        var a = box(new ItemStack(Items.IRON_INGOT, 61), named);
        var b = box(new ItemStack(Items.IRON_INGOT, 8));
        var copy = a.copy();
        var combined = Freight.merge(a, b);
        h.assertTrue(!combined.isEmpty() && Freight.address(combined).equals("Mill")
                && ItemStack.matches(copy, a) && Freight.contents(b).getFirst().getCount() == 8,
                "merge changed inputs or address");
        var load = Freight.contents(combined);
        h.assertTrue(load.size() == 3 && load.get(0).getCount() == 64 && load.get(1).getCount() == 5
                && ItemStack.matches(load.get(2), named), "components or overflow discarded");
        var tools = new ItemStackHandler(9);
        for (int i = 0; i < 9; i++) tools.setStackInSlot(i, new ItemStack(Items.IRON_PICKAXE));
        var full = PackageItem.containing(tools);
        PackageItem.addAddress(full, "Mill");
        h.assertTrue(Freight.contents(full).size() == 9 && Freight.merge(full, b).isEmpty(),
                "overflow or missing manifest line");
        PackageItem.addAddress(b, "East");
        h.assertTrue(Freight.merge(a, b).isEmpty(), "coalesced different destinations");
        PackageItem.addAddress(b, "Mill");
        PackageItem.setOrder(b, 71, 0, true, 0, true, null);
        h.assertTrue(Freight.merge(a, b).isEmpty() && !Freight.canSeal(b), "split a linked order");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void recipientSurvivesSaveAndThePackedBoxCannotBeCrushed(GameTestHelper h) {
        var parcel = box(new ItemStack(Items.GLASS, 3));
        var who = UUID.randomUUID();
        var stranger = UUID.randomUUID();
        h.assertTrue(Freight.seal(parcel, who) && !Freight.seal(parcel, stranger)
                && Freight.pad(parcel) && !Freight.pad(parcel), "replaced a seal or failed to pad");
        var lookup = h.getLevel().registryAccess();
        var saved = ItemStack.parse(lookup, parcel.save(lookup)).orElseThrow();
        h.assertTrue(Freight.sealed(saved) && Freight.addressedTo(saved, who) && !Freight.addressedTo(saved, stranger)
                && !Freight.mayOpen(saved, null) && Freight.padded(saved), "recipient lost on reload");
        var low = PackageEntity.fromItemStack(h.getLevel(), Vec3.ZERO, saved);
        var high = PackageEntity.fromItemStack(h.getLevel(), new Vec3(0, 2, 0), box(new ItemStack(Items.STICK)));
        h.assertTrue(!high.canCollideWith(low) && !low.hurt(h.getLevel().damageSources().generic(), 100)
                && low.isAlive() && Freight.contents(low.box).getFirst().getCount() == 3,
                "stacked, broke or lost the real shipment");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void authoredMailRouteAndForwardingKeepTheirBoundaries(GameTestHelper h) {
        var lookup = h.getLevel().registryAccess();
        var data = new Schedule().write(lookup);
        UUID author = UUID.randomUUID();
        data.putUUID("ExileAuthor", author);
        data.putBoolean("ExileMilkRun", true);
        var restored = Schedule.fromTag(lookup, data).write(lookup);
        h.assertTrue(restored.getUUID("ExileAuthor").equals(author) && restored.getBoolean("ExileMilkRun"),
                "mode or author lost across schedule save");
        var port = new ItemStackHandler(2);
        var plain = box(new ItemStack(Items.PAPER, 7));
        h.assertTrue(!RailFreight.hasMail(port, "Mill", false), "empty box caused a stop");
        port.setStackInSlot(1, plain);
        h.assertTrue(!RailFreight.hasMail(port, "Mill", false) && RailFreight.hasMail(port, "Mill", true)
                && RailFreight.hasMail(port, "Grove", false), "pickup and delivery were reversed");
        var rerouted = RailFreight.forward(plain, "Mill", "minecraft:paper", "Grove");
        h.assertTrue(Freight.address(rerouted).equals("Grove") && Freight.address(plain).equals("Mill")
                && Freight.contents(rerouted).getFirst().getCount() == 7, "parcel lost or misaddressed");
        var mixed = box(new ItemStack(Items.PAPER), new ItemStack(Items.STICK));
        h.assertTrue(RailFreight.forward(mixed, "Mill", "minecraft:paper", "Grove").isEmpty()
                && RailFreight.forward(plain, "Another", "minecraft:paper", "Grove").isEmpty()
                && Freight.seal(plain, author) && RailFreight.forward(plain, "Mill", "minecraft:paper", "Grove").isEmpty(),
                "forwarded someone else's, mixed or private mail");
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void onlyTheDeficitLeavesTheDepot(GameTestHelper h) {
        var bin = new BlockPos(1, 1, 1);
        var next = bin.east();
        h.setBlock(bin, Blocks.BARREL);
        h.setBlock(next, AllBlocks.DEPOT.getDefaultState());
        h.runAfterDelay(2, () -> {
            var world = h.getLevel();
            var barrel = (BarrelBlockEntity) world.getBlockEntity(h.absolutePos(bin));
            var stand = (DepotBlockEntity) world.getBlockEntity(h.absolutePos(next));
            var stock = BlockEntityBehaviour.get(world, h.absolutePos(next), DepotBehaviour.TYPE);
            stand.setHeldItem(new ItemStack(Items.WHEAT, 13));
            var target = new ItemStack(Items.WHEAT, 8);
            barrel.setItem(7, new ItemStack(Items.WHEAT, 3));
            h.assertTrue(StationStock.fill(barrel, stock.itemHandler, new ItemStack(Items.CARROT)) == 0
                    && StationStock.fill(barrel, stock.itemHandler, target) == 5
                    && StationStock.fill(barrel, stock.itemHandler, target) == 0
                    && barrel.getItem(7).getCount() == 8 && stand.getHeldItem().getCount() == 8,
                    "first call oversupplied, replayed or lost stock");
            barrel.removeItem(7, 2);
            h.assertTrue(StationStock.fill(barrel, stock.itemHandler, target) == 2
                    && barrel.getItem(7).getCount() == 8 && stand.getHeldItem().getCount() == 6,
                    "supply did not respond to consumption");
            h.succeed();
        });
    }
}
