package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.compat.CommonsTowns;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.properties.RotationSegment;

/** Directions for someone standing in front of either face of a town's signpost. */
final class HallSigns {
    static final int LIMIT = 4;
    private static final String[] COMPASS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private HallSigns() {}

    record Bearing(String arrow, String compass, int blocks) {}

    static Bearing bearing(BlockPos post, BlockPos door, Direction face) {
        int dx = door.getX() - post.getX(), dz = door.getZ() - post.getZ();
        int octant = Math.floorMod((int) Math.round(Math.atan2(dx, -dz) * 4 / Math.PI), 8);
        // A south-facing sign is read looking north. Its right is east.
        int relative = Math.floorMod(octant - face.get2DDataValue() * 2, 8);
        return new Bearing(ARROWS[relative], COMPASS[octant], (int) Math.round(Math.hypot(dx, dz)));
    }

    private static SignText text(Bearing b) {
        return new SignText().setColor(DyeColor.YELLOW).setHasGlowingText(true)
                .setMessage(0, Component.literal("Town Hall"))
                .setMessage(1, Component.literal(b.arrow()))
                .setMessage(2, Component.literal(b.compass() + " · " + b.blocks() + " blocks"));
    }

    static BlockPos destination(TownBuilds.Town t, CommonsTowns.View town) {
        return SitePoints.hall(t, town, "door").orElseGet(() -> {
            // Older halls carry the ledger in the central building. A charter may have no building at all.
            BlockPos centre = town.hall();
            Sites.Rect here = new Sites.Rect(centre.getX(), centre.getZ(), centre.getX() + 1, centre.getZ() + 1);
            return t.sites.values().stream().filter(s -> s.complete && Sites.rect(s).filter(r -> r.overlaps(here, 0)).isPresent())
                    .flatMap(s -> SitePoints.of(s, t.works.get(s.id)).stream()).filter(p -> p.kind().equals("door"))
                    .map(SitePoints.At::pos).min(Comparator.comparingDouble(centre::distSqr)).orElse(centre);
        });
    }

    /** Start near the entrance, then cover as many different approaches as the available space allows. */
    static boolean lay(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town, TownPlan.Ground ground) {
        int before = t.hallSigns.size();
        if (before >= LIMIT || level.getGameTime() < t.retryHallSigns) return false;
        BlockPos door = destination(t, town);
        if (!loaded(level, door)) return false;
        t.retryHallSigns = level.getGameTime() + 1200;
        List<Sites.Rect> taken = Sites.cut(t);
        for (var site : t.sites.values()) Sites.rect(site).ifPresent(taken::add);
        for (int[] s : CommonsTowns.shops(level, town.id())) taken.add(new Sites.Rect(s[0], s[1], s[2], s[3]));

        plan(t.hallSigns, town, door, spot -> {
            BlockPos p = spot.floor(level, town, taken, ground);
            return p != null && write(level, p, spot.face, door) ? p : null;
        });
        return before != t.hallSigns.size();
    }

    /** Keep successful positions so a partial survey resumes with the same spacing. */
    static void plan(List<BlockPos> posts, CommonsTowns.View town, BlockPos door, Function<Spot, BlockPos> place) {
        var roads = town.districts().all().stream().filter(d -> d.kind.crosses()).map(d -> d.cells).toList();
        List<Spot> spots = new ArrayList<>();
        for (int[] e : Sites.edges(roads, new int[]{door.getX(), door.getZ()})) {
            Direction side = SIDES[e[2]];
            BlockPos p = new BlockPos(e[0], door.getY(), e[1]).relative(side);
            if (distance(p, town.hall()) <= TownPlan.REACH) spots.add(new Spot(p, side.getOpposite(), true));
        }
        // Without a street, approach from the outskirts. Include tight and enclosed settlements too.
        for (int radius : new int[]{18, 12, 6, 3}) {
            for (int[] cell : Sites.ring(door.getX(), door.getZ(), radius)) {
                BlockPos p = new BlockPos(cell[0], door.getY(), cell[1]);
                spots.add(approach(p, door));
            }
        }
        spots.removeIf(s -> !town.contains(s.pos.getX(), s.pos.getZ()) || distance(s.pos, door) < 3);
        while (!spots.isEmpty() && posts.size() < LIMIT) {
            // Pop from the end so rejecting a blocked spot costs no array copy.
            spots.sort(Comparator.comparingInt((Spot s) -> s.priority(posts, door)).reversed());
            while (!spots.isEmpty()) {
                Spot spot = spots.removeLast();
                if (spot.spacing(posts) < 6) continue;
                BlockPos p = place.apply(spot);
                if (p == null) continue;
                posts.add(p);
                break;
            }
        }
        // Crowded old towns can have just one free patch between the sampled approaches.
        if (posts.size() >= 2) return;
        for (BlockPos cell : BlockPos.withinManhattan(door, TownFixtures.BOARD_FAR, 0, TownFixtures.BOARD_FAR)) {
            if (distance(cell, door) < 3 || !town.contains(cell.getX(), cell.getZ())) continue;
            Spot spot = approach(cell.immutable(), door);
            if (spot.spacing(posts) < 6) continue;
            BlockPos p = place.apply(spot);
            if (p != null) posts.add(p);
            if (posts.size() >= 2) break;
        }
    }

