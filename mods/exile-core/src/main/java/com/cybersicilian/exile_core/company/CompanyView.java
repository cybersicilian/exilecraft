package com.cybersicilian.exile_core.company;

import com.cybersicilian.exile.rules.company.Company;
import com.cybersicilian.exile.rules.company.Company.Kind;
import com.cybersicilian.exile.rules.company.Company.Rank;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

/**
 * What a player's client knows of its companies (the Ledger's Company page, the reach gesture): its own character,
 * its party and house as rolls, and the rubber band as it stands for it. Sent whole on every change ({@link CompanyNet.View}).
 */
public record CompanyView(@Nullable UUID self, @Nullable Roll party, @Nullable Roll house, int ceiling, long cached) {
    public static final CompanyView NONE = new CompanyView(null, null, null, 0, 0);

    /** A member as the roll shows it. */
    public record Row(UUID character, String name, int level, Rank rank, boolean awake) {}

    /** A company as its members see it: its rows highest rank first, and the viewer's own rank. */
    public record Roll(UUID id, Kind kind, String name, Optional<Company.Banner> banner, List<Row> rows, Rank mine,
                       Company.Succession law, @Nullable UUID heir) {
        public boolean leads() { return mine == Rank.LEADER; }

        /** Officers and the leader may bring people into a house; anyone in a party may. */
        public boolean invites() { return kind == Kind.PARTY || mine != Rank.MEMBER; }
    }

    public Optional<Roll> of(Kind kind) { return Optional.ofNullable(kind == Kind.PARTY ? party : house); }

    public CompoundTag write() {
        CompoundTag t = new CompoundTag();
        if (self != null) t.putUUID("self", self);
        if (party != null) t.put("party", roll(party));
        if (house != null) t.put("house", roll(house));
        t.putInt("ceiling", ceiling);
        t.putLong("cached", cached);
        return t;
    }

    public static CompanyView read(CompoundTag t) {
        return new CompanyView(t.hasUUID("self") ? t.getUUID("self") : null, t.contains("party") ? roll(t.getCompound("party")) : null,
                t.contains("house") ? roll(t.getCompound("house")) : null, t.getInt("ceiling"), t.getLong("cached"));
    }

    private static CompoundTag roll(Roll r) {
        CompoundTag t = new CompoundTag();
        t.putUUID("id", r.id());
        t.putString("kind", r.kind().name());
        t.putString("name", r.name());
        r.banner().ifPresent(b -> t.put("banner", CompanyRegister.banner(b)));
        t.putString("mine", r.mine().name());
        t.putString("law", r.law().name());
        if (r.heir() != null) t.putUUID("heir", r.heir());
        ListTag rows = new ListTag();
        for (Row row : r.rows()) {
            CompoundTag x = new CompoundTag();
            x.putUUID("character", row.character());
            x.putString("name", row.name());
            x.putInt("level", row.level());
            x.putString("rank", row.rank().name());
            x.putBoolean("awake", row.awake());
            rows.add(x);
        }
        t.put("rows", rows);
        return t;
    }

    private static Roll roll(CompoundTag t) {
        List<Row> rows = new ArrayList<>();
        for (Tag x : t.getList("rows", Tag.TAG_COMPOUND)) {
            CompoundTag r = (CompoundTag) x;
            rows.add(new Row(r.getUUID("character"), r.getString("name"), r.getInt("level"), rank(r.getString("rank")),
                    r.getBoolean("awake")));
        }
        Kind kind = "HOUSE".equals(t.getString("kind")) ? Kind.HOUSE : Kind.PARTY;
        return new Roll(t.getUUID("id"), kind, t.getString("name"),
                t.contains("banner") ? Optional.of(CompanyRegister.banner(t.getCompound("banner"))) : Optional.empty(),
                rows, rank(t.getString("mine")), law(t.getString("law")), t.hasUUID("heir") ? t.getUUID("heir") : null);
    }

    private static Company.Succession law(String name) {
        for (Company.Succession s : Company.Succession.values()) if (s.name().equals(name)) return s;
        return Company.Succession.LEADER;
    }

    private static Rank rank(String name) {
        for (Rank r : Rank.values()) if (r.name().equals(name)) return r;
        return Rank.MEMBER;
    }
}
