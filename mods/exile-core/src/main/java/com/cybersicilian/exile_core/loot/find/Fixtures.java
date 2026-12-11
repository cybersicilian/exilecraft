package com.cybersicilian.exile_core.loot.find;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/**
 * Fixtures (docs/loot-finds.md): storage furniture a structure placed empty (a cupboard, a drawer, a cabinet) keeps its
 * look, because it is the room's furniture, but it is not the player's: broken, it spills what is in it and never
 * drops itself. The structure rewrite marks it ({@link #mark}) in the block entity's NeoForge data, which survives
 * saving, so the mark holds for the life of the block.
 */
public final class Fixtures {
    private Fixtures() {
    }

    /** The key under the block entity's {@code NeoForgeData}. */
    public static final String KEY = "exile_fixture";

    /** A template block's entity data with the fixture mark added (a copy; {@code nbt} may be null). */
    public static CompoundTag mark(@org.jetbrains.annotations.Nullable CompoundTag nbt) {
        CompoundTag out = nbt == null ? new CompoundTag() : nbt.copy();
        CompoundTag forge = out.getCompound("NeoForgeData");
        forge.putBoolean(KEY, true);
        out.put("NeoForgeData", forge);
        return out;
    }

    /** Whether a template block's entity data already carries the mark. */
    public static boolean marked(@org.jetbrains.annotations.Nullable CompoundTag nbt) {
        return nbt != null && nbt.getCompound("NeoForgeData").getBoolean(KEY);
    }

    /** Whether a block entity is a fixture. */
    public static boolean is(BlockEntity be) {
        return be != null && be.getPersistentData().getBoolean(KEY);
    }

    /** A fixture's drops lose the fixture itself; its contents spill as they always do. */
    static void onDrops(BlockDropsEvent e) {
        if (!is(e.getBlockEntity())) return;
        Item self = e.getState().getBlock().asItem();
        e.getDrops().removeIf(drop -> drop.getItem().is(self));
    }
}
