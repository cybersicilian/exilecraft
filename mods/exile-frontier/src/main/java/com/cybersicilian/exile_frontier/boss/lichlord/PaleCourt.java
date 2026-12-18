package com.cybersicilian.exile_frontier.boss.lichlord;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.List;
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
 * The Pale Court (docs/bosses/33-lich-lord.md § Summon and arena): the Lich Lord's ground, raised by the call and sunk
 * when the court is left empty. A disc of pale tile {@link #RADIUS} blocks out, level with the belfry of his keep and
 * {@link #BACK} blocks behind the throne; a bridge of ribs from the belfry's arch to its rim; six rib pillars for
 * cover; three gibbets at the rim, a prisoner in each; and the oubliette, an islet {@link #ISLET} blocks off the rim
 * where Banish throws a player.
 *
 * <p>Everything here is made of the court's own blocks ({@link LichLordRegistry#PALE_TILE}, {@code COURT_RIB},
 * {@code RIB_WALL}, {@code GIBBET}) and is only ever laid in air, so sinking it takes back exactly what it raised and
 * never a block of the fortress. The shape is a function of the throne's place and facing alone.
 */
public final class PaleCourt {
    private PaleCourt() {
    }

    public static final int RADIUS = 22;
    /** From the throne to the court's middle, away from the way the throne faces; and how far its floor is above the seat. */
    static final int BACK = 39, UP = 8;
    /** The bridge runs from the rim to this far from the middle: the keep's wall under the belfry's arch. */
    static final int BRIDGE_END = 36;
    static final int ISLET = 20, ISLET_HALF = 2;
    static final int PILLARS = 6, PILLAR_OUT = 12, PILLAR_HIGH = 5;
    static final int GIBBETS = 3, GIBBET_OUT = 20;
    static final double PRESENT = 56.0;

    /** The court's middle: the tile block under where he stands. */
    public static BlockPos centre(BlockPos throne, Direction facing) {
        return throne.relative(facing.getOpposite(), BACK).above(UP);
    }

    /** The way from the court's middle back to the keep. */
    static Direction toKeep(Direction facing) {
        return facing;
    }

    /** The oubliette's middle tile: off the rim to the keep's left hand. */
    static BlockPos islet(BlockPos centre, Direction facing) {
        return centre.relative(facing.getClockWise(), RADIUS + ISLET);
    }

    static boolean ours(BlockState state) {
        return state.is(LichLordRegistry.PALE_TILE.get()) || state.is(LichLordRegistry.COURT_RIB.get())
                || state.is(LichLordRegistry.RIB_WALL.get()) || state.is(LichLordRegistry.GIBBET.get());
    }

    private static void lay(ServerLevel level, BlockPos at, BlockState state) {
        if (level.getBlockState(at).isAir()) level.setBlock(at, state, Block.UPDATE_CLIENTS);
    }

    /** The gibbets' places: on a rib post at the rim, clear of the bridge. */
    static List<BlockPos> gibbets(BlockPos centre) {
        List<BlockPos> out = new ArrayList<>(GIBBETS);
        for (int i = 0; i < GIBBETS; i++) {
            double a = Math.PI * 2.0 * i / GIBBETS + Math.PI / 4.0;
            out.add(centre.offset((int) Math.round(Math.cos(a) * GIBBET_OUT), 2, (int) Math.round(Math.sin(a) * GIBBET_OUT)));
        }
        return out;
    }

    /** Raises the court. Laid only in air; raising a court that already stands mends it and fills its gibbets. */
    static void raise(ServerLevel level, BlockPos centre, Direction facing) {
        BlockState tile = LichLordRegistry.PALE_TILE.get().defaultBlockState();
        BlockState rib = LichLordRegistry.COURT_RIB.get().defaultBlockState();
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                if (dx * dx + dz * dz <= RADIUS * RADIUS + RADIUS) lay(level, centre.offset(dx, 0, dz), tile);
            }
        }
        Direction keep = toKeep(facing), side = keep.getClockWise();
        for (int out = RADIUS - 1; out <= BRIDGE_END; out++) {
            for (int across = -1; across <= 1; across++) {
                lay(level, centre.relative(keep, out).relative(side, across), rib);
            }
        }
        for (int i = 0; i < PILLARS; i++) {
            double a = Math.PI * 2.0 * i / PILLARS + Math.PI / 6.0;
            BlockPos foot = centre.offset((int) Math.round(Math.cos(a) * PILLAR_OUT), 1, (int) Math.round(Math.sin(a) * PILLAR_OUT));
            for (int y = 0; y < PILLAR_HIGH; y++) {
                for (int x = 0; x <= 1; x++) {
                    for (int z = 0; z <= 1; z++) lay(level, foot.offset(x, y, z), rib);
                }
            }
        }
        BlockState held = LichLordRegistry.GIBBET.get().defaultBlockState();
        for (BlockPos gibbet : gibbets(centre)) {
            lay(level, gibbet.below(), rib);
            BlockState there = level.getBlockState(gibbet);
            if (there.isAir() || there.getBlock() instanceof GibbetBlock) level.setBlock(gibbet, held, Block.UPDATE_CLIENTS);
        }
        BlockPos islet = islet(centre, facing);
        for (int dx = -ISLET_HALF; dx <= ISLET_HALF; dx++) {
            for (int dz = -ISLET_HALF; dz <= ISLET_HALF; dz++) lay(level, islet.offset(dx, 0, dz), tile);
        }
    }

    /** The rib bridge from the rim to the oubliette, nearest the rim first: it grows a tile at a time. */
    static List<BlockPos> isletBridge(BlockPos centre, Direction facing) {
        Direction out = facing.getClockWise();
        List<BlockPos> tiles = new ArrayList<>();
        for (int d = RADIUS + 1; d < RADIUS + ISLET - ISLET_HALF; d++) tiles.add(centre.relative(out, d));
        return tiles;
    }

    /** Sinks the court: every block of its own within its reach goes back to air. The fortress is not touched. */
    static void sink(ServerLevel level, BlockPos centre) {
        int reach = RADIUS + ISLET + ISLET_HALF + 1;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dy = 0; dy <= PILLAR_HIGH + 2; dy++) {
                    at.setWithOffset(centre, dx, dy, dz);
                    if (ours(level.getBlockState(at))) level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        level.getEntitiesOfClass(CourtPrisoner.class, new AABB(centre).inflate(reach + 8.0)).forEach(CourtPrisoner::discard);
    }

    /** Whether he already stands on the court of this throne. */
    static boolean standing(ServerLevel level, BlockPos throne, Direction facing) {
        return !level.getEntitiesOfClass(LichLordEntity.class, new AABB(centre(throne, facing)).inflate(PRESENT)).isEmpty();
    }

    /**
     * The call: the court rises behind the throne and he stands on its middle. Null if he already stands here, the
     * court's middle is not loaded, or no Lich Lord could be made.
     */
    public static @Nullable LichLordEntity call(ServerLevel level, @Nullable Player caller, BlockPos throne, Direction facing) {
        BlockPos centre = centre(throne, facing);
        if (!level.isLoaded(centre) || standing(level, throne, facing)) return null;
        LichLordEntity lord = LichLordRegistry.LICH_LORD.get().create(level);
        if (lord == null) return null;
        raise(level, centre, facing);
        Vec3 at = Vec3.atBottomCenterOf(centre.above());
        float yaw = toKeep(facing).toYRot();
        lord.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        lord.setYHeadRot(yaw);
        lord.hold(centre, facing, throne);
        lord.setPersistenceRequired();
        if (caller != null && !caller.isCreative() && !caller.isSpectator()) lord.setTarget(caller);
        level.addFreshEntity(lord);
        lord.reveal();
        BossSound.play(level, Vec3.atCenterOf(throne), LichLordRig.S_RISE, 4.0F, 0.6F);
        BossSound.play(level, at, LichLordRig.S_RISE, 4.0F, 0.6F);
        level.sendParticles(LichLordRig.fx(LichLordRig.P_ASH), at.x, at.y + 1.0, at.z, 80, RADIUS * 0.4, 1.0, RADIUS * 0.4, 0.02);
        level.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.lich_lord.summoned"), false);
        return lord;
    }
}
