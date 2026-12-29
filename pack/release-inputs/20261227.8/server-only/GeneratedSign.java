package com.cybersicilian.exile_wilderness.world;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;

/** Write a waxed sign while its chunk is still being generated. */
public final class GeneratedSign {
    private GeneratedSign() {}

    public static void write(SignBlockEntity sign, SignText text, HolderLookup.Provider registries) {
        if (sign.hasLevel()) {
            sign.setText(text, true);
            sign.setWaxed(true);
            return;
        }
        // Live setters notify the level, which doesn't exist yet for a protochunk's sign.
        CompoundTag data = sign.saveWithoutMetadata(registries);
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        data.put("front_text", SignText.DIRECT_CODEC.encodeStart(ops, text).getOrThrow());
        data.putBoolean("is_waxed", true);
        sign.loadWithComponents(data, registries);
    }
}
