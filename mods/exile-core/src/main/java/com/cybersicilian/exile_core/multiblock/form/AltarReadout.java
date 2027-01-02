package com.cybersicilian.exile_core.multiblock.form;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Observes only the native visible lit property; the caller authorizes reads. */
public final class AltarReadout {
    private AltarReadout() {}

    public static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)) return null;
        var state = level.getBlockState(pos);
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!id.getNamespace().equals("goety")) return null;
        String label = switch (id.getPath()) {
            case "cursed_infuser" -> "Cursed infuser";
            case "grim_infuser" -> "Grim infuser";
            case "dark_altar", "dark_altar_blackstone", "dark_altar_crypt_stone",
                 "dark_altar_deepslate", "dark_altar_end_stone", "dark_altar_highrock",
                 "dark_altar_marble", "dark_altar_nether_brick", "dark_altar_ominous_stone",
                 "dark_altar_prismarine", "dark_altar_stone" -> "Dark altar";
            default -> null;
        };
        if (label == null || !state.hasProperty(BlockStateProperties.LIT)) return null;
        return label + " • " + (state.getValue(BlockStateProperties.LIT) ? "Lit" : "Unlit");
    }
}
