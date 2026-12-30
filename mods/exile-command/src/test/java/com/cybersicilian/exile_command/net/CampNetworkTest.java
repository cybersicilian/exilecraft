package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile.rules.command.StreetPlan;
import com.cybersicilian.exile_command.logic.Territory;
import com.cybersicilian.exile_command.role.Task;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CampNetworkTest {
    private static <T> void roundTrip(StreamCodec<ByteBuf, T> codec, T value) {
        var b = Unpooled.buffer();
        try {
            codec.encode(b, value);
            assertEquals(value, codec.decode(b));
            assertFalse(b.isReadable());
        } finally { b.release(); }
    }

    @Test void aPaidOrderNamesAnExactBedAndMealAndAnUnpaidOrderDoesNot() {
        var offer = new CampNetwork.Offer(4, 3, new BlockPos(-20, 71, 240).asLong(), "minecraft:bread", true, true);
        var state = new CampNetwork.State(true, true, 0, 1, 0, false);
        var stock = new CampNetwork.Stock(2, true, false, 65536, 31, CampNetwork.Source.NO_TARGET);
        var bill = List.of(new CampNetwork.Lack("minecraft:birch_log", 41, true),
                new CampNetwork.Lack("exile_core:workbench", 2, false));
        var person = new CampNetwork.Resident(23, "Mara", "", "fell", Task.HAULING, false);
        var roster = Collections.nCopies(4, person);
        var yard = new CampNetwork.Yard(2, true, true, true, new BlockPos(-63, 71, 42).asLong(), true);
        var watch = new CampNetwork.Watch(0, 1, 4);
        var plan = new CampNetwork.Settlement(false, true, true, true, 1, 6, CampNetwork.Next.HAMMER);
        assertThrows(IllegalArgumentException.class, () -> new CampNetwork.Settlement(false, true, true, false, 5, 0, CampNetwork.Next.READY));
        var book = new CampNetwork.Book(UUID.randomUUID(), 135, CampNetwork.Result.SIGNED, offer, state, stock, stock,
                yard, watch, plan, roster, bill);
        assertEquals(0, new CampNetwork.Yard(1, true, true, false, yard.at(), false).at());
        roundTrip(CampNetwork.Book.CODEC, book);
        roundTrip(CampNetwork.Book.CODEC, CampNetwork.Book.EMPTY);
        roundTrip(CampNetwork.Order.CODEC, CampNetwork.Order.ask());
        assertThrows(IllegalArgumentException.class, () -> new CampNetwork.Book(book.town(), 1, book.result(),
                offer, state, stock, stock, yard, watch, plan, Collections.nCopies(5, person), bill));
        assertThrows(IllegalArgumentException.class, () -> new CampNetwork.Book(book.town(), 1, book.result(),
                offer, state, stock, stock, yard, watch, plan, roster, Collections.nCopies(9, bill.getFirst())));
        assertThrows(IllegalArgumentException.class, () -> new CampNetwork.Lack("minecraft:birch_log", 0, true));
        for (var act : CampNetwork.Act.values()) {
            var order = CampNetwork.Order.from(book, act);
            roundTrip(CampNetwork.Order.CODEC, order);
            assertEquals(act == CampNetwork.Act.INVITE ? offer.food() : "", order.food());
            assertEquals(act == CampNetwork.Act.INVITE ? offer.bed() : 0L, order.bed());
            assertEquals(book.revision(), order.revision());
            assertEquals(book.town(), order.town());
        }
    }

    @Test void civicViewCannotBeConfusedWithACommandPost() {
        for (boolean planning : new boolean[]{true, false})
            roundTrip(CommandNetwork.OpenView.CODEC, new CommandNetwork.OpenView(new BlockPos(-3, 72, 5), 48,
                    new Territory(-3, 5, 96), planning));
    }

    @Test void surveyOrdersBothWallTypesWithoutMovingSpeciesOrForgettingTheOverride() {
        var gaps = Collections.nCopies(StreetPlan.LIMIT, 28);
        var birch = new StampNetwork.Timber("birch", gaps, 81, 29, 12, 200);
        var stone = new StampNetwork.Timber("birch_stone", gaps, 25, 81, 12, 200);
        var oak = new StampNetwork.Timber("oak", gaps);
        var row = new StampNetwork.Row("exile_command:stamp/camp_lodge", "minecraft:white_bed", 7, 7,
                gaps, List.of("bunkroom"), List.of(stone, oak, birch));
        assertEquals(stone, row.material(""));
        assertEquals(List.of("birch", "oak"), row.species());
        assertEquals("birch_stone", row.choose("birch", true));
        assertEquals("birch", row.choose("birch", false));
        assertEquals("oak", row.choose("oak", true));
        roundTrip(StampNetwork.Row.CODEC, row);
    }

    @Test void priceAndOrderRetainTheChosenMaterialAcrossAWholeStreet() {
        var oak = new StampNetwork.Timber("oak", Collections.nCopies(StreetPlan.LIMIT, 28));
        var birch = new StampNetwork.Timber("birch", Collections.nCopies(StreetPlan.LIMIT, 42));
        var row = new StampNetwork.Row("exile_command:stamp/builders_shed", "exile_core:workbench",
                5, 5, oak.gaps(), List.of("workshop"), List.of(oak, birch));
        assertEquals(oak, row.material("spruce"));
        assertEquals(birch, row.material("birch"));
        roundTrip(StampNetwork.Row.CODEC, row);
        roundTrip(StampNetwork.Order.CODEC, new StampNetwork.Order(row.id(), BlockPos.ZERO, new BlockPos(49, 0, 0),
                3, true, "birch"));
        assertThrows(IllegalArgumentException.class, () -> new StampNetwork.Timber("oak", List.of(90)));
    }
}
