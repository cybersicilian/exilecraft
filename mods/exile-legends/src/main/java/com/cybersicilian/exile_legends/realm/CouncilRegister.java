package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.realm.court.Office;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.step.CouncilOptions;
import com.cybersicilian.exile.rules.realm.step.CouncilResults;
import com.cybersicilian.exile.rules.realm.world.PlayerOrder;
import com.cybersicilian.exile.rules.sim.SimService;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * The local record of signed decisions survives closing a world. Core alone persists and delivers the actual
 * outbox. Reopening never resends an order. A season that passed offline is explicitly unverified.
 */
final class CouncilRegister extends SavedData {
    record Mark(int turn, PlayerOrder order, String title, String result) {}
    private final List<Mark> pending = new ArrayList<>();
    private final List<Mark> last = new ArrayList<>();

    private record Desk(HouseId house, Office office) {}
    private final Map<Desk, PersonId> seats = new LinkedHashMap<>();

    Optional<PersonId> holder(HouseId house, Office office) {
        return Optional.ofNullable(seats.get(new Desk(house, office)));
    }

    /** Only the current house can change an office. An appointment never goes to the seasonal outbox. */
    boolean appoint(CouncilFolio.Appointment a) {
        if (a.office() != Office.STEWARD && a.office() != Office.CHANCELLOR) return false;
        if (a.previous().equals(a.next()) || !holder(a.house(), a.office()).equals(a.previous())) return false;
        var key = new Desk(a.house(), a.office());
        a.next().ifPresentOrElse(id -> seats.put(key, id), () -> seats.remove(key));
        setDirty();
        return true;
    }

    private void retain(RealmState state) {
        if (seats.isEmpty()) return;
        var living = new java.util.HashMap<PersonId, HouseId>();
        for (var person : state.people()) if (person.alive()) living.put(person.id(), person.house());
        if (seats.entrySet().removeIf(e -> !e.getKey().house().equals(living.get(e.getValue())))) setDirty();
    }

    static CouncilRegister open(MinecraftServer server, RealmState state) {
        int turn = state.turn();
        CouncilRegister r = server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CouncilRegister::new, CouncilRegister::load, null), "exile_legends_council");
        if (!r.pending.isEmpty() && r.pending.getFirst().turn() != turn) r.resolve(null);
        r.retain(state);
        return r;
    }

    boolean add(int turn, PlayerOrder order, String title) {
        if (pending.stream().anyMatch(m -> m.order().house().equals(order.house())
                && CouncilOptions.conflicts(m.order().kind(), order.kind()))) return false;
        pending.add(new Mark(turn, order, title, ""));
        setDirty();
        return true;
    }

    List<PlayerOrder> all() { return pending.stream().map(Mark::order).toList(); }

    List<PlayerOrder> queued(HouseId h) {
        return pending.stream().map(Mark::order).filter(o -> o.house().equals(h)).toList();
    }

    void read(HouseId h, CouncilFolio b) {
        for (Mark m : pending) if (m.order().house().equals(h)) {
            b.note(CouncilNetwork.Tab.COURT, m.title(), "Queued", "Signed in season " + m.turn()
                    + ". The court checks conditions again when it rules.");
        }
        for (Mark m : last) if (m.order().house().equals(h)) {
            b.note(CouncilNetwork.Tab.COURT, m.title(), m.result(), "Signed in season " + m.turn() + ". "
                    + switch (m.result()) {
                        case "Recorded" -> "The following season records the decision taking effect. A plot can still fail later.";
                        case "No New War" -> "Your house started no war that season. Existing wars and attacks can continue.";
                        case "Unverified" -> "The season passed while this court was away. Check the Realm Ledger for the current position.";
                        default -> "No matching result appeared in the returned season. Conditions may have changed before the court ruled.";
                    });
        }
    }

    void resolve(SimService.Season season) {
        if (season != null && season.after() != null) retain(season.after());
        if (pending.isEmpty()) return;
        var results = season == null || season.after() == null ? null : new CouncilResults(season.after(), season.events());
        last.removeIf(old -> pending.stream().anyMatch(m -> m.order().house().equals(old.order().house())));
        for (Mark m : pending) {
            String state = results == null || m.turn() + 1 != season.turn() ? "Unverified"
                    : !results.recorded(m.order()) ? "No Record"
                    : m.order().kind() == PlayerOrder.Kind.HOLD_PEACE ? "No New War" : "Recorded";
            last.add(new Mark(m.turn(), m.order(), m.title(), state));
        }
        pending.clear();
        setDirty();
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("pending", tags(pending));
        tag.put("last", tags(last));
        var held = new ListTag();
        seats.forEach((desk, person) -> {
            CompoundTag v = new CompoundTag();
            v.putInt("house", desk.house().v());
            v.putString("office", desk.office().name());
            v.putInt("person", person.v());
            held.add(v);
        });
        tag.put("offices", held);
        return tag;
    }

    private static ListTag tags(List<Mark> marks) {
        ListTag list = new ListTag();
        for (Mark m : marks) {
            CompoundTag v = new CompoundTag();
            v.putInt("season", m.turn());
            v.putInt("house", m.order().house().v());
            v.putString("kind", m.order().kind().name());
            v.putInt("target", m.order().target());
            v.putString("title", m.title());
            v.putString("result", m.result());
            list.add(v);
        }
        return list;
    }

    static CouncilRegister load(CompoundTag tag, HolderLookup.Provider registries) {
        var r = new CouncilRegister();
        ListTag held = tag.getList("offices", Tag.TAG_COMPOUND);
        for (int i = 0; i < held.size(); i++) {
            var v = held.getCompound(i);
            try {
                var office = Office.valueOf(v.getString("office"));
                if (office == Office.STEWARD || office == Office.CHANCELLOR)
                    r.seats.put(new Desk(new HouseId(v.getInt("house")), office), new PersonId(v.getInt("person")));
            } catch (IllegalArgumentException ignored) {
                // An office no longer in this pack falls vacant.
            }
        }
        readList(tag.getList("pending", Tag.TAG_COMPOUND), r.pending);
        readList(tag.getList("last", Tag.TAG_COMPOUND), r.last);
        return r;
    }

    private static void readList(ListTag list, List<Mark> out) {
        for (int i = 0; i < list.size(); i++) {
            CompoundTag v = list.getCompound(i);
            try {
                PlayerOrder order = new PlayerOrder(new HouseId(v.getInt("house")),
                        PlayerOrder.Kind.valueOf(v.getString("kind")), v.getInt("target"));
                out.add(new Mark(v.getInt("season"), order, v.getString("title"), v.getString("result")));
            } catch (IllegalArgumentException ignored) {
                // A retired kind is display history only. Never turn it into another order.
            }
        }
    }
}
