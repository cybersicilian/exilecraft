package com.li64.tide.registries.entities.misc.fishing;

import com.li64.tide.data.TideData;
import com.li64.tide.data.fishing.CreatureCatchData;
import com.li64.tide.data.item.TideItemData;
import com.li64.tide.data.rods.BaitContents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Friendsgiving fork (FORK.md, change 11): how a hooked creature ({@link CreatureCatchData}) comes up, fairly.
 *
 * <ol>
 *   <li><b>The bite</b> is heavy: a deep splash, so the angler knows it is no fish. Letting the line go slack lets it
 *   go, as any bite does, and keeps the lure.</li>
 *   <li><b>Reeled in</b>, it does not fly to the angler. The line goes taut: the bobber is dragged under and the water
 *   boils in a widening ring for {@code surface_ticks}.</li>
 *   <li><b>It surfaces</b> at the bobber, facing the angler, with a great splash, and the lure is spent. If the water
 *   was walled in meanwhile so it no longer fits, it breaks the line instead and the lure is kept.</li>
 * </ol>
 * The hook holds one of these while it surfaces and does nothing else; it is gone when the creature is up.
 */
public final class CreatureSurfacing {
    private final CreatureCatchData creature;
    private final Vec3 bobber;
    private int left;

    CreatureSurfacing(CreatureCatchData creature, Vec3 bobber) {
        this.creature = creature;
        this.bobber = bobber;
        this.left = creature.surfaceTicks();
    }

    /**
     * Hooks the creature catch {@code id} on {@code hook} (a Tide fishing hook in the water) if its conditions hold
     * there now, as if it had just bitten. For GameTests and commands; another mod reaches it by reflection, so only
     * Minecraft types cross. False if there is no such catch, or it may not bite there.
     */
    public static boolean hook(Entity hook, ResourceLocation id) {
        if (!(hook instanceof TideFishingHook tide) || tide.getPlayerOwner() == null || tide.level().isClientSide()) return false;
        CreatureCatchData creature = TideData.CREATURES.get().getEntry(id);
        if (creature == null || !creature.shouldKeep(tide.getContext())) return false;
        tide.hookCreature(creature);
        return true;
    }

    /** The bite: a deep, heavy splash where a fish would only tug. */
    static void bite(TideFishingHook hook) {
        ServerLevel level = (ServerLevel) hook.level();
        sound(level, hook.position(), SoundEvents.GENERIC_SPLASH, 1.5f, 0.5f);
        level.sendParticles(ParticleTypes.SPLASH, hook.getX(), hook.getY() + 0.3, hook.getZ(), 40, 0.6, 0.1, 0.6, 0.2);
    }

    /** Reeled in: the line goes taut. */
    void start(TideFishingHook hook) {
        ServerLevel level = (ServerLevel) hook.level();
        sound(level, bobber, SoundEvents.FISHING_BOBBER_RETRIEVE, 1.5f, 0.5f);
        sound(level, bobber, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 1.5f, 0.6f);
    }

    /** One server tick while it rises; the hook is discarded on the tick it surfaces. */
    void tick(TideFishingHook hook) {
        ServerLevel level = (ServerLevel) hook.level();
        hook.setDeltaMovement(Vec3.ZERO);
        if (left-- > 0) {
            if (hook.getY() > bobber.y - 0.8) hook.setPos(hook.getX(), hook.getY() - 0.03, hook.getZ());
            double spread = 0.4 + 2.6 * (1 - left / (double) creature.surfaceTicks());
            level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, bobber.x, bobber.y - 0.5, bobber.z, 4, spread, 0.3, spread, 0.05);
            if (left % 10 == 0) {
                level.sendParticles(ParticleTypes.SPLASH, bobber.x, bobber.y + 0.2, bobber.z, 20, spread, 0.1, spread, 0.15);
                sound(level, bobber, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 1.0f, 0.5f + 0.02f * (creature.surfaceTicks() - left) / 10f);
            }
            return;
        }
        surface(hook, level);
        hook.discard();
    }

    private void surface(TideFishingHook hook, ServerLevel level) {
        Vec3 at = creature.spawnPoint(level, bobber).orElse(null);
        Entity body = at == null ? null : creature.type().map(t -> (Entity) t.create(level, null, BlockPos.containing(at),
                MobSpawnType.MOB_SUMMONED, false, false)).orElse(null);
        if (body == null) {
            sound(level, bobber, SoundEvents.FISHING_BOBBER_SPLASH, 1.5f, 0.6f); // it broke the line
            return;
        }
        Player angler = hook.getPlayerOwner();
        float yaw = angler == null ? body.getYRot()
                : (float) (Mth.atan2(angler.getZ() - at.z, angler.getX() - at.x) * Mth.RAD_TO_DEG) - 90f;
        body.moveTo(at.x, at.y, at.z, yaw, 0f);
        if (body instanceof LivingEntity living) {
            living.yHeadRot = yaw;
            living.yBodyRot = yaw;
        }
        level.addFreshEntityWithPassengers(body);
        level.sendParticles(ParticleTypes.SPLASH, bobber.x, bobber.y + 0.5, bobber.z, 80, 1.5, 0.3, 1.5, 0.3);
        sound(level, bobber, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 2.0f, 0.6f);
        if (angler == null || !angler.isCreative()) {
            BaitContents.Mutable bait = new BaitContents.Mutable(TideItemData.BAIT_CONTENTS.getOrDefault(hook.rod, new BaitContents()));
            bait.shrinkAll();
            TideItemData.BAIT_CONTENTS.set(hook.rod, bait.toImmutable());
        }
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.NEUTRAL, volume, pitch);
    }
}
