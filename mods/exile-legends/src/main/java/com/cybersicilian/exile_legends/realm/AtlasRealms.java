package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.calc.Arms;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;

/** One public profile per independent title in this save. Wars belong to houses, vassals to titles. */
final class AtlasRealms {
    private final Index ix;
    private final RealmPages.Names names;
    private final Map<HoldingId, Integer> positions = new HashMap<>();
    private final List<Holding> roots = new ArrayList<>();
    private final Map<LandId, Integer> visible = new HashMap<>();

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
                roots.add(holding);
                return roots.size() - 1;
            }));
        });
    }

    void locate(LandId land, int position) {
        visible.put(land, position);
    }

    // Defer relationships until all surveyed areas, including other realms, have positions.
    ListTag profiles() {
        ListTag result = new ListTag();
        for (Holding top : roots) result.add(profile(top, ix.houseOf(top).map(ix::house).orElseThrow()));
        return result;
    }

    private int[] areas(List<Holding> titles, boolean direct) {
        return titles.stream().flatMap(h -> (direct ? h.lands() : ix.lands(h)).stream())
                .filter(visible::containsKey).mapToInt(visible::get).distinct().sorted().toArray();
    }

    private ListTag labels(List<HouseId> houses) {
        ListTag result = new ListTag();
        for (HouseId h : houses) result.add(StringTag.valueOf(houseName(h)));
        return result;
    }

    // A rebel's lands may also lie inside the liege's realm. Follow the closest participant.
    private void sides(CompoundTag conflict, War war) {
        Set<HouseId> attack = new HashSet<>(war.alliesA()), defence = new HashSet<>(war.alliesD());
        attack.add(war.attacker());
        defence.add(war.defender());
        List<Integer> red = new ArrayList<>(), blue = new ArrayList<>();
        visible.forEach((land, position) -> {
            Holding h = ix.barony(land).orElse(null);
            while (h != null) {
                HouseId house = ix.houseOf(h).orElse(null);
                if (attack.contains(house)) { red.add(position); break; }
                if (defence.contains(house)) { blue.add(position); break; }
                h = h.liege().map(ix::holding).orElse(null);
            }
        });
        conflict.putIntArray("attack", red);
        conflict.putIntArray("defence", blue);
        conflict.put("alliesA", labels(war.alliesA()));
        conflict.put("alliesD", labels(war.alliesD()));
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
        List<Holding> personal = ix.heldBy(top.holder().orElseThrow());
        List<Holding> family = ix.members(house.id()).stream().flatMap(p -> ix.heldBy(p.id()).stream()).toList();
        out.putIntArray("personal", areas(personal, true));
        out.putIntArray("governed", areas(personal, false));
        out.putIntArray("family", areas(family, false));
        out.putInt("titles", personal.size());
        out.putInt("houseTitles", family.size());
        out.putInt("realms", ix.realms(house.id()).size());
        out.putInt("titledMembers", (int) family.stream().map(Holding::holder).distinct().count());
        ListTag vassals = new ListTag();
        for (Holding v : ix.vassals(top)) {
            if (v.holder().isEmpty() || v.holder().equals(top.holder())) continue;
            CompoundTag sworn = new CompoundTag();
            sworn.putString("title", title(names.holding(v)));
            sworn.putString("house", ix.houseOf(v).map(this::houseName).orElse("Unknown"));
            ruler(sworn, v);
            sworn.putIntArray("lands", areas(List.of(v), false));
            sworn.putInt("regions", ix.lands(v).size());
            sworn.putInt("legitimacy", v.legitimacy());
            sworn.putInt("subtitles", ix.vassals(v).size());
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
            sides(conflict, war);
            conflict.putIntArray("objective", goal == null ? new int[0] : areas(List.of(goal), false));
            conflict.putInt("score", war.score());
            conflict.putInt("seasons", Math.max(0, ix.turn() - war.startTurn()));
            wars.add(conflict);
        }
        out.put("wars", wars);
        return out;
    }
}
