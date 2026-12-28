package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.calc.Arms;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.War;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** One public profile per independent title in this save. Wars belong to houses, vassals to titles. */
final class AtlasRealms {
    private final Index ix;
    private final RealmPages.Names names;
    private final Map<HoldingId, Integer> positions = new HashMap<>();
    final ListTag profiles = new ListTag();

    AtlasRealms(Index ix, RealmPages.Names names) {
        this.ix = ix;
        this.names = names;
    }

    // The survey appends a private lattice key to disambiguate repeated land names.
    static String title(String name) {
        int suffix = name.indexOf(" (");
        return suffix < 0 ? name : name.substring(0, suffix);
    }

    void describe(CompoundTag area, Holding holding) {
        ix.houseOf(holding).ifPresent(id -> {
            House house = ix.house(id);
            if (house == null) return;
            Arms arms = Arms.of(house.bannerSeed());
            area.putString("realm", title(names.holding(holding)));
            area.putString("house", houseName(id));
            area.putInt("arms", arms.field() | (arms.charge() << 4) | (arms.division().ordinal() << 8));
            area.putInt("profile", positions.computeIfAbsent(holding.id(), key -> {
                profiles.add(profile(holding, house));
                return profiles.size() - 1;
            }));
        });
    }

    private String houseName(HouseId id) {
        House house = ix.house(id);
        return house != null && house.player() ? "Player house" : names.house(id);
    }

    private void ruler(CompoundTag out, Holding title) {
        Person p = title.holder().map(ix::person).orElse(null);
        if (p == null) {
            out.putString("ruler", "Vacant");
        } else if (ix.seated(p.id()) || ix.house(p.house()).player()) {
            out.putString("ruler", "Player ruler");
        } else {
            out.putString("ruler", p.given().isEmpty() ? "Unknown" : names.person(p.id()));
            out.putInt("age", p.age(ix.turn()) / 4);
        }
    }

    private CompoundTag profile(Holding top, House house) {
        CompoundTag out = new CompoundTag();
        ruler(out, top);
        out.putInt("regions", ix.lands(top).size());
        out.putInt("legitimacy", top.legitimacy());
        out.putInt("founded", Math.floorDiv(house.foundedTurn(), 4));
        out.putInt("members", (int) ix.members(house.id()).stream().filter(Person::alive).count());
        ListTag vassals = new ListTag();
        for (Holding v : ix.vassals(top)) {
            if (v.holder().isEmpty() || v.holder().equals(top.holder())) continue;
            CompoundTag sworn = new CompoundTag();
            sworn.putString("title", title(names.holding(v)));
            sworn.putString("house", ix.houseOf(v).map(this::houseName).orElse("Unknown"));
            ruler(sworn, v);
            vassals.add(sworn);
        }
        out.put("vassals", vassals);
        ListTag wars = new ListTag();
        for (War war : ix.s.wars()) {
            if (!war.involves(house.id())) continue;
            CompoundTag conflict = new CompoundTag();
            conflict.putString("attacker", houseName(war.attacker()));
            conflict.putString("defender", houseName(war.defender()));
            conflict.putString("role", war.attacker().equals(house.id()) ? "Attack"
                    : war.defender().equals(house.id()) ? "Defence"
                    : war.alliesA().contains(house.id()) ? "Attack ally" : "Defence ally");
            conflict.putString("cause", war.casus().name());
            Holding goal = ix.holding(war.goal());
            if (goal != null) conflict.putString("goal", title(names.holding(goal)));
            conflict.putInt("score", war.score());
            conflict.putInt("seasons", Math.max(0, ix.turn() - war.startTurn()));
            wars.add(conflict);
        }
        out.put("wars", wars);
        return out;
    }
}
