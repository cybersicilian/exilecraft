package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile_command.CommandConfig;
import com.cybersicilian.exile_command.compat.CommonsPosts;
import com.cybersicilian.exile_command.logic.Elevation;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.ModList;

/**
 * When a command post works: high enough over the land around it, and, with Exile Commons, inside a town and in a
 * room Commons types as a command post. Each rule that fails says so.
 */
public final class PostRules {
    private PostRules() {
    }

    /** The first rule this post fails, as a line for the player, or empty when it works. */
    public static Optional<Component> problem(ServerLevel level, BlockPos post) {
        Optional<Component> high = elevationProblem(level, post);
        if (high.isPresent()) return high;
        return ModList.get().isLoaded("exile_commons") ? CommonsPosts.problem(level, post) : Optional.empty();
    }

    public static Optional<Component> elevationProblem(ServerLevel level, BlockPos post) {
        int above = elevation(level, post);
        int need = CommandConfig.minElevation();
        return above >= need ? Optional.empty()
                : Optional.of(Component.translatable("message.exile_command.too_low", above, need));
    }

    /** Blocks the post stands above the median ground on the sample ring. */
    public static int elevation(ServerLevel level, BlockPos post) {
        int[][] ring = Elevation.ring();
        int[] ground = new int[ring.length];
        for (int i = 0; i < ring.length; i++) {
            ground[i] = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, post.getX() + ring[i][0], post.getZ() + ring[i][1]);
        }
        return Elevation.above(post.getY(), ground);
    }
}
