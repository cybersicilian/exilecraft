package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile_core.vanity.CloakItem;
import com.cybersicilian.exile_core.vanity.Clothes;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityItems;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

/**
 * What a sleeper wears in its vanity places, as the register keeps it for the world and server lists' cards (#1969):
 * per place the item's id and the colours it is drawn in (cloth dye, second dye, a leather dye, a cloak's cut). The
 * title screen has the built-in item registry but not a world's, so whole stacks would not read back; a cloak's banner
 * design (a world registry's) is left out and the card shows the plain cloth.
 */
public final class SleeperClothes {
    private static final String ITEM = "item", COLOUR = "colour", SECOND = "second", DYED = "dyed", CUT = "cut";

    private SleeperClothes() {}

    /** The places the player shows clothes in (hidden rows show nothing), by place id. Empty when nothing is worn. */
    public static CompoundTag of(Player p) {
        VanityItems worn = p.getData(Vanity.ITEMS.get());
        CompoundTag out = new CompoundTag();
        for (Place place : Place.values()) {
            ItemStack s = worn.get(place);
            if (s.isEmpty() || worn.hidden(place)) continue;
            CompoundTag t = new CompoundTag();
            t.putString(ITEM, BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
            DyeColor colour = s.get(DataComponents.BASE_COLOR), second = s.get(Clothes.SECOND_COLOUR.get());
            if (colour != null) t.putString(COLOUR, colour.getSerializedName());
            if (second != null) t.putString(SECOND, second.getSerializedName());
            DyedItemColor dyed = s.get(DataComponents.DYED_COLOR);
            if (dyed != null) t.putInt(DYED, dyed.rgb());
            if (s.has(CloakItem.CUT.get())) t.putString(CUT, CloakItem.cut(s).getSerializedName());
            out.put(Wardrobe.id(place), t);
        }
        return out;
    }

    /** The stacks a register line's clothes come to, by place; an item this game no longer has is left out. */
    public static Map<Place, ItemStack> stacks(CompoundTag clothes) {
        Map<Place, ItemStack> out = new EnumMap<>(Place.class);
        for (Place place : Place.values()) {
            if (!clothes.contains(Wardrobe.id(place), Tag.TAG_COMPOUND)) continue;
            CompoundTag t = clothes.getCompound(Wardrobe.id(place));
            ResourceLocation id = ResourceLocation.tryParse(t.getString(ITEM));
            if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) continue;
            ItemStack s = new ItemStack(BuiltInRegistries.ITEM.get(id));
            DyeColor colour = DyeColor.byName(t.getString(COLOUR), null), second = DyeColor.byName(t.getString(SECOND), null);
            if (colour != null) s.set(DataComponents.BASE_COLOR, colour);
            if (second != null) s.set(Clothes.SECOND_COLOUR.get(), second);
            if (t.contains(DYED, Tag.TAG_INT)) s.set(DataComponents.DYED_COLOR, new DyedItemColor(t.getInt(DYED), true));
            Arrays.stream(CloakItem.Cut.values()).filter(c -> c.getSerializedName().equals(t.getString(CUT))).findFirst()
                    .ifPresent(c -> s.set(CloakItem.CUT.get(), c));
            out.put(place, s);
        }
        return out;
    }
}
