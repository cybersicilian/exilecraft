package com.cybersicilian.exile_core.multiblock.form;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Observes visible native state only. The caller owns access and identity checks. */
final class FrontierSiteReadout {
    private FrontierSiteReadout() {}

    static String read(ServerLevel level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null || !level.hasChunkAt(pos)) return null;
        BlockState state = level.getBlockState(pos);
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!id.getNamespace().equals("exile_frontier")) return null;
        return switch (id.getPath()) {
            case "casting_ladle" -> switch (value(state, "cold")) {
                case "true" -> "Casting ladle • Cold";
                case "false" -> "Casting ladle • Not cold";
                default -> null;
            };
            case "casting_stone" -> switch (value(state, "facing")) {
                case "north", "east", "south", "west" -> "Casting stone • Facing " + value(state, "facing");
                default -> null;
            };
            case "weighing_altar" -> switch (value(state, "pan")) {
                case "empty" -> "Weighing altar • Pan empty";
                case "heart" -> "Weighing altar • Heart in pan";
                case "sunk" -> "Weighing altar • Pan sunk";
                default -> null;
            };
            default -> null;
        };
    }

    private static String value(BlockState state, String name) {
        return state.getValues().entrySet().stream().filter(e -> e.getKey().getName().equals(name))
                .map(e -> e.getValue().toString().toLowerCase(Locale.ROOT)).findFirst().orElse("");
    }
}
