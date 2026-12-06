package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile.rules.command.WallPlan;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.order.Lookout;
import com.cybersicilian.exile_command.role.GapBook;
import com.cybersicilian.exile_command.role.PlanBook;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The server side of the post's plan table (docs/plans/command-post-rts.md): a commander drags a wall on the ground in
 * the view, and its blocks go into the {@link PlanBook} for the town's menders to raise from the stores. Only ground
 * the commander can see from the post, inside the town, takes a plan, as with every order. The table offers the
 * plannable blocks the stores near the post hold ({@link #palette}), but a block they lack can still be planned: it
 * waits, marked as lacking, until someone brings it.
 */
public final class Planning {
    /** How far round the post the plan table counts the stores' blocks. */
    public static final int PALETTE_RADIUS = 64;
    /** The most blocks the table offers, most stocked first. */
    public static final int PALETTE_SIZE = 12;
    /** The most planned spots sent to a view, nearest the post first. */
    public static final int MAX_SPOTS = 1024;

    private Planning() {
    }

    /**
     * Plans a wall of {@code item}'s block, {@code height} high, standing on the ground along the line from
     * {@code from} to {@code to}; or, with {@code erase}, strikes off every plan along it. Returns how many spots it
     * planned or struck off: 0 when nothing could be (out of sight, off the town's land, not a block to plan).
     */
    public static int wall(ServerPlayer player, Sessions.Session s, BlockPos from, BlockPos to, int height,
                           ResourceLocation item, boolean erase) {
        ServerLevel level = player.serverLevel();
        if (level.dimension() != s.dimension()) return 0;
        Optional<BlockState> block = block(item);
        if (!erase && block.isEmpty()) return 0;
        Lookout look = PostRules.lookout(level, player, s.post(), s.range());
        int h = WallPlan.height(height);
        List<BlockPos> spots = new ArrayList<>();
        for (WallPlan.Column c : WallPlan.line(from.getX(), from.getZ(), to.getX(), to.getZ())) {
            BlockPos ground = new BlockPos(c.x(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.x(), c.z()), c.z());
            if (!level.isLoaded(ground) || !look.reachesBlock(level, ground.below())) continue;
            if (erase) {
                // A wall half raised has moved the ground up: take the column's plans from well below to well above.
                for (int y = -WallPlan.MAX_HEIGHT; y <= WallPlan.MAX_HEIGHT; y++) spots.add(ground.above(y));
            } else {
                for (int y = 0; y < h; y++) spots.add(ground.above(y));
            }
        }
        if (spots.isEmpty()) return 0;
        PlanBook plans = PlanBook.get(level);
        return erase ? plans.unplan(spots) : plans.plan(level, spots, block.get(), player.getUUID());
    }

    /** The block an item builds, if it is one the plan table takes ({@link PlanBook#plannable}). */
    public static Optional<BlockState> block(ResourceLocation item) {
        if (!(BuiltInRegistries.ITEM.get(item) instanceof BlockItem b)) return Optional.empty();
        BlockState s = b.getBlock().defaultBlockState();
        return PlanBook.plannable(s) ? Optional.of(s) : Optional.empty();
    }

    /** The planned spots within the post's {@code range}, nearest first, at most {@link #MAX_SPOTS}, packed. */
    public static List<Long> spots(ServerLevel level, BlockPos post, int range) {
        List<GapBook.Gap> near = PlanBook.get(level).within(post, range);
        List<Long> out = new ArrayList<>(Math.min(MAX_SPOTS, near.size()));
        for (GapBook.Gap g : near) {
            if (out.size() >= MAX_SPOTS) break;
            out.add(g.pos().asLong());
        }
        return out;
    }

    /** The plannable blocks the stores within {@link #PALETTE_RADIUS} of the post hold, by item id, most first. */
    public static Map<ResourceLocation, Integer> palette(ServerLevel level, BlockPos post) {
        Map<ResourceLocation, Integer> out = new LinkedHashMap<>();
        CoreStores.contents(level, post, PALETTE_RADIUS).entrySet().stream()
                .filter(e -> e.getValue() > 0 && block(e.getKey()).isPresent())
                .sorted(Map.Entry.<ResourceLocation, Long>comparingByValue().reversed())
                .limit(PALETTE_SIZE)
                .forEach(e -> out.put(e.getKey(), (int) Math.min(Integer.MAX_VALUE, e.getValue())));
        return out;
    }
}
