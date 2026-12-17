package com.cybersicilian.exile_commons.town;

import com.cybersicilian.exile.rules.district.Cells;
import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;

/**
 * A town's district book in its save (docs/plans/districts.md § 3, #2442): the districts painted from the Command
 * Post, kept with the town in {@code SettlementData} because Commons' migration, market and shops read them. Command
 * paints and works them; this only saves and loads.
 */
public final class TownDistricts {
    private TownDistricts() {}

    public static ListTag save(Districts book) {
        ListTag out = new ListTag();
        for (Districts.District d : book.all()) {
            CompoundTag t = new CompoundTag();
            t.putInt("id", d.id);
            t.putString("kind", d.kind.id());
            t.putString("name", d.name());
            if (d.width() > 0) t.putInt("width", d.width());
            t.put("cells", new LongArrayTag(d.cells.pack()));
            if (d.packedLine().length > 0) t.putIntArray("line", d.packedLine());   // a road's drawn line (D4, #2446)
            if (d.plan().length > 0) t.putIntArray("plan", d.plan());                // and the heights it is laid at
            if (!d.peg().isEmpty()) t.putString("peg", d.peg());                     // its row's peg (#2466)
            out.add(t);
        }
        return out;
    }

    /** Loads {@code list} into {@code book}; a district of a kind no longer known is dropped. */
    public static void load(ListTag list, Districts book) {
        for (Tag raw : list) {
            CompoundTag t = (CompoundTag) raw;
            DistrictKind.of(t.getString("kind")).ifPresent(kind -> {
                Districts.District d = book.restore(t.getInt("id"), kind, t.getString("name"),
                        Cells.unpack(t.getLongArray("cells")), t.getInt("width"), t.getIntArray("line"));
                d.plan(t.getIntArray("plan"));
                book.peg(d.id, t.getString("peg"));
            });
        }
    }
}
