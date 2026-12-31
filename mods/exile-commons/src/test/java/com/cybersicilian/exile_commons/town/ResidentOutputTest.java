package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile.rules.work.ShiftIssue;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.room.RoomType;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ResidentOutputTest {
    private final Settlement town = new Settlement(new UUID(1, 22), "Alderwick", 0);
    private final Townsperson person = new Townsperson(new UUID(1, 123), null);
    private final CommodityRegistry goods = CommodityRegistry.defaults();
    private final Profession trade = new Profession("toolsmith", RoomType.WORKSHOP, "tools",
            .75, Map.of("ingots", .5), "smithing");
    private final Map<String, Profession> jobs = Map.of(trade.id(), trade);

    ResidentOutputTest() {
        town.day = 5;
        person.profession = trade.id();
        town.people.add(person);
        town.rooms.put(trade.workRoom(), 1);
    }

    @Test void aPinOrAnIdleWorkshopDoesNotPromiseAnItem() {
        WorkshopDay.run(town, goods, jobs, town.market, null);
        assertTrue(town.outputToday(person.id).isEmpty());
        assertEquals(new ShiftIssue(ShiftIssue.Kind.NO_INPUT,"ingots"),town.missedToday(person.id,trade.id()).orElseThrow());
        assertFalse(town.workedToday(person.id));
        assertTrue(town.missedToday(person.id,"smelter").isEmpty());
        town.rooms.clear();
        town.market.setStock("ingots", 1);
        WorkshopDay.run(town, goods, jobs, town.market, null);
        assertTrue(town.outputToday(person.id).isEmpty());
        assertEquals(new ShiftIssue(ShiftIssue.Kind.NO_SEAT,trade.workRoom().id()),town.missedToday(person.id,trade.id()).orElseThrow());
        assertEquals(1, town.market.stock("ingots"), 1e-8);
        assertEquals(0, town.market.stock("tools"), 1e-8);
    }

    @Test void theReceiptMeasuresExactlyTheStockCreditedToTheNamedHand() {
        town.market.setStock("ingots", .1);
        var result = WorkshopDay.run(town, goods, jobs, town.market, null);
        var slip = town.outputToday(person.id).orElseThrow();
        assertEquals(5, slip.day());
        assertEquals("toolsmith", slip.trade());
        assertEquals("tools", slip.good());
        assertEquals(.2, slip.units(), 1e-8);
        assertEquals(result.get("tools"), slip.units(), 1e-8);
        assertEquals(town.market.stock("tools"), slip.units(), 1e-8);
        assertEquals(0, town.market.stock("ingots"), 1e-8);
        assertTrue(town.workedToday(person.id));
        assertTrue(town.outputToday(new UUID(1, 23)).isEmpty());
        town.day++;
        assertTrue(town.outputToday(person.id).isEmpty());
    }

    @Test void aReserveIsSeparateFromAnEmptyStoreAndDoesNotChangeStock() {
        // The preserver draws only a surplus. A hamlet has a meat target but no ingot target.
        var recipe=new Profession("preserver",RoomType.KITCHEN,"stores",2,
                Map.of("meat",.5,"salt",.1),"cooking",null,true);
        town.rooms.put(recipe.workRoom(),1);
        person.profession=recipe.id();
        var target=town.target(goods.get("meat").orElseThrow());
        assertTrue(target>0);
        town.market.setStock("meat",target);
        town.market.setStock("salt",12);
        WorkshopDay.run(town,goods,Map.of(recipe.id(),recipe),town.market,null);
        assertEquals(new ShiftIssue(ShiftIssue.Kind.PROTECTED,"meat"),town.missedToday(person.id,recipe.id()).orElseThrow());
        assertEquals(target,town.market.stock("meat"),1e-8);
        assertEquals(12,town.market.stock("salt"),1e-8);
        assertFalse(town.workedToday(person.id));
        town.day++;
        assertTrue(town.missedToday(person.id,recipe.id()).isEmpty());
    }

    @Test void aLaterDeliveryDoesNotRewriteTheReasonTheShiftMissed() {
        WorkshopDay.run(town,goods,jobs,town.market,null);
        town.market.setStock("ingots",8);
        assertEquals("ingots",town.missedToday(person.id,trade.id()).orElseThrow().subject());
        assertTrue(town.outputToday(person.id).isEmpty());
        town.day++;
        WorkshopDay.run(town,goods,jobs,town.market,null);
        assertTrue(town.outputToday(person.id).isPresent());
        assertTrue(town.missedToday(person.id,trade.id()).isEmpty());
        assertTrue(town.workedToday(person.id));
    }

    @Test void onlyTheHandThatRanOutOfInputsGetsTheWarning() {
        var other = new Townsperson(new UUID(1, 124), null);
        other.profession=trade.id();
        town.people.add(other);
        town.market.setStock("ingots",.1);
        WorkshopDay.run(town,goods,jobs,town.market,null);
        assertTrue(town.outputToday(person.id).isPresent());
        assertTrue(town.missedToday(person.id,trade.id()).isEmpty());
        assertTrue(town.outputToday(other.id).isEmpty());
        assertEquals("ingots",town.missedToday(other.id,trade.id()).orElseThrow().subject());
        assertFalse(town.workedToday(other.id));
    }

    @Test void aForecastNeverWritesAReceipt() {
        WorkshopDay.run(town,goods,jobs,town.market,new WorkshopDay.Forecast());
        assertTrue(town.missedToday(person.id,trade.id()).isEmpty());
        town.market.setStock("ingots", 1);
        var result = WorkshopDay.run(town, goods, jobs, town.market, new WorkshopDay.Forecast());
        assertTrue(result.getOrDefault("tools", 0d) > 0);
        assertTrue(town.outputToday(person.id).isEmpty());
        assertFalse(town.workedToday(person.id));
    }
}
