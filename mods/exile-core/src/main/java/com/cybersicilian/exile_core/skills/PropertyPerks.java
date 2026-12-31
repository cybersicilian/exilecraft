package com.cybersicilian.exile_core.skills;

import static com.cybersicilian.exile_core.skills.OddJobsWaveNinePerks.*;
import static com.cybersicilian.exile_core.skills.PerkAction.add;

import com.cybersicilian.exile.rules.HouseScan;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile_core.house.BedBuilders;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.entity.SignBlockEntity;

/** The picker supplies an authenticated character, the block or resident in sight and the learned verb.
 * Commons supplies the town and its real occupants. The inventory also works outside towns. */
public final class PropertyPerks {
    private static final String INVENTORY = "property.inventory";
    private static final String LIST = "walked_house";

    public enum Action { SHOW, WAIVE, MOVE, BOARD }

    public interface Residents {
        boolean act(ServerPlayer p, Mob target, Action action, boolean execute);
        boolean chest(ServerPlayer p, BlockPos at, boolean stop, boolean execute);
        boolean vacancy(ServerLevel level, UUID builder, BlockPos sign, BlockPos inside, boolean visit);
    }

    private static volatile Residents residents;

    private PropertyPerks() {}

    public static void install(Residents service) { residents = service; }

    static void actions() {
        add("property.to_let", "a placed sign by the door or a chest at Property 45",
                "Invite newcomers from inside. At a chest, mark it for one garnet bead per eligible tenant each week, or collect into the Ledger. Crouch to stop.",
                c -> rent(c, false) || vacant(c), c -> c.l.getBlockEntity(c.b) instanceof SignBlockEntity ? advertise(c) : rent(c, true));
        add(INVENTORY, "your house", "Record the furnishings in every room in your Ledger.",
                c -> inventory(c, false), c -> inventory(c, true));
        add(SHOW_ROUND, "a prospective tenant", "Walk together into your vacant bedroom to hear what they think. Choose again to end the tour.",
                c -> act(c, Action.SHOW, false), c -> act(c, Action.SHOW, true));
        add(RENT_HOLIDAY, "your tenant with a marked rent chest", "Forgive the next seven days of rent.",
                c -> act(c, Action.WAIVE, false), c -> act(c, Action.WAIVE, true));
        add(NOTICE, "your tenant", "Move this tenant to a suitable vacant bedroom in another house in town.",
                c -> act(c, Action.MOVE, false), c -> act(c, Action.MOVE, true));
        add(BOARDING_HOUSE, "four separate bedrooms you built", "Welcome four local tenants and introduce them to one another.",
                c -> act(c, Action.BOARD, false), c -> act(c, Action.BOARD, true));
        LedgerNotes.source(PropertyPerks::notes);
    }

    private static boolean act(PerkAction c, Action action, boolean execute) {
        return residents != null && (action == Action.BOARD || c.mob != null)
                && residents.act(c.p, c.mob, action, execute);
    }

    private static boolean rent(PerkAction c, boolean execute) {
        return residents != null && c.block && c.l.getBlockEntity(c.b) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity
                && c.edit() && residents.chest(c.p, c.b, c.crouched, execute);
    }

    private static boolean vacant(PerkAction c) {
        return residents != null && c.edit() && c.l.getBlockEntity(c.b) instanceof SignBlockEntity sign
                && !sign.isWaxed() && !FieldMarks.get(c.l).sites.containsKey(c.b.asLong())
                && residents.vacancy(c.l, com.cybersicilian.exile_core.character.Characters.id(c.p), c.b, c.p.blockPosition(), false);
    }

    private static boolean advertise(PerkAction c) {
        if (!FieldMarks.place(c, "vacant", 0, 24_000)) return false;
        var t = FieldMarks.get(c.l).sites.get(c.b.asLong());
        t.putLong("inside", c.p.blockPosition().asLong());
        c.p.displayClientMessage(Component.translatable("exile_core.property.open"), true);
        return true;
    }

    static boolean inspect(ServerLevel level, BlockPos sign, CompoundTag t) {
        if (residents == null || !t.contains("inside") || !t.hasUUID("owner")) return false;
        if (t.getLong("visit") > level.getGameTime()) return true;
        t.putLong("visit", level.getGameTime() + 400);
        BlockPos inside = BlockPos.of(t.getLong("inside"));
        return !LoadedBlockGrid.ready(level, inside) || residents.vacancy(level, t.getUUID("owner"), sign, inside, true);
    }

    public static HouseScan.House scan(ServerLevel level, BlockPos inside) {
        return HouseScan.scan(new LoadedBlockGrid(level), new Pos(inside.getX(), inside.getY(), inside.getZ()),
                RoomScan.DEFAULT_MAX_VOLUME);
    }

    private static boolean inventory(PerkAction c, boolean execute) {
        var house = scan(c.l, c.p.blockPosition());
        if (!house.valid()) return false;
        if (!Houses.inHome(c.p, c.p.blockPosition())) {
            var owner = com.cybersicilian.exile_core.character.Characters.id(c.p);
            boolean built = false;
            for (var room : house.rooms()) for (var piece : room.furniture()) {
                if (!"bed".equals(piece.spec().category())) continue;
                var at = piece.pos();
                var bed = new BlockPos(at.x(), at.y(), at.z());
                if (Houses.isHomeBed(c.l, bed) || BedBuilders.builder(c.l, bed).filter(owner::equals).isEmpty()) return false;
                built = true;
            }
            if (!built) return false;
        }
        if (!execute) return true;
        CompoundTag list = new CompoundTag();
        count(house).forEach(list::putInt);
        if (list.isEmpty()) return false;
        c.data.put(LIST, list);
        c.p.displayClientMessage(Component.translatable("exile_core.property.listed"), true);
        return true;
    }

    /** The room scanner already excludes the other half of multi-block furniture. Shared walls count once. */
    static Map<String, Integer> count(HouseScan.House house) {
        var counts = new TreeMap<String, Integer>();
        var seen = new HashSet<RoomScan.Placed>();
        for (var room : house.rooms()) for (var piece : room.furniture()) {
            if (seen.add(piece)) counts.merge(piece.spec().id(), 1, Integer::sum);
        }
        return counts;
    }

    private static Component name(String id) {
        var key = ResourceLocation.tryParse(id);
        if (key != null && BuiltInRegistries.BLOCK.containsKey(key)) return BuiltInRegistries.BLOCK.get(key).getName();
        if (key != null && BuiltInRegistries.ITEM.containsKey(key)) return BuiltInRegistries.ITEM.get(key).getDescription();
        String label = id.substring(id.indexOf(':') + 1).replace('_', ' ').replace('/', ' ');
        return Component.literal(label.isEmpty() ? id : Character.toUpperCase(label.charAt(0)) + label.substring(1));
    }

    /** Retain the last inspection per character. Never drop the end of the list at the diary history limit. */
    static List<LedgerNotes.Note> notes(ServerPlayer p) {
        var list = PerkAction.state(p).getCompound(LIST);
        var notes = new ArrayList<LedgerNotes.Note>();
        for (String key : new java.util.TreeSet<>(list.getAllKeys())) {
            notes.add(new LedgerNotes.Note("exile_core.property.furniture", LedgerNotes.UNDATED,
                    List.of(name(key), Component.literal(String.valueOf(list.getInt(key))))));
        }
        return notes;
    }
}
