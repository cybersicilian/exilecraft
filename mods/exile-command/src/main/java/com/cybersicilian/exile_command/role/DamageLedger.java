package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile_command.compat.CommonsRoles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.fml.ModList;

/**
 * The blocks mobs, explosions and fire took out of a town, so menders can put them back: position, the state that stood
 * there and when it went. Players' own breaking is never recorded, and a player placing a block on a recorded spot
 * clears it. Not recorded: blocks with block entities (their contents are gone), air and fluids, and
 * {@code #exile_command:not_mended} (leaves, crops, plants, snow, fire). One per dimension, capped, oldest dropped.
 * Menders fill these before anything planned ({@link PlanBook}).
 */
public final class DamageLedger extends GapBook {
    private static final String NAME = "exile_command_damage";
    public static final int CAP = 4096;
    public static final TagKey<Block> NOT_MENDED = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_command", "not_mended"));

    private DamageLedger() {
        super(CAP);
    }

    public static DamageLedger get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(DamageLedger::new, DamageLedger::load, null), NAME);
    }

    /** Whether Burnt is in the pack: its fire leaves wreckage of its own blocks in a gap (#3068). */
    public static final boolean BURNT = ModList.get().isLoaded("burnt");

    /** One of Burnt's blocks (a burn stage, its fire, char, a collapsed log): what its fire leaves where a block stood. */
    public static boolean burnt(BlockState s) {
        return BURNT && "burnt".equals(s.getBlock().builtInRegistryHolder().key().location().getNamespace());
    }

    /** Burnt's fire still at work there (smoldering, blazing, embers, flames): a mender waits for it to go out. */
    public static boolean stillBurning(BlockState s) {
        if (!burnt(s)) return false;
        String path = s.getBlock().builtInRegistryHolder().key().location().getPath();
        return path.startsWith("smoldering_") || path.startsWith("blazing_") || path.startsWith("ember_")
                || path.contains("fire") || path.contains("flame");
    }

    /** Whether a block standing here now would be recorded if a mob or blast took it. */
    public static boolean worthMending(ServerLevel level, BlockPos pos, BlockState s) {
        if (s.isAir() || !s.getFluidState().isEmpty() || s.hasBlockEntity() || s.is(NOT_MENDED)) return false;
        if (s.getBlock().asItem() == Items.AIR && !s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) return false;
        return ModList.get().isLoaded("exile_commons") && CommonsRoles.inTown(level, pos);
    }

    /** Records what stands at {@code pos} before a mob or explosion removes it. A wall broken twice is still a wall. */
    public void record(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!worthMending(level, pos, s)) return;
        put(new Gap(pos.immutable(), s, level.getGameTime()));
    }

    private static DamageLedger load(CompoundTag tag, HolderLookup.Provider registries) {
        return read(new DamageLedger(), tag, registries);
    }
}
