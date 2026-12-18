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
 * of Solitude, raised when the throne calls him. A disc of pale tile {@link #RADIUS} blocks out and {@link #THICK}
 * deep, level with the belfry of the keep and {@link #BACK} blocks behind the throne, with a bridge of ribs from the
 * belfry's arch to its rim, eight headstones for cover and nine lidded graves three by three round its middle.
 *
 * <p>The court is shaped for his fight, not his fight for the court: it is laid out as his Sepulchre is, wide enough
 * for his leash, with the nine pits and their lids ({@code GraveLidBlock}) where his fight looks for them, so he reads
 * them as the court's own and nothing of his fight changes.
 *
 * <p>Everything here is made of the court's own blocks ({@link LichLordRegistry#PALE_TILE}, {@code COURT_RIB}) and his
 * grave lids, and is only ever laid in air, so it never takes a block of the fortress; it stays once raised, and a
 * later call mends it. The shape is a function of the throne's place and facing alone.
 */
public final class PaleCourt {
    private PaleCourt() {
    }

    public static final int RADIUS = 22;
    /** The floor's depth: the top tile and the two blocks a grave's pit is dug through. */
    static final int THICK = 3;
    /** His nine graves, as his Sepulchre lays them (GraveSet): three by three, this far apart, each pit this deep. */
    static final int GRAVE_SPACING = 8, GRAVE_DEPTH = 2;
    /** From the throne to the court's middle, away from the way the throne faces; and how far its floor is above the seat. */
    static final int BACK = 39, UP = 8;
    /** The bridge runs from the rim to this far from the middle: the keep's wall under the belfry's arch. */
    static final int BRIDGE_END = 36;
    /** Headstones: two high, outside the three-by-three of graves. */
    static final int[][] HEADSTONES = {{12, 4}, {12, -4}, {-12, 4}, {-12, -4}, {4, 12}, {-4, 12}, {4, -12}, {-4, -12}};
    static final double PRESENT = 40.0;

    /** The court's middle: its top tile, the floor block under where he stands. */
    public static BlockPos centre(BlockPos throne, Direction facing) {
        return throne.relative(facing.getOpposite(), BACK).above(UP);
    }

    private static void lay(ServerLevel level, BlockPos at, BlockState state) {
        if (level.getBlockState(at).isAir()) level.setBlock(at, state, Block.UPDATE_CLIENTS);
    }

    /** Raises the court. Laid only in air; raising a court that already stands mends it. */
    static void raise(ServerLevel level, BlockPos centre, Direction facing) {
        BlockState tile = LichLordRegistry.PALE_TILE.get().defaultBlockState();
        BlockState rib = LichLordRegistry.COURT_RIB.get().defaultBlockState();
        BlockState lid = DreadLichRegistry.GRAVE_LID.get().defaultBlockState();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                if (dx * dx + dz * dz > RADIUS * RADIUS + RADIUS) continue;
                boolean grave = Math.abs(dx) % GRAVE_SPACING == 0 && Math.abs(dz) % GRAVE_SPACING == 0
                        && Math.abs(dx) <= GRAVE_SPACING && Math.abs(dz) <= GRAVE_SPACING;
                for (int down = grave ? GRAVE_DEPTH : 0; down < THICK; down++) lay(level, centre.offset(dx, -down, dz), tile);
                if (grave) lay(level, centre.offset(dx, 0, dz), lid); // its lid in its mouth; the pit under it stays open
            }
        }
        Direction side = facing.getClockWise();
        for (int out = RADIUS - 1; out <= BRIDGE_END; out++) {
            for (int across = -1; across <= 1; across++) {
                lay(level, centre.relative(facing, out).relative(side, across), rib);
            }
        }
        for (int[] stone : HEADSTONES) {
            for (int y = 1; y <= 2; y++) lay(level, centre.offset(stone[0], y, stone[1]), rib);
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
