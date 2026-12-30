package com.cybersicilian.exile_core.multiblock.service;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile_core.multiblock.service.ProductionRoutes.Stock;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RouteStockTest {
    @BeforeAll static void items() {
        if (net.neoforged.fml.loading.LoadingModList.get() == null)
            net.neoforged.fml.loading.LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    @Test void aRouteCanSpecifyMoreThanOneSlotOfStock() {
        var data = JsonParser.parseString("""
            {"optics":{"name":"Optics","steps":[["minecraft:furnace"],["minecraft:anvil"]],
            "act":1,"ticks":80,"kind":"PRODUCT","feed":{"item":"minecraft:spyglass","count":3},
            "extra":{"item":"minecraft:book","count":2},"product":{"item":"minecraft:flint_and_steel","count":2}}}
            """);
        var index = ProductionRoutes.read(Map.of(ResourceLocation.withDefaultNamespace("trial"), data));
        assertEquals(2, index.size());
        var order = index.values().iterator().next().getFirst();
        assertEquals(3, order.feed().count());
        var result = RouteWork.products(order.product());
        assertEquals(List.of(1, 1), result.stream().map(ItemStack::getCount).toList());
        assertEquals(List.of(16, 16, 1), RouteWork.products(new Stock(Items.ENDER_PEARL, 33))
                .stream().map(ItemStack::getCount).toList());
    }

    @Test void reserveWithoutCountingTheHeldSlotTwiceOrChargingModifiedItems() {
        var cost = new Stock(Items.SPYGLASS, 3);
        var held = new ItemStack(Items.SPYGLASS);
        var spare = held.copy();
        var last = held.copy();
        var named = held.copy();
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Saved"));
        assertTrue(RouteWork.payment(cost, held, List.of(held, spare, named)).isEmpty());
        var plan = RouteWork.payment(cost, held, List.of(spare, held, named, last));
        assertEquals(3, plan.size());
        assertEquals(1, held.getCount());
        plan.forEach(RouteWork.Debit::take);
        assertTrue(held.isEmpty() && spare.isEmpty() && last.isEmpty());
        assertEquals(1, named.getCount());
    }

    @Test void ordinaryFeedMustStillBeHeldAndExtrasCanBeSplit() {
        var held = new ItemStack(Items.PAPER, 2);
        var spare = new ItemStack(Items.PAPER, 3);
        var cost = new Stock(Items.PAPER, 4);
        assertTrue(RouteWork.payment(cost, held, List.of(held, spare)).isEmpty());
        RouteWork.payment(cost, null, List.of(held, spare)).forEach(RouteWork.Debit::take);
        assertTrue(held.isEmpty());
        assertEquals(1, spare.getCount());
    }
}
