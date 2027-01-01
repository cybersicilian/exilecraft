package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.chemistry.ElementChart;
import com.cybersicilian.exile_core.chemistry.ElementChartData;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Ledger's Chart page (#1122; #34 hook 1): the Chemist's Chart as this player has filled it. Sent inside the
 * Ledger's pages under {@value #KEY}: each square the server's Chart can fill ({@link ElementChartData}) with its
 * state, and which are Starfall elements; the client draws every element of the makeup table, these filled or marked.
 * The client keeps the last one in {@link #latest}.
 */
public record ChartPage(Map<String, ElementChart.Square> squares, List<String> fantasy) {
    public static final String KEY = "chart";
    public static final ChartPage EMPTY = new ChartPage(Map.of(), List.of());
    /** Client: the page from the last Ledger the server sent. */
    public static ChartPage latest = EMPTY;

    public ElementChart.Square square(String symbol) { return squares.getOrDefault(symbol, ElementChart.Square.EMPTY); }

    public static CompoundTag write(ServerPlayer player) {
        Progress p = ExileXp.of(player).progress();
        ElementChart chart = ElementChartData.chart();
        ListTag squares = new ListTag();
        for (ElementChart.Element e : chart.elements()) {
            CompoundTag s = new CompoundTag();
            s.putString("y", e.symbol());
            s.putString("state", chart.square(p, e.symbol()).name());
            s.putBoolean("fantasy", e.fantasy());
            squares.add(s);
        }
        CompoundTag t = new CompoundTag();
        if (com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED && p.seen("lab:isolate:Ve")
                && chart.elements().stream().noneMatch(e->e.symbol().equals("Ve"))) {
            CompoundTag s=new CompoundTag();
            s.putString("y","Ve");
            s.putString("state",ElementChart.Square.FILLED.name());
            s.putBoolean("fantasy",true);
            squares.add(s);
        }
        if (com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED) {
            for (String key:p.firsts()) {
                if (!key.startsWith("lab:isolate:Q")) continue;
                String symbol=key.substring("lab:isolate:".length());
                if (com.cybersicilian.exile.rules.matter.SpectralSeries.decode(symbol).isEmpty()) continue;
                var s=new CompoundTag();
                s.putString("y",symbol);
                s.putString("state",ElementChart.Square.FILLED.name());
                squares.add(s);
            }
        }
        t.put("squares", squares);
        return t;
    }

    public static ChartPage read(CompoundTag t) {
        Map<String, ElementChart.Square> squares = new LinkedHashMap<>();
        List<String> fantasy = new ArrayList<>();
        ListTag l = t.getList("squares", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag s = l.getCompound(i);
            String y = s.getString("y");
            try {
                squares.put(y, ElementChart.Square.valueOf(s.getString("state")));
            } catch (IllegalArgumentException ex) {
                squares.put(y, ElementChart.Square.EMPTY);
            }
            if (s.getBoolean("fantasy")) fantasy.add(y);
        }
        return new ChartPage(Collections.unmodifiableMap(squares), List.copyOf(fantasy));
    }
}
