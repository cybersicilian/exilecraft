package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.JobNetwork.Book;
import com.cybersicilian.exile_command.net.JobNetwork.Row;
import com.cybersicilian.exile_command.net.WorkDirectory.Catalog;
import com.cybersicilian.exile_command.net.WorkDirectory.Trade;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;

/** Find a profession, shared skill, workplace or product in the server sheet. */
final class JobFinder {
    private final Map<String, Trade> names = new HashMap<>();
    private Catalog index;
    final TableSearch<Row> find;

    JobFinder(Runnable changed) {
        find = new TableSearch<>(this::text, changed).retainOnBack();
    }

    void bind(Book book, Catalog fresh) {
        var next = fresh != null && fresh.town().equals(book.town()) ? fresh : null;
        if (next == index) return;
        index = next;
        names.clear();
        if (next != null) for (var trade : next.trades()) names.put(trade.id(), trade);
        find.invalidate();
    }

    Trade trade(String id) { return names.get(id); }

    String skill(Row row) {
        var t = names.get(row.trade());
        return t == null ? "" : t.skill();
    }

    private String text(Row row) {
        var t = names.get(row.trade());
        String key = row.trade() + " " + SkillTable.trade(row.trade()).getString();
        if (t == null) return key;
        return String.join(" ", key, t.skill(), SkillTable.skill(t.skill()).getString(), t.room(), t.product(),
                Component.translatableWithFallback("exile_commons.good." + t.product(), t.product()).getString());
    }

    void toggle(String skill) {
        if (skill.isEmpty()) return;
        String label = SkillTable.skill(skill).getString();
        find.replace(find.value().equalsIgnoreCase(label) ? "" : label);
    }

    List<Row> rows(Book book) { return find.rows(book.rows()); }

    Component detail(Row row) {
        var t = names.get(row.trade());
        if (t == null || t.skill().isBlank()) return Component.empty();
        return TownInk.word("trade_detail", SkillTable.skill(t.skill()), SupplyTable.label(t.room()),
                Component.translatableWithFallback("exile_commons.good." + t.product(), t.product()));
    }
}
