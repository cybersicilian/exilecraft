package com.cybersicilian.exile_core.company;

import com.cybersicilian.exile.rules.company.Companies;
import com.cybersicilian.exile.rules.company.Company;
import com.cybersicilian.exile.rules.company.Company.Banner;
import com.cybersicilian.exile.rules.company.Company.Kind;
import com.cybersicilian.exile.rules.company.Company.Member;
import com.cybersicilian.exile.rules.company.Company.Rank;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Every party and house in the world ({@link Companies}, docs/companies.md), saved with it. Offers are not saved: a
 * minute's wait does not outlast a restart.
 */
public final class CompanyRegister extends SavedData {
    public static final String NAME = "exile_core_companies";

    private final Companies companies = new Companies();

    public static CompanyRegister get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CompanyRegister::new, CompanyRegister::load, null), NAME);
    }

    /** The companies; call {@link #setDirty()} after a change. */
    public Companies all() { return companies; }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Company c : companies.all()) list.add(write(c));
        tag.put("companies", list);
        return tag;
    }

    private static CompanyRegister load(CompoundTag tag, HolderLookup.Provider registries) {
        CompanyRegister reg = new CompanyRegister();
        for (Tag t : tag.getList("companies", Tag.TAG_COMPOUND)) reg.companies.restore(read((CompoundTag) t));
        return reg;
    }

    static CompoundTag write(Company c) {
        CompoundTag t = new CompoundTag();
        t.putUUID("id", c.id());
        t.putString("kind", c.kind().name());
        t.putString("name", c.name());
        c.banner().ifPresent(b -> t.put("banner", banner(b)));
        ListTag members = new ListTag();
        for (Member m : c.members()) {
            CompoundTag mt = new CompoundTag();
            mt.putUUID("character", m.character());
            mt.putUUID("account", m.account());
            mt.putString("name", m.name());
            mt.putInt("level", m.level());
            mt.putString("rank", m.rank().name());
            mt.putLong("joined", m.joined());
            members.add(mt);
        }
        t.put("members", members);
        ListTag earned = new ListTag();
        for (String e : c.earned()) earned.add(StringTag.valueOf(e));
        if (!earned.isEmpty()) t.put("earned", earned);
        if (c.succession() != Company.Succession.LEADER) t.putString("law", c.succession().name());
        c.heir().ifPresent(h -> t.putUUID("heir", h));
        return t;
    }

    static Company read(CompoundTag t) {
        Kind kind = enumOr(Kind.class, t.getString("kind"), Kind.PARTY);
        Company c = new Company(t.getUUID("id"), kind, t.getString("name"),
                t.contains("banner", Tag.TAG_COMPOUND) ? banner(t.getCompound("banner")) : null);
        for (Tag x : t.getList("members", Tag.TAG_COMPOUND)) {
            CompoundTag m = (CompoundTag) x;
            c.restore(new Member(m.getUUID("character"), m.getUUID("account"), m.getString("name"), m.getInt("level"),
                    enumOr(Rank.class, m.getString("rank"), Rank.MEMBER), m.getLong("joined")));
        }
        for (Tag x : t.getList("earned", Tag.TAG_STRING)) c.restoreEarned(x.getAsString());
        c.restoreSuccession(enumOr(Company.Succession.class, t.getString("law"), Company.Succession.LEADER),
                t.hasUUID("heir") ? t.getUUID("heir") : null);
        return c;
    }

    public static CompoundTag banner(Banner b) {
        CompoundTag t = new CompoundTag();
        t.putString("base", b.base());
        ListTag layers = new ListTag();
        for (Banner.Layer l : b.layers()) {
            CompoundTag lt = new CompoundTag();
            lt.putString("pattern", l.pattern());
            lt.putString("dye", l.dye());
            layers.add(lt);
        }
        t.put("layers", layers);
        return t;
    }

    public static Banner banner(CompoundTag t) {
        List<Banner.Layer> layers = new ArrayList<>();
        for (Tag x : t.getList("layers", Tag.TAG_COMPOUND)) {
            CompoundTag l = (CompoundTag) x;
            layers.add(new Banner.Layer(l.getString("pattern"), l.getString("dye")));
        }
        return new Banner(t.getString("base"), layers);
    }

    private static <E extends Enum<E>> E enumOr(Class<E> type, String name, E otherwise) {
        try {
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException unknown) {
            return otherwise;
        }
    }
}
