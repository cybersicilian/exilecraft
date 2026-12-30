package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Hunting's perks on how game finds you (#2421). Game is a wild {@link Animal} (a tamed one is no quarry); how far it
 * notices you is vanilla's visibility, which flight and avoidance goals read.
 * <ul>
 *   <li><b>Wind Sense</b>: you see the wind. Outdoors a few wisps drift past you the way the weather engine's wind
 *       ({@link Sky#wind}) blows, shown to you alone. Game you are downwind of (its scent blows to you, yours away from
 *       it) can't smell you: it notices you at {@value #SCENTLESS} of the usual distance, by sight alone. Calm air
 *       carries no scent either way and changes nothing.</li>
 *   <li><b>Hide</b>: crouch in a blind (leaves on at least {@value #BLIND_SIDES} sides of you at head height, a blind
 *       you plant or a thicket) and game can't see you at all.</li>
 * </ul>
 */
public final class ScentPerks {
    public static final String WIND_SENSE = "hunting.wind_sense", HIDE = "hunting.hide";
    /** Wind Sense: the share of the usual noticing distance left when the game can't smell you. */
    static final double SCENTLESS = 0.5;
    /** Wind Sense: the least wind (blocks a tick) that carries scent, and how far off downwind you must stand (cosine). */
    static final double CALM = 0.02, DOWNWIND = 0.5;
    /** Wind Sense: ticks between the wisps you see, how many, and how fast they drift. */
    static final int WISP_EVERY = 40, WISPS = 4;
    static final double WISP_SPEED = 0.15;
    /** Hide: how many of the four sides at head height need leaves to make a blind. */
    static final int BLIND_SIDES = 3;

    private ScentPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ScentPerks::onSeen);
        NeoForge.EVENT_BUS.addListener(ScentPerks::onTick);
    }

    private static void onSeen(LivingEvent.LivingVisibilityEvent e) {
        if (!(e.getLookingEntity() instanceof Animal game) || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (game instanceof TamableAnimal t && t.isTame()) return;
        if (p.isCrouching() && inBlind(p) && ExileSkills.has(p, HIDE)) {
            e.modifyVisibility(0);
            return;
        }
        if (PerkAction.active(p,"mud") && !p.isInWaterRainOrBubble() && ExileSkills.has(p,"hunting.mud_up")
                || ExileSkills.has(p, WIND_SENSE) && downwindOf(p, game.position())) e.modifyVisibility(SCENTLESS);
    }

    /** Whether the wind blows from {@code game} to {@code p}, strong enough to carry scent. */
    static boolean downwindOf(ServerPlayer p, Vec3 game) {
        Vec3 wind = Sky.wind(p.level(), p.blockPosition());
        Vec3 flat = new Vec3(wind.x, 0, wind.z);
        Vec3 toPlayer = new Vec3(p.getX() - game.x, 0, p.getZ() - game.z);
        if (flat.length() < CALM || toPlayer.lengthSqr() < 1.0E-6) return false;
        return flat.normalize().dot(toPlayer.normalize()) >= DOWNWIND;
    }

    /** Leaves on at least {@link #BLIND_SIDES} sides of the player's head. */
    static boolean inBlind(ServerPlayer p) {
        BlockPos head = p.blockPosition().above();
        int sides = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) if (p.level().getBlockState(head.relative(d)).is(BlockTags.LEAVES)) sides++;
        return sides >= BLIND_SIDES;
    }

    /** Wind Sense: wisps drift past the player downwind, outdoors, seen by them alone. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % WISP_EVERY != 0 || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        if (!ExileSkills.has(p, WIND_SENSE) || !level.canSeeSky(p.blockPosition().above())) return;
        Vec3 wind = Sky.wind(level, p.blockPosition());
        Vec3 flat = new Vec3(wind.x, 0, wind.z);
        if (flat.length() < CALM) return;
        Vec3 dir = flat.normalize();
        for (int i = 0; i < WISPS; i++) {
            double x = p.getX() - dir.x * 3 + (level.random.nextDouble() - 0.5) * 4;
            double y = p.getEyeY() + (level.random.nextDouble() - 0.5) * 1.5;
            double z = p.getZ() - dir.z * 3 + (level.random.nextDouble() - 0.5) * 4;
            // count 0: the offset is the wisp's motion, scaled by the speed
            level.sendParticles(p, ParticleTypes.CLOUD, false, x, y, z, 0, dir.x, 0.02, dir.z, WISP_SPEED);
        }
    }
}
