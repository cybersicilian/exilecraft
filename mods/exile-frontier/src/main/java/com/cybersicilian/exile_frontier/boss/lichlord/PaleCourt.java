package com.cybersicilian.exile_frontier.boss.lichlord;

import com.cybersicilian.exile_frontier.boss.dreadlich.DreadLichEntity;
import com.cybersicilian.exile_frontier.boss.dreadlich.DreadLichRegistry;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Pale Court (docs/places/fortress-of-solitude.md § The Pale Court): where the Dread Lich is fought at the Fortress
 * of Solitude, raised when the throne calls him. A deck {@link #RADIUS} blocks out, level with the belfry of the keep
 * and {@link #BACK} blocks behind the throne, clear of the north curtain, and built as the fortress is: dark flagstone
 * with the pale tile kept for what the fight needs read (a ring round each grave, the ring he is leashed to, the rim),
 * a parapet with bone merlons round its edge so a dodge does not end in a fall, a keel of flagstone tapering under it,
 * and a railed bridge from the belfry's north arch. Eight headstones for cover, nine lidded graves three by three, and
 * four gallows on the rim with a prisoner in each gibbet ({@link GibbetBlock}).
 *
 * <p>The court is shaped for his fight, not his fight for the court: it is laid out as his Sepulchre is, wide enough
 * for his leash, with the nine pits and their lids ({@code GraveLidBlock}) where his fight looks for them, so he reads
 * them as the court's own and nothing of his fight changes.
 *
 * <p>Everything here is made of the court's own blocks and his grave lids, and is only ever laid in air, so it never
 * takes a block of the fortress; it stays once raised, and a later call mends it and puts its prisoners back. The
 * shape is a function of the throne's place and facing alone.
 */
public final class PaleCourt {
    private PaleCourt() {
    }

    public static final int RADIUS = 22;
    /** The floor's depth: the top tile and the two blocks a grave's pit is dug through. */
    static final int THICK = 3;
    /** The keel under the floor: this many courses, each this much narrower than the one over it. */
    static final int KEEL = 6, TAPER = 3;
    /** His nine graves, as his Sepulchre lays them (GraveSet): three by three, this far apart, each pit this deep. */
    static final int GRAVE_SPACING = 8, GRAVE_DEPTH = 2;
    /** From the throne to the court's middle, away from the way the throne faces; and how far its floor is above the seat. */
    static final int BACK = 43, UP = 2;
    /** The bridge runs from the rim to this far from the middle: the lip of the belfry's floor under its north arch. */
    static final int BRIDGE_END = 39;
    /** The pale ring in the floor: his leash drawn where players can see it is well inside the parapet. */
    static final int RING = 17;
    /** Headstones: two high, outside the three-by-three of graves. */
    static final int[][] HEADSTONES = {{12, 4}, {12, -4}, {-12, 4}, {-12, -4}, {4, 12}, {-4, 12}, {4, -12}, {-4, -12}};
    /** Gallows on the rim's diagonals, a gibbet hanging from each a block in. */
    static final int GALLOWS = 15, GALLOWS_HIGH = 4;
    static final double PRESENT = 40.0;

    /** The court's middle: its top tile, the floor block under where he stands. */
    public static BlockPos centre(BlockPos throne, Direction facing) {
        return throne.relative(facing.getOpposite(), BACK).above(UP);
    }

    private static void lay(ServerLevel level, BlockPos at, BlockState state) {
        if (level.getBlockState(at).isAir()) level.setBlock(at, state, Block.UPDATE_CLIENTS);
    }

    static boolean inside(int dx, int dz, int radius) {
        return dx * dx + dz * dz <= radius * radius + radius;
    }

    /** The outermost ring of the deck: where the parapet stands. */
    static boolean rim(int dx, int dz) {
        return inside(dx, dz, RADIUS) && !(inside(dx + 1, dz, RADIUS) && inside(dx - 1, dz, RADIUS)
                && inside(dx, dz + 1, RADIUS) && inside(dx, dz - 1, RADIUS));
    }

    static boolean grave(int dx, int dz) {
        return Math.abs(dx) % GRAVE_SPACING == 0 && Math.abs(dz) % GRAVE_SPACING == 0
                && Math.abs(dx) <= GRAVE_SPACING && Math.abs(dz) <= GRAVE_SPACING;
    }

    /** Whether the top tile here is pale: round a grave, on the leash ring, or under the parapet. */
    static boolean pale(int dx, int dz) {
        int gx = Math.floorMod(dx + 1, GRAVE_SPACING), gz = Math.floorMod(dz + 1, GRAVE_SPACING);
        boolean byGrave = gx <= 2 && gz <= 2 && Math.abs(dx) <= GRAVE_SPACING + 1 && Math.abs(dz) <= GRAVE_SPACING + 1;
        return byGrave || (inside(dx, dz, RING) && !inside(dx, dz, RING - 1)) || rim(dx, dz);
    }

    /** Raises the court. Laid only in air; raising a court that already stands mends it. */
    static void raise(ServerLevel level, BlockPos centre, Direction facing) {
        BlockState tile = LichLordRegistry.PALE_TILE.get().defaultBlockState();
        BlockState flag = LichLordRegistry.COURT_FLAG.get().defaultBlockState();
        BlockState rib = LichLordRegistry.COURT_RIB.get().defaultBlockState();
        BlockState lid = DreadLichRegistry.GRAVE_LID.get().defaultBlockState();
        Direction side = facing.getClockWise();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                if (!inside(dx, dz, RADIUS)) continue;
                boolean grave = grave(dx, dz);
                for (int down = grave ? GRAVE_DEPTH : 0; down < THICK; down++) {
                    lay(level, centre.offset(dx, -down, dz), down == 0 && pale(dx, dz) ? tile : flag);
                }
                if (grave) lay(level, centre.offset(dx, 0, dz), lid); // its lid in its mouth; the pit under it stays open
                for (int k = 1; k <= KEEL; k++) {
                    if (inside(dx, dz, RADIUS - k * TAPER)) lay(level, centre.offset(dx, -THICK + 1 - k, dz), flag);
                }
                if (!rim(dx, dz)) continue;
                // The parapet, open where the bridge comes in: a course of flagstone, a bone merlon on every third.
                BlockPos at = centre.offset(dx, 0, dz);
                int across = (at.getX() - centre.getX()) * side.getStepX() + (at.getZ() - centre.getZ()) * side.getStepZ();
                int out = (at.getX() - centre.getX()) * facing.getStepX() + (at.getZ() - centre.getZ()) * facing.getStepZ();
                if (out > 0 && Math.abs(across) <= 1) continue;
                lay(level, at.above(), flag);
                if (Math.floorMod(dx + 2 * dz, 3) == 0) lay(level, at.above(2), rib);
            }
        }
        for (int out = RADIUS - 1; out <= BRIDGE_END; out++) {
            for (int across = -2; across <= 2; across++) {
                BlockPos at = centre.relative(facing, out).relative(side, across);
                lay(level, at, flag);
                if (Math.abs(across) == 2 && out > RADIUS) lay(level, at.above(), rib);
            }
        }
        for (int[] stone : HEADSTONES) {
            for (int y = 1; y <= 2; y++) lay(level, centre.offset(stone[0], y, stone[1]), rib);
        }
        BlockState gibbet = LichLordRegistry.GIBBET.get().defaultBlockState();
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                BlockPos foot = centre.offset(sx * GALLOWS, 0, sz * GALLOWS);
                for (int y = 1; y <= GALLOWS_HIGH; y++) lay(level, foot.above(y), rib);
                lay(level, foot.offset(-sx, GALLOWS_HIGH, -sz), rib);
                BlockPos cage = foot.offset(-sx, GALLOWS_HIGH - 1, -sz);
                // A prisoner freed in the last fight is back in the gibbet for this one.
                if (level.getBlockState(cage).isAir() || level.getBlockState(cage).getBlock() instanceof GibbetBlock) {
                    level.setBlock(cage, gibbet, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Whether he already stands on the court of this throne. */
    static boolean standing(ServerLevel level, BlockPos throne, Direction facing) {
        return !level.getEntitiesOfClass(DreadLichEntity.class, new AABB(centre(throne, facing)).inflate(PRESENT)).isEmpty();
    }

    /**
     * The call: the court rises behind the throne and the Dread Lich stands on it, beside where his central grave will
     * open. Null if he already stands here, the court's middle is not loaded, or no Lich could be made. The court
     * stays when a fight is left unfinished (the next call mends it) and when he falls.
     */
    public static @Nullable DreadLichEntity call(ServerLevel level, @Nullable Player caller, BlockPos throne, Direction facing) {
        BlockPos floor = centre(throne, facing);
        if (!level.isLoaded(floor) || standing(level, throne, facing)) return null;
        DreadLichEntity lich = FrontierRegistries.DREAD_LICH.get().create(level);
        if (lich == null) return null;
        raise(level, floor, facing);
        BlockPos centre = floor.above(); // as his Sepulchre gives it: the air over the central grave's lid
        Vec3 at = Vec3.atBottomCenterOf(centre.relative(facing)); // beside the central grave, on the keep's side
        float yaw = facing.toYRot();
        lich.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        lich.setYHeadRot(yaw);
        lich.setCentre(centre);
        lich.calledAt(throne);
        lich.setPersistenceRequired();
        if (caller != null && !caller.isCreative() && !caller.isSpectator()) lich.setTarget(caller);
        level.addFreshEntity(lich);
        lich.reveal();
        BossSound.play(level, Vec3.atCenterOf(throne), "entity.dread_lich.rise", 4.0F, 0.6F);
        BossSound.play(level, at, "entity.dread_lich.rise", 3.0F, 1.0F);
        level.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.dread_lich.summoned_fortress"), false);
        return lich;
    }
}
