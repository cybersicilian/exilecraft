package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.work.Worker;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** Wet slip seals air between the two halves. Drying or wedging both halves vents the seam. */
public final class ClaySeams {
    private static final String WEDGED = "exile_wedged", DRY = "exile_seam_dry";
    private static final int DRY_TICKS = 600;
    private ClaySeams() {}

    private static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
    }

    public static void wedge(ItemStack piece) {
        CustomData.update(DataComponents.CUSTOM_DATA,piece,tag -> {
            tag.remove(DRY);
            tag.putBoolean(WEDGED,true);
        });
    }

    public static boolean join(ItemStack piece, ItemStack first, ItemStack second, long now) {
        if (data(first).getBoolean(WEDGED) && data(second).getBoolean(WEDGED)) {
            wedge(piece);
            return true;
        }
        CustomData.update(DataComponents.CUSTOM_DATA,piece,t -> t.putLong(DRY,now+DRY_TICKS));
        return false;
    }

    static boolean trapped(boolean wedged, long dry, long now) {
        return !wedged && dry > now;
    }

    private static boolean wet(ItemStack piece,long now) {
        if (!piece.has(DataComponents.CUSTOM_DATA)) return false;
        var tag=data(piece);
        return trapped(tag.getBoolean(WEDGED),tag.getLong(DRY),now);
    }

    /** A worker waits. A player can deliberately fire early, losing only wet joins. */
    static boolean light(Level level, BlockPos pos, List<ItemStack> load, Worker who) {
        if (level==null) return false;
        long now=level.getGameTime();
        if (load.stream().noneMatch(piece -> wet(piece,now))) return true;
        if (who.asPlayer().isEmpty() || !who.bulk()) {
            who.cue(p -> p.displayClientMessage(Component.translatable("exile_core.pottery.wet_join"),true));
            return false;
        }
        for (int i=0;i<load.size();i++) {
            ItemStack piece=load.get(i);
            if (wet(piece,now)) load.set(i,new ItemStack(Items.BRICK,piece.getCount()));
        }
        level.playSound(null,pos,SoundEvents.DECORATED_POT_BREAK,SoundSource.BLOCKS,1,1);
        return true;
    }
}