    private static Spot approach(BlockPos p, BlockPos door) {
        int dx = p.getX() - door.getX(), dz = p.getZ() - door.getZ();
        Direction out = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST)
                : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
        return new Spot(p, out, false);
    }

    private static int distance(BlockPos a, BlockPos b) {
        return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getZ() - b.getZ()));
    }

    record Spot(BlockPos pos, Direction face, boolean roadside) {
        int spacing(List<BlockPos> posts) {
            int nearest = Integer.MAX_VALUE;
            for (BlockPos p : posts) nearest = Math.min(nearest, distance(pos, p));
            return nearest;
        }

        int priority(List<BlockPos> posts, BlockPos door) {
            int d = distance(pos, door);
            if (posts.isEmpty()) return (roadside ? 0 : 8) + Math.abs(d - 5);
            // Prefer separate approaches (12+ blocks apart), then streets, then the widest gap.
            int gap = spacing(posts);
            return (gap < 12 ? 200 : 0) + (roadside ? 0 : 100) - Math.min(64, gap);
        }

        @Nullable
        BlockPos floor(ServerLevel level, CommonsTowns.View town, List<Sites.Rect> taken, TownPlan.Ground ground) {
            int x = pos.getX(), z = pos.getZ();
            if (TownFixtures.worked(town, x, z, 1)) return null;
            Sites.Rect here = new Sites.Rect(x, z, x + 1, z + 1);
            for (Sites.Rect r : taken) if (r.overlaps(here, 0)) return null;
            // Check the neighbours before reading them or sending block updates across a chunk boundary.
            if (!loaded(level, pos)) return null;
            for (Direction side : SIDES) if (!loaded(level, pos.relative(side))) return null;
            int y = ground.surface(x, z);
            if (ground.wet(x, z)) {
                // A sea hold has dry galleries below the water's surface.
                y = town.hall().getY() + 1;
                if (!level.getBlockState(new BlockPos(x, y - 1, z)).is(Blocks.CALCITE)) return null;
            }
            if (Math.abs(y - pos.getY()) > Sites.MAX_LEVEL) return null;
            BlockPos p = new BlockPos(x, y, z);
            if (!TownFixtures.floor(level, p)) return null;
            for (Direction side : SIDES) if (level.getBlockState(p.relative(side)).getBlock() instanceof DoorBlock) return null;
            BlockPos reader = p.relative(face);
            if (!level.getBlockState(reader).isAir() || !level.getBlockState(reader.above()).isAir()
                    || level.getBlockState(reader.below()).isAir() || !level.getFluidState(reader.below()).isEmpty()) return null;
            return p;
        }
    }

    private static boolean loaded(ServerLevel level, BlockPos p) {
        return level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4) != null;
    }

    private static boolean write(ServerLevel level, BlockPos p, Direction face, BlockPos door) {
        var state = Blocks.SPRUCE_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, RotationSegment.convertToSegment(face));
        if (!state.canSurvive(level, p) || !level.setBlock(p, state, Block.UPDATE_ALL)) return false;
        if (!(level.getBlockEntity(p) instanceof SignBlockEntity sign)) return false;
        sign.setText(text(bearing(p, door, face)), true);
        sign.setText(text(bearing(p, door, face.getOpposite())), false);
        sign.setWaxed(true);
        sign.setChanged();
        return true;
    }
}
