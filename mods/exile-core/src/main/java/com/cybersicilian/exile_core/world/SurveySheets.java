package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.survey.MapSheets;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * Two sheets of one square merged at the survey desk (#2973, from #520): a filled map in the cartography menu's second
 * slot, beside another of the same centre, scale and dimension, gives one map whose pixels are the finer of each
 * ({@link MapSheets#merge}). The result shown is the first sheet marked with the second's id; taking it makes a new map,
 * as locking or widening one does, so neither sheet (nor a copy of it in an atlas) is changed. {@code SurveyDeskMixin}
 * lets the second slot take a filled map and offers the merge; {@code SurveySheetMergeMixin} makes it on taking.
 */
public final class SurveySheets {
    /** The result's mark: the id of the sheet merged into the first. */
    static final String MERGE_WITH = "exile_merge_with";
    /** The outline drawer's ink colour (Exile Wilderness's {@code MapInking}: parchment-coloured land). */
    static final int OUTLINE = MapColor.SAND.id;
    static final int WATER = MapColor.WATER.id;

    private SurveySheets() {
    }

    /** The second slot: vanilla's paper, empty map or glass pane, or a second filled sheet to merge. */
    public static Slot secondSlot(Slot vanilla) {
        Slot slot = new Slot(vanilla.container, vanilla.getContainerSlot(), vanilla.x, vanilla.y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.FILLED_MAP) || vanilla.mayPlace(stack);
            }
        };
        slot.index = vanilla.index;
        return slot;
    }

    /**
     * The result for two sheets: the first, marked to merge the second, or empty when they are not two different sheets
     * of one square (same centre, scale and dimension).
     */
    public static ItemStack offer(Level level, ItemStack first, ItemStack second) {
        MapId other = second.get(DataComponents.MAP_ID);
        MapItemSavedData a = MapItem.getSavedData(first, level), b = MapItem.getSavedData(second, level);
        if (a == null || b == null || other == null || other.equals(first.get(DataComponents.MAP_ID))
                || a.centerX != b.centerX || a.centerZ != b.centerZ || a.scale != b.scale || !a.dimension.equals(b.dimension)) {
            return ItemStack.EMPTY;
        }
        ItemStack out = first.copyWithCount(1);
        CustomData.update(DataComponents.CUSTOM_DATA, out, tag -> tag.putInt(MERGE_WITH, other.id()));
        return out;
    }

    /**
     * On taking a marked result (server only): the merged sheet goes down under a new map id, a copy of the first with
     * the finer pixel of each; the mark is removed. Returns whether the stack was a marked one.
     */
    public static boolean make(ItemStack stack, Level level) {
        CustomData mark = stack.get(DataComponents.CUSTOM_DATA);
        if (mark == null || !mark.contains(MERGE_WITH)) return false;
        int with = mark.copyTag().getInt(MERGE_WITH);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(MERGE_WITH));
        if (!(level instanceof ServerLevel server)) return true;
        MapItemSavedData a = MapItem.getSavedData(stack, server), b = server.getMapData(new MapId(with));
        if (a == null || b == null) return true;
        // A full copy of the first sheet (its tracking, banners and marks) through its own save, then the merged pixels.
        MapItemSavedData merged = MapItemSavedData.load(a.save(new CompoundTag(), server.registryAccess()), server.registryAccess());
        merged.colors = MapSheets.merge(a.colors, b.colors, OUTLINE, WATER);
        merged.setDirty();
        MapId id = server.getFreeMapId();
        server.setMapData(id, merged);
        stack.set(DataComponents.MAP_ID, id);
        return true;
    }
}
