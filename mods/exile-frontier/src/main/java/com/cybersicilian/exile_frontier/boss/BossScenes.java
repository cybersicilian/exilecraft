package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.killcam.KillCams;
import com.cybersicilian.exile_core.scene.Scenes;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Frontier's part in the pack's scenes (#1257, {@code docs/score-and-scenes.md}): a boss's fall stands in for the kill
 * cam's boss shot, the Ender Dragon's death plays S2 The Seal Breaks, and the world events the scene files name
 * ({@code {"event": ...}}): stars streaking over the act vistas. The bosses' own reveals, preludes and falls are
 * {@link FrontierBoss}'s.
 */
public final class BossScenes {
    /** S2: the Dragon's fall shot, the Seal cracking, the End's sky splitting. */
    static final ResourceLocation SEAL_BREAKS = id("seal_breaks");
    /** S3: a war engine wakes in its hangar, straight into its reveal (the Harrier, the Leviathan, the Foreman). */
    public static final ResourceLocation ENGINE_WAKES = id("engine_wakes");
    /** Who watches the Dragon fall: players in the End this near it. */
    private static final double DRAGON_PRESENT = 160;

    private BossScenes() {}

    public static void init() {
        KillCams.replaced(e -> e instanceof FrontierBoss boss && boss.hasFall());
        KillCams.replaced(e -> e instanceof EnderDragon && Scenes.exists(SEAL_BREAKS));
        // A short star over the scene's anchor, on its facing (an act vista's sky beat), or the long one to the horizon.
        Scenes.on(id("star_streak"), (level, anchor, at, audience) -> streak(level, anchor, false));
        Scenes.on(id("star_streak_long"), (level, anchor, at, audience) -> streak(level, anchor, true));
        NeoForge.EVENT_BUS.addListener(BossScenes::died);
    }

    private static void streak(ServerLevel level, Scenes.Anchor anchor, boolean isLong) {
        // The anchor's facing as a bearing (radians from +x toward +z), turned a little so no two cross the same line.
        float yaw = anchor.yaw() * Mth.DEG_TO_RAD;
        float bearing = (float) Mth.atan2(Mth.cos(yaw), -Mth.sin(yaw)) + (level.random.nextFloat() - 0.5F) * 0.5F;
        StarStreak.launch(level, new Vec3(anchor.x(), anchor.y(), anchor.z()), bearing, isLong);
    }

    /** The Ender Dragon's death: S2 for everyone in the End near it, while its own death rises under the scene. */
    private static void died(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof EnderDragon dragon) || !(dragon.level() instanceof ServerLevel level)) return;
        if (level.dimension() != Level.END || !Scenes.exists(SEAL_BREAKS)) return;
        List<ServerPlayer> near = level.getPlayers(p -> p.isAlive() && !p.isSpectator()
                && p.distanceToSqr(dragon) < DRAGON_PRESENT * DRAGON_PRESENT);
        if (near.isEmpty()) return;
        // Anchored on the End's fountain, facing the Dragon: its fall over the island, the seal's sky above it.
        Vec3 fountain = Vec3.atBottomCenterOf(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, BlockPos.ZERO));
        float yaw = (float) (Mth.atan2(dragon.getZ() - fountain.z, dragon.getX() - fountain.x) * Mth.RAD_TO_DEG) - 90.0F;
        Scenes.play(SEAL_BREAKS, Scenes.Anchor.at(fountain, yaw), near, null);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, path);
    }
}
