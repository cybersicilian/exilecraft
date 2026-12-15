package com.cybersicilian.exile_frontier.boss.dreadlich;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Sepulchre, as the fight reads it (docs/bosses/28-dread-lich.md § Summon and arena; #3201): a sunken crypt court
 * 40 by 40 with nine lidded graves three by three round its middle, eight headstones and a lectern on its north side.
 * The court itself is a template ({@code tools/structures/sepulchre.py}, structure {@code exile_frontier:sepulchre});
 * this finds its middle from the nine lids, whichever way the template was turned, and calls the Lich there.
 */
public final class Sepulchre {
    private Sepulchre() {
    }

    /** How far from the lectern the lids are looked for (the court is 40 across and the lectern stands inside it). */
    static final int REACH = 26;
    static final String S_PAGE = "entity.dread_lich.page", S_RISE = "entity.dread_lich.rise";

    /** The court's middle (the air block over the central grave's lid), from its nine lids; null if they aren't nine. */
    static @Nullable BlockPos centre(ServerLevel level, BlockPos lectern) {
        List<BlockPos> lids = new ArrayList<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dy = -3; dy <= 1; dy++) {
            for (int dx = -REACH; dx <= REACH; dx++) {
                for (int dz = -REACH; dz <= REACH; dz++) {
                    at.setWithOffset(lectern, dx, dy, dz);
                    if (level.getBlockState(at).getBlock() instanceof GraveLidBlock) lids.add(at.immutable());
                }
            }
        }
        if (lids.size() != GraveSet.COUNT) return null;
        long x = 0, z = 0;
        for (BlockPos p : lids) {
            x += p.getX();
            z += p.getZ();
        }
        BlockPos mid = new BlockPos((int) Math.floorDiv(x, GraveSet.COUNT), lids.get(0).getY() + 1, (int) Math.floorDiv(z, GraveSet.COUNT));
        return level.getBlockState(mid.below()).getBlock() instanceof GraveLidBlock ? mid : null;
    }

    /** Whether a Lich already stands in the court of {@code lectern}. */
    static boolean standing(ServerLevel level, BlockPos lectern) {
        return !level.getEntitiesOfClass(DreadLichEntity.class, new AABB(lectern).inflate(REACH + DreadLichEntity.PRESENT)).isEmpty();
    }

    /**
     * The call: the page turns, the nine lids rattle open, and he stands out of the central grave. Null if the court's
     * nine lids can't be found, he already stands here, or no Lich could be made.
     */
    public static @Nullable DreadLichEntity call(ServerLevel level, @Nullable Player caller, BlockPos lectern) {
        if (standing(level, lectern)) return null;
        BlockPos centre = centre(level, lectern);
        if (centre == null) return null;
        DreadLichEntity lich = FrontierRegistries.DREAD_LICH.get().create(level);
        if (lich == null) return null;
        Vec3 at = Vec3.atBottomCenterOf(centre.south()); // beside the central grave, not over its open mouth
        lich.moveTo(at.x, at.y, at.z, 180.0F, 0.0F);
        lich.setYHeadRot(180.0F);
        lich.setCentre(centre);
        lich.calledAt(lectern);
        lich.setPersistenceRequired();
        if (caller != null && !caller.isCreative() && !caller.isSpectator()) lich.setTarget(caller);
        level.addFreshEntity(lich);
        lich.reveal();
        BossSound.play(level, Vec3.atCenterOf(lectern), S_PAGE, 2.0F, 0.8F);
        BossSound.play(level, at, S_RISE, 3.0F, 1.0F);
        level.sendParticles(DreadLichRig.fx(DreadLichRig.P_DUST), at.x, at.y + 0.5, at.z, 40, 0.8, 0.5, 0.8, 0.04);
        level.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.dread_lich.summoned"), false);
        return lich;
    }
}
