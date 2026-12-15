package com.cybersicilian.exile_frontier.boss.foreman;

import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.foreman.ForemanRig.Head;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What stands in the Crane Foreman's yard (docs/bosses/14-crane-foreman.md § Summon and arena, #3000) and the rules
 * that use it: six girder stacks (4 long, 2 high, 2 deep: cover from the torch and the hook, and what the Girder Drop
 * lifts, one girder at a time), three tower frames (5 × 5, 14 high, a ladder inside and a platform at 12, level with its
 * belly once it stands), the rim (anyone on it {@link #RIM_TICKS} ticks is chalked), the gantry rails along the north
 * and south edges (Dissonant's Rail Grab) and the riggers' muster.
 *
 * <p>The Raising Yard is the structure {@code exile_frontier:raising_yard} ({@code tools/structures/raising_yard.py};
 * this class mirrors its figures, change both together). A work order hung on its tally board ({@link TallyBoardBlock})
 * binds the fight to it ({@link #build}): the board's facing is the yard's turn (toward the bay), the rim is the top
 * of its walls, and the riggers come from its bay. Away from it (an operator's call) the yard is square to the world
 * round where the order was held up, and its rim is its outer four blocks.
 *
 * <p>The pieces are raised when the fight is called, each as {@link FightBlocks} noting what stood there, given back
 * when the fight ends (a kill, or a reset that heals it). They stand only where the ground is open and level. Their
 * blocks are vanilla stand-ins for the yard's own templates (girders in iron, frames in basalt and chain), which the
 * art pass replaces.
 */
final class ForemanYard {
    /** Half the yard's side (56 × 56), where its rim begins, and the gantry rails' distance from the middle. */
    static final double HALF = 28.0, RIM = 24.0;
    static final int RIM_TICKS = 40, FRAME_HIGH = 14, PLATFORM = 12, RAIL_LATCH = 20, RAIL_TICKS = 60;
    /** Blocks a tick it drags itself along a rail: a stride's pace. */
    static final double RAIL_PACE = 0.3;
    /** The built yard: how far the tally board stands from its middle, and how deep it is sunk. */
    static final int BOARD = 28, DEEP = 16;

    private final CraneForemanEntity crane;
    private final List<FightBlocks> pieces = new ArrayList<>();
    /** Each girder stack's box and how many girders it still holds (2 at the start). */
    private final List<BoundingBox> stacks = new ArrayList<>();
    private final List<Integer> layers = new ArrayList<>();
    private final Map<UUID, Integer> onRim = new HashMap<>();
    private @Nullable Vec3 railFrom, railTo;
    private int railFor;
    /** The torch's scorched sand: where each patch lies and the game time it cools. */
    private final List<Scorch> scorches = new ArrayList<>();
    /** The yard's turn: which way its bay lies. East until a tally board says otherwise. */
    private Direction east = Direction.EAST;
    /** Whether this is the Raising Yard itself (called from its tally board), walls and all. */
    private boolean built;

    private record Scorch(Vec3 at, long until) {}

    ForemanYard(CraneForemanEntity crane) {
        this.crane = crane;
    }

    // ---- the built yard ----

    /** The fight was called from the Raising Yard's tally board, which faces {@code east}, toward the bay. */
    void build(Direction east) {
        this.east = east;
        this.built = true;
    }

    boolean built() {
        return built;
    }

    /** A plan offset ({@code x} toward the bay, {@code z} to its right) as a world one: {x, z}. */
    static int[] turn(Direction east, int x, int z) {
        Direction south = east.getClockWise();
        return new int[]{east.getStepX() * x + south.getStepX() * z, east.getStepZ() * x + south.getStepZ() * z};
    }

    /**
     * Whether {@code at} is on the rim. In the built yard that is the land round the pit: past the walls and above
     * them. Elsewhere it is the yard's outer four blocks.
     */
    static boolean onRim(boolean built, Vec3 centre, Vec3 at) {
        double reach = Math.max(Math.abs(at.x - centre.x), Math.abs(at.z - centre.z));
        return built ? reach > HALF + 0.5 && at.y >= centre.y + DEEP - 2.0 : reach >= RIM;
    }

    // ---- raising and giving back ----

    /** Raises the stacks and frames round {@code centre}, each only on open, level ground. */
    void raise(ServerLevel level, Vec3 centre) {
        if (!pieces.isEmpty()) return;
        BlockPos c = BlockPos.containing(centre);
        int[][] stackAt = {{-12, -12}, {12, -12}, {-12, 12}, {12, 12}, {-18, 0}, {18, 0}};
        for (int[] plan : stackAt) {
            int[] s = turn(east, plan[0], plan[1]);
            BoundingBox box = new BoundingBox(c.getX() + s[0] - 2, c.getY(), c.getZ() + s[1] - 1,
                    c.getX() + s[0] + 1, c.getY() + 1, c.getZ() + s[1]);
            if (!open(level, box)) continue;
            FightBlocks piece = new FightBlocks(box);
            piece.take(level);
            for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                level.setBlock(p, Blocks.IRON_BLOCK.defaultBlockState(), 3);
            }
            pieces.add(piece);
            stacks.add(box);
            layers.add(2);
        }
        int[][] frameAt = {{0, -20}, {-20, 16}, {20, 16}};
        for (int[] plan : frameAt) {
            int[] f = turn(east, plan[0], plan[1]);
            BoundingBox box = new BoundingBox(c.getX() + f[0] - 2, c.getY(), c.getZ() + f[1] - 2,
                    c.getX() + f[0] + 2, c.getY() + FRAME_HIGH - 1, c.getZ() + f[1] + 2);
            if (!open(level, box)) continue;
            FightBlocks piece = new FightBlocks(box);
            piece.take(level);
            frame(level, box);
            pieces.add(piece);
        }
    }

    /** True where every block of {@code box} is air over a sturdy floor. */
    private static boolean open(ServerLevel level, BoundingBox box) {
        for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (!level.getBlockState(p).isAir()) return false;
            if (p.getY() == box.minY() && !level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) return false;
        }
        return true;
    }

    /** A tower frame: four corner posts, a ladder up the north post's inside, a platform at {@link #PLATFORM}. */
    private static void frame(ServerLevel level, BoundingBox box) {
        BlockState post = Blocks.POLISHED_BASALT.defaultBlockState(), deck = Blocks.SMOOTH_STONE_SLAB.defaultBlockState();
        for (int y = box.minY(); y <= box.maxY(); y++) {
            for (int[] k : new int[][]{{box.minX(), box.minZ()}, {box.maxX(), box.minZ()}, {box.minX(), box.maxZ()}, {box.maxX(), box.maxZ()}}) {
                level.setBlock(new BlockPos(k[0], y, k[1]), post, 3);
            }
            if (y < box.minY() + PLATFORM) {
                level.setBlock(new BlockPos(box.minX() + 2, y, box.minZ() + 1),
                        Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH), 3);
                level.setBlock(new BlockPos(box.minX() + 2, y, box.minZ()), post, 3);
            }
        }
        int py = box.minY() + PLATFORM;
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                if (x == box.minX() + 2 && z == box.minZ() + 1) continue; // the ladder's hatch
                BlockPos p = new BlockPos(x, py, z);
                if (level.getBlockState(p).isAir()) level.setBlock(p, deck, 3);
            }
        }
    }

    /** Gives back every piece's ground as it was: the fight is over (a kill, or a reset that heals it). */
    void giveBack(ServerLevel level) {
        for (FightBlocks piece : pieces) if (piece.taken()) piece.restore(level);
        pieces.clear();
        stacks.clear();
        layers.clear();
    }

    // ---- the Girder Drop's stacks ----

    /** The stack with a girder left nearest {@code to}, or -1. */
    int nearestStack(Vec3 to) {
        int best = -1;
        double d = Double.MAX_VALUE;
        for (int i = 0; i < stacks.size(); i++) {
            if (layers.get(i) <= 0) continue;
            double dd = stacks.get(i).getCenter().getCenter().distanceToSqr(to);
            if (dd < d) {
                d = dd;
                best = i;
            }
        }
        return best;
    }

    /** The hook lifts the top girder off stack {@code i}: the stack is one lower. Where it was lifted from. */
    @Nullable Vec3 lift(ServerLevel level, int i) {
        if (i < 0 || i >= stacks.size() || layers.get(i) <= 0) return null;
        BoundingBox box = stacks.get(i);
        int y = box.minY() + layers.get(i) - 1;
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) level.removeBlock(new BlockPos(x, y, z), false);
        }
        layers.set(i, layers.get(i) - 1);
        return new Vec3(box.getCenter().getX() + 0.5, y, box.getCenter().getZ() + 0.5);
    }

    /** Girders left on stack {@code i} (for the GameTests). */
    int layers(int i) {
        return i >= 0 && i < layers.size() ? layers.get(i) : 0;
    }

    int stackCount() {
        return stacks.size();
    }

    // ---- the rim ----

    /** Anyone on the rim {@link #RIM_TICKS} ticks is chalked by a head with no chalk (else the ball) and hunted next. */
    void tickRim(ServerLevel level, Vec3 centre) {
        List<UUID> seen = new ArrayList<>();
        for (Player p : crane.players()) {
            if (!onRim(built, centre, p.position())) continue;
            seen.add(p.getUUID());
            int t = onRim.merge(p.getUUID(), 1, Integer::sum);
            if (t == RIM_TICKS && crane.booms().chalkOf(p) == null) {
                Head pick = Head.BALL;
                for (Head h : crane.booms().working()) {
                    if (crane.booms().chalked(h) == null) {
                        pick = h;
                        break;
                    }
                }
                if (!crane.booms().limp(pick)) crane.chalk(pick, p);
                ForemanRig.sound(level, crane.position(), ForemanRig.S_LAMP, 3.0F, 1.3F);
            }
        }
        onRim.keySet().retainAll(seen);
    }

    // ---- Rail Grab (Dissonant) ----

    boolean railing() {
        return railFor > 0;
    }

    /**
     * Rail Grab: the hook latches the gantry rail on the wall farther from most players ({@link #RAIL_LATCH} ticks, a
     * lane along it in the hook's blue), then it drags itself along that wall at a stride's pace for {@link #RAIL_TICKS},
     * its heads striking from there as ever.
     */
    boolean grab(ServerLevel level, Vec3 centre) {
        if (railing() || crane.booms().limp(Head.HOOK)) return false;
        Vec3 along = new Vec3(east.getStepX(), 0.0, east.getStepZ());
        Vec3 across = new Vec3(east.getClockWise().getStepX(), 0.0, east.getClockWise().getStepZ());
        double north = 0, south = 0;
        for (Player p : crane.players()) {
            if (p.position().subtract(centre).dot(across) < 0.0) north++;
            else south++;
        }
        Vec3 wall = centre.add(across.scale(north > south ? HALF - 2 : -(HALF - 2)));
        double dir = crane.position().subtract(centre).dot(along) < 0.0 ? 1 : -1;
        railFrom = new Vec3(wall.x - along.x * dir * (HALF - 6), crane.getY(), wall.z - along.z * dir * (HALF - 6));
        railTo = new Vec3(wall.x + along.x * dir * (HALF - 6), crane.getY(), wall.z + along.z * dir * (HALF - 6));
        ForemanRig.sound(level, railFrom, ForemanRig.sound(Head.HOOK), 5.0F, 0.6F);
        crane.windUp(RAIL_LATCH, new GroundLane(railFrom, railTo, 0.6, Head.HOOK.colour), () -> {
            railFor = RAIL_TICKS;
            crane.place(railFrom);
        });
        return true;
    }

    /** One tick of the drag along the rail. */
    void tickRail(ServerLevel level) {
        if (railFor <= 0 || railTo == null) return;
        Vec3 at = crane.position();
        Vec3 to = new Vec3(railTo.x, at.y, railTo.z);
        Vec3 step = to.subtract(at);
        crane.place(step.length() <= RAIL_PACE ? to : at.add(step.normalize().scale(RAIL_PACE)));
        if (railFor % 10 == 0) {
            level.sendParticles(ForemanRig.fx(ForemanRig.P_SPARK), at.x, at.y + 6.0, at.z, 8, 0.4, 0.2, 0.4, 0.2);
        }
        if (--railFor == 0) railTo = null;
    }

    void cancel() {
        railFor = 0;
        railTo = null;
    }

    // ---- the torch's scorch ----

    void scorch(Vec3 at, long until) {
        if (scorches.size() < 32) scorches.add(new Scorch(at, until));
    }

    /** Scorched sand smoulders and sets alight whoever stands on it. */
    void tickScorch(ServerLevel level) {
        long t = level.getGameTime();
        scorches.removeIf(s -> s.until < t);
        if (t % 10 != 0) return;
        for (Scorch s : scorches) {
            level.sendParticles(ForemanRig.fx(ForemanRig.P_SCORCH), s.at.x, s.at.y + 0.1, s.at.z, 3, 1.0, 0.02, 1.0, 0.0);
            for (Player p : crane.players()) {
                if (ForemanMoves.flat(p.position(), s.at) <= 1.5 && Math.abs(p.getY() - s.at.y) < 1.5) p.igniteForSeconds(2.0F);
            }
        }
    }

    // ---- riggers ----

    /** Phase two: while a knot holds, riggers come out of the bay to splice it, {@link RiggerEntity#CAP} at most. */
    void muster(ServerLevel level, Vec3 centre) {
        if (crane.phase() < 2 || crane.knotted() == 0) return;
        int out = level.getEntitiesOfClass(RiggerEntity.class, crane.getBoundingBox().inflate(48.0)).size();
        if (out >= RiggerEntity.CAP || crane.getRandom().nextInt(20) != 0) return;
        Vec3 bay = centre.add(east.getStepX() * (HALF - 4), 0.0, east.getStepZ() * (HALF - 4));
        RiggerEntity.send(level, crane, bay);
    }

    // ---- saving ----

    void save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (FightBlocks piece : pieces) {
            CompoundTag t = piece.save();
            BoundingBox b = piece.box();
            t.putIntArray("Box", new int[]{b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()});
            int i = stacks.indexOf(b);
            t.putInt("Layers", i >= 0 ? layers.get(i) : -1);
            list.add(t);
        }
        tag.put("ForemanYard", list);
        tag.putBoolean("ForemanYardBuilt", built);
        tag.putInt("ForemanYardEast", east.get2DDataValue());
    }

    void load(CompoundTag tag, net.minecraft.world.level.Level level) {
        pieces.clear();
        stacks.clear();
        layers.clear();
        built = tag.getBoolean("ForemanYardBuilt");
        if (tag.contains("ForemanYardEast")) east = Direction.from2DDataValue(tag.getInt("ForemanYardEast"));
        for (Tag raw : tag.getList("ForemanYard", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            int[] b = t.getIntArray("Box");
            if (b.length != 6) continue;
            BoundingBox box = new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]);
            FightBlocks piece = new FightBlocks(box);
            piece.load(t, level.holderLookup(net.minecraft.core.registries.Registries.BLOCK));
            pieces.add(piece);
            if (t.getInt("Layers") >= 0) {
                stacks.add(box);
                layers.add(t.getInt("Layers"));
            }
        }
    }
}
