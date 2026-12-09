package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * The pegs a district's row offers (#2466, docs/plans/districts.md § 4): a woodlot keeps one species (any sapling),
 * a field one crop (any plantable seed), a pit digs to one of {@link Mining#DEPTHS}; "" is each kind's default (any
 * species, the field's commonest crop, 6 deep). Read on both sides: the client steps through them, the server checks.
 */
public final class DistrictPegs {
    private DistrictPegs() {}

    /** Every value the kind's peg can take, its default ("") first; just the default for a kind with no peg. */
    public static List<String> options(DistrictKind kind) {
        List<String> out = new ArrayList<>(List.of(""));
        switch (kind) {
            case WOODLOT -> items(ItemTags.SAPLINGS, out);
            case FIELD -> items(ItemTags.VILLAGER_PLANTABLE_SEEDS, out);
            case MINE -> {
                for (int d : Mining.DEPTHS) if (d != Mining.DEPTH) out.add(Integer.toString(d));
            }
            default -> { }
        }
        return out;
    }

    public static boolean fits(DistrictKind kind, String value) {
        return options(kind).contains(value);
    }

    private static void items(TagKey<Item> tag, List<String> out) {
        for (Holder<Item> h : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) out.add(BuiltInRegistries.ITEM.getKey(h.value()).toString());
    }
}
