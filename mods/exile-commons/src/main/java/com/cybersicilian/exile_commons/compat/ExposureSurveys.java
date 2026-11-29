package com.cybersicilian.exile_commons.compat;

import com.cybersicilian.exile_commons.commission.Commissions;
import com.cybersicilian.exile_commons.commission.Survey;
import io.github.mortuusars.exposure.Exposure;
import io.github.mortuusars.exposure.neoforge.api.event.ModifyFrameExtraDataEvent;
import io.github.mortuusars.exposure.world.camera.frame.Frame;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Exposure's side of survey photos (#459). When a frame is taken, the room the photographer stands in is scanned and
 * stamped into the frame's extra data; Exposure carries that through developing, printing, copying and ageing. A
 * photograph handed to a builder is read back from its frame. Loaded only when Exposure is.
 */
public final class ExposureSurveys {
    static final String KEY = "exile_commons:survey";

    private ExposureSurveys() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ExposureSurveys::stamp);
        Commissions.setPhotoReader(ExposureSurveys::read);
    }

    private static void stamp(ModifyFrameExtraDataEvent e) {
        Entity holder = e.getCameraHolderEntity();
        if (holder == null || holder.level().isClientSide()) return;
        Survey.of(holder.level(), holder.blockPosition()).ifPresent(s -> e.getData().put(KEY, s.save()));
    }

    static Optional<Survey> read(ItemStack stack) {
        Frame frame = stack.get(Exposure.DataComponents.PHOTOGRAPH_FRAME);
        if (frame == null || !frame.extraData().contains(KEY, Tag.TAG_COMPOUND)) return Optional.empty();
        CompoundTag tag = frame.extraData().getCompound(KEY);
        return Survey.load(tag);
    }
}
