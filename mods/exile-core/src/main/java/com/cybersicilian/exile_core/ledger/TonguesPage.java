package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile_core.tongue.Hearing;
import com.cybersicilian.exile_core.tongue.Tongues;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Ledger's Tongues page (docs/languages.md): each tongue this character was born to or has studied, and how much of
 * it they understand. Sent under {@value #KEY}; the client keeps the last in {@link #latest}.
 */
public record TonguesPage(List<Row> rows) {
    public static final String KEY = "tongues";
    /** Client: the page from the last Ledger the server sent. */
    public static TonguesPage latest = new TonguesPage(List.of());

    public record Row(String name, float known, boolean born) {}

    public static ListTag write(ServerPlayer p) {
        ListTag out = new ListTag();
        for (Tongue t : Tongues.all().values()) {
            boolean born = Hearing.born(p, t);
            if (!born && p.getData(Hearing.STUDY).points(t.id()) <= 0) continue;
            CompoundTag r = new CompoundTag();
            r.putString("name", t.name());
            r.putFloat("known", (float) Hearing.known(p, t));
            r.putBoolean("born", born);
            out.add(r);
        }
        return out;
    }

    public static TonguesPage read(CompoundTag page) {
        List<Row> rows = new ArrayList<>();
        ListTag l = page.getList(KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) {
            CompoundTag r = l.getCompound(i);
            rows.add(new Row(r.getString("name"), r.getFloat("known"), r.getBoolean("born")));
        }
        rows.sort(java.util.Comparator.comparingDouble((Row r) -> r.known()).reversed().thenComparing(Row::name));
        return new TonguesPage(List.copyOf(rows));
    }
}
