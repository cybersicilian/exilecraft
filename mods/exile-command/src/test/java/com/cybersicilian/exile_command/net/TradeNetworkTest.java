package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile.rules.work.SupplyCause;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TradeNetworkTest {
    @Test void rowsBeyondTwentyFourAndBothFloorsReachTheOtherSide() {
        var rows = IntStream.range(0, TradeNetwork.MAX_ROWS).mapToObj(i ->
                new TradeNetwork.Row("item" + i, "", i, 12, 7, 4, 2, 98, 93, i == 31 ? 157 : -1)).toList();
        var book = new TradeNetwork.Book(4, 2, 1, true, false, rows).refresh();
        var order = new TradeNetwork.Order("item31", TradeNetwork.KEEP_ALL, 7);
        var b = Unpooled.buffer();
        try {
            TradeNetwork.Book.CODEC.encode(b, book);
            TradeNetwork.Order.CODEC.encode(b, order);
            assertEquals(book, TradeNetwork.Book.CODEC.decode(b));
            assertEquals(order, TradeNetwork.Order.CODEC.decode(b));
            assertEquals(0, b.readableBytes());
        } finally {
            b.release();
        }
    }

    @Test void theBottleneckAndLargeVolumeSurviveTownSync() {
        assertTrue(TradeNetwork.MAX_ROWS >= 141);
        var causes = SupplyCause.values();
        var rows = IntStream.range(0, TradeNetwork.MAX_ROWS).mapToObj(i ->
                new TownView.Good("item" + i, 8, 5, 23, 3, 4_000_000_000L, causes[i % causes.length], "ore",
                        3, 4, i > 128 ? 37 : -1)).toList();
        var view = new TownView(List.of(), List.of(), TownView.Figures.NONE, rows);
        var b = new FriendlyByteBuf(Unpooled.buffer());
        try {
            TownView.CODEC.encode(b, view);
            assertEquals(view, TownView.CODEC.decode(b));
            assertEquals(0, b.readableBytes());
        } finally {
            b.release();
        }
    }
}
