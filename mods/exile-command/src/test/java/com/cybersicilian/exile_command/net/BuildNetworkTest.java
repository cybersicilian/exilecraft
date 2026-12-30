package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile.rules.command.BuildQueue;
import com.cybersicilian.exile.rules.command.StreetPlan;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BuildNetworkTest {
    private static <T> void check(StreamCodec<ByteBuf, T> codec, T msg) {
        var b = Unpooled.buffer();
        try {
            codec.encode(b, msg);
            assertEquals(msg, codec.decode(b));
            assertFalse(b.isReadable());
        } finally {
            b.release();
        }
    }

    @Test void lastPageIncludesPausableSitesFullBillsAndTheNextOrder() {
        var site = new BuildNetwork.Site("h46", 3, 88123456789L, new BlockPos(-450, 66, 73),
                BuildQueue.Mode.PAUSED, BuildNetwork.Phase.FITTING, 2, 8, 133, 1);
        var bill = IntStream.range(0, BuildNetwork.MAX_NEEDS).mapToObj(i ->
                new BuildNetwork.Need("item" + i, 5, 3, i % 2 == 0)).toList();
        var row = new BuildNetwork.Row("exile_command:stamp/house", "", 66, site, bill);
        var book = new BuildNetwork.Works(true, "", "", "", 2, 4, 1, 3, true, true, UUID.randomUUID(),
                24, 25, 4, BuildNetwork.Feedback.CHANGED, List.of(row), List.of(
                        new BuildNetwork.Batch("minecraft:birch_door", 3, List.of(
                                new BuildNetwork.Need("minecraft:birch_planks", 6, 2, true)))));
        check(BuildNetwork.Works.CODEC, book);
        check(BuildNetwork.Works.CODEC, BuildNetwork.Works.NONE);
        check(BuildNetwork.Order.CODEC, BuildNetwork.Order.read(book, 12));
        var pledge = new BuildNetwork.Delivery(new BuildNetwork.Order(book.townId(), site.key(), site.stage(),
                site.revision(), -1, book.first()), bill.getFirst(), 3, 2);
        check(BuildNetwork.Delivery.CODEC, pledge);
        check(BuildNetwork.Order.CODEC, BuildNetwork.Order.edit(book, site, BuildQueue.Change.TOGGLE));
    }

    @Test void goodsRoutesToTheCheapestEligibleRoomWithoutGuessingFromAName() {
        var ready = java.util.Collections.nCopies(StreetPlan.LIMIT, 0);
        var missing = java.util.Collections.nCopies(StreetPlan.LIMIT, 4);
        var special = new StampNetwork.Row("example:joinery", "", 5, 5, ready, List.of("joinery", "workshop"));
        var open = new StampNetwork.Row("example:smithy", "", 3, 3, ready, List.of());
        var full = new StampNetwork.Row("example:factory", "", 3, 3, missing, List.of("workshop"));
        var plans = new StampNetwork.Book(true, List.of(open, full, special));
        assertEquals(2, plans.forRoom("workshop"));
        assertEquals(2, plans.forRoom("joinery"));
        assertEquals(-1, plans.forRoom("smithy"));
        assertEquals(-1, StampNetwork.Book.NONE.forRoom("study"));
    }

    @Test void draftPlacementAndErasureAreExplicitAndPreserveBothEndpoints() {
        var from = new BlockPos(14, 63, 49);
        var to = new BlockPos(42, 63, 49);
        assertFalse(new StampNetwork.Order("cottage", from, 2).draft());
        assertFalse(new StampNetwork.Order("cottage", from, to, 2).draft());
        check(StampNetwork.Order.CODEC, new StampNetwork.Order("cottage", from, to, 2, true));
        check(BuildNetwork.Order.CODEC, new BuildNetwork.Order(UUID.randomUUID(), "s22", 0, 0,
                BuildQueue.Change.ERASE_DRAFT.ordinal(), 0));
    }

    @Test void everyLotGetsItsOwnShortageAndBothEndpointsReachTheSurveyor() {
        var costs = IntStream.rangeClosed(1, StreetPlan.LIMIT).map(i -> i * i + 2).boxed().toList();
        var row = new StampNetwork.Row("exile_command:stamp/study", "minecraft:lectern", 5, 9, costs, List.of("study"));
        var pin = new StampNetwork.Pin("b10", row.id(), new BlockPos(4, 55, -25), 5, 9, BuildQueue.Mode.PAUSED);
        var book = new StampNetwork.Book(true, List.of(row), UUID.randomUUID(), List.of(pin), "planned", StreetPlan.LIMIT);
        assertEquals(new BlockPos(6, 55, -21), pin.middle());
        var look = BuildNetwork.Order.inspect(book.townId(), pin.site());
        assertEquals(-1, look.change());
        check(BuildNetwork.Order.CODEC, look);
        check(StampNetwork.Book.CODEC, book.reply("captured", 0));
        check(StampNetwork.Book.CODEC, book);
        check(StampNetwork.Order.CODEC, new StampNetwork.Order(row.id(), new BlockPos(22, 78, 43),
                new BlockPos(-9, 76, 41), 1));
        assertThrows(IllegalArgumentException.class, () -> new StampNetwork.Row("a", "b", 5, 9, List.of(74), List.of()));
    }
}
