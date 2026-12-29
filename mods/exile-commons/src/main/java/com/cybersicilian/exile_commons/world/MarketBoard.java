package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.PriceBook;
import com.cybersicilian.exile_commons.economy.PriceSlips;
import com.cybersicilian.exile_commons.economy.ShortWord;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The market board at the town square (#2123, docs/economy.md § What the player sees): using it stands the prices the
 * town posted at dawn up on it as a chalked slate ({@link PriceBook}), a picture per good with its price and an arrow
 * against yesterday's. Goods the town is short of come first (it buys them dear), glutted ones last and in shade (it
 * sells them cheap). Everyone near sees it, as every world board. A book and quill on it copies the prices onto paper,
 * a price slip, as at a stall ({@link PriceSlips#copy}).
 */
public final class MarketBoard {
    /** Most goods one board carries. */
    static final int MOST = 80;

    /** Where a good stands against what the town wants of it. */
    public enum Mark { SHORT, EVEN, GLUT }

    /**
     * One good on the board: its picture, today's price, yesterday's (-1: none posted), its mark, and the line written
     * on the board while it is pointed at.
     */
    public record Row(ItemStack icon, long copper, long yesterday, Mark mark, Component line) {}

    /** Server to client: stand the board at {@code pos} up with these goods. */
    public record View(BlockPos pos, List<Row> rows) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(ExileCommons.id("market_board"));
        public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.of((buf, m) -> {
            buf.writeBlockPos(m.pos);
            List<Row> rows = m.rows.subList(0, Math.min(MOST, m.rows.size()));
            buf.writeVarInt(rows.size());
            for (Row r : rows) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, r.icon());
                buf.writeVarLong(r.copper());
                buf.writeLong(r.yesterday());
                buf.writeEnum(r.mark());
                ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, r.line());
            }
        }, buf -> {
            BlockPos pos = buf.readBlockPos();
            int n = Math.min(MOST, buf.readVarInt());
            List<Row> rows = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                rows.add(new Row(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readVarLong(), buf.readLong(),
                        buf.readEnum(Mark.class), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf)));
            }
            return new View(pos, rows);
        });

        @Override
        public Type<View> type() { return TYPE; }
    }

    private MarketBoard() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(View.TYPE, View.CODEC, (m, ctx) -> ctx.enqueueWork(
                () -> com.cybersicilian.exile_commons.client.MarketSlate.open(m)));
    }

    /** Using the board: today's prices for {@code player}, or a refusal outside a town or where it deals in nothing. */
    static void open(ServerLevel level, BlockPos pos, ServerPlayer player) {
        Optional<SettlementData.Town> town = SettlementData.get(level.getServer()).townAt(level, pos);
        if (town.isEmpty()) {
            Cue.no(player, pos, Why.PLACE);
            return;
        }
        List<Row> rows = rows(level, town.get().settlement);
        if (rows.isEmpty()) Cue.no(player, pos, Why.EMPTY);
        else ToClient.send(player, new View(pos, rows));
    }

    /** A book and quill on the board: the town's prices copied onto a sheet of paper. */
    static void copy(ServerLevel level, BlockPos pos, ServerPlayer player) {
        SettlementData.get(level.getServer()).townAt(level, pos).ifPresentOrElse(
                town -> PriceSlips.copy(level, player, town, pos), () -> Cue.no(player, pos, Why.PLACE));
    }

    /** The board's goods: short first, then even, then glutted, each by name. */
    static List<Row> rows(ServerLevel level, Settlement s) {
        PriceBook.Posted posted = PriceBook.today(level.getServer(), s);
        List<Row> rows = new ArrayList<>();
        for (Commodity c : PriceSlips.dealt(s)) {
            Long today = posted.today().get(c.id());
            if (today == null) continue;   // a good the town took up since dawn: posted at the next
            long before = posted.yesterday().getOrDefault(c.id(), -1L);
            Mark mark = mark(s.market.stock(c.id()), s.target(c));
            ItemStack icon = TownShop.goods(c.id()).map(ItemStack::new).orElse(ItemStack.EMPTY);
            var detail = line(icon, today, before, mark).copy().append(Component.translatable(
                    "exile_commons.market_board.live", Coins.format(PriceSlips.now(s, c)), posted.volume().getOrDefault(c.id(), 0L)));
            rows.add(new Row(icon, today, before, mark, detail));
        }
        rows.sort(Comparator.comparing(Row::mark).thenComparing(r -> r.icon().getHoverName().getString()));
        return rows;
    }

    /** Short below {@link ShortWord#BELOW} of the stock the town wants, glutted as far above it. */
    static Mark mark(double stock, double target) {
        if (target <= 0) return Mark.EVEN;
        if (stock < target * ShortWord.BELOW) return Mark.SHORT;
        return stock > target / ShortWord.BELOW ? Mark.GLUT : Mark.EVEN;
    }

    /** "Wheat: 12g (10g yesterday). Short: the town buys." in plain words. */
    private static Component line(ItemStack icon, long today, long before, Mark mark) {
        Component price = before < 0 || before == today
                ? Component.translatable("exile_commons.market_board.price", icon.getHoverName(), Coins.format(today))
                : Component.translatable("exile_commons.market_board.price_was", icon.getHoverName(), Coins.format(today),
                        Coins.format(before));
        return mark == Mark.EVEN ? price : Component.empty().append(price).append(
                Component.translatable("exile_commons.market_board." + mark.name().toLowerCase(java.util.Locale.ROOT)));
    }
}
