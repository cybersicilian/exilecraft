package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Roosts that wake (#2184; docs/progression/terraria/enemies.md, the bat row). In a roost biome
 * ({@code #exile_core:roosts}: the caves, the Guano Caves of #1669 among them) a block broken or a light set within
 * {@link #DISTURB} blocks of a hanging bat wakes every bat within {@link #FLOCK}: for a minute they swoop at the
 * nearest player and bite. Vanilla bats and one goal, no new mob; outside the roost biomes bats stay harmless.
 */
public final class Roosts {
    public static final TagKey<Biome> ROOSTS =
            TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "roosts"));
    static final String WOKEN = "exile_core:roost_woken_until";
    /** A disturbance this close to a hanging bat wakes the roost; the roost is every bat this close to the disturbance. */
    static final double DISTURB = 6, FLOCK = 10;
    /** A minute awake; a bite every second at most, half a heart. */
    static final int AWAKE_TICKS = 1200, BITE_COOLDOWN = 20;
    static final float BITE = 1.0f;
    static final double HUNT_RANGE = 16, SWOOP_SPEED = 0.3;

    private Roosts() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(Roosts::onJoin);
        NeoForge.EVENT_BUS.addListener(Roosts::onBreak);
        NeoForge.EVENT_BUS.addListener(Roosts::onPlace);
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        if (!e.getLevel().isClientSide() && e.getEntity() instanceof Bat bat) bat.goalSelector.addGoal(1, new Swoop(bat));
    }

    private static void onBreak(BlockEvent.BreakEvent e) {
        if (e.getLevel() instanceof ServerLevel level) disturb(level, e.getPos());
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getLevel() instanceof ServerLevel level && e.getPlacedBlock().getLightEmission() > 0) disturb(level, e.getPos());
    }

    /** A block broken or a light set at {@code pos}: in a roost biome with a bat hanging near, the roost wakes. */
    public static int disturb(ServerLevel level, BlockPos pos) {
        if (!level.getBiome(pos).is(ROOSTS)) return 0;
        if (level.getEntitiesOfClass(Bat.class, new AABB(pos).inflate(DISTURB), Bat::isResting).isEmpty()) return 0;
        return wake(level, pos);
    }

    /** Wakes every bat within {@link #FLOCK} of {@code pos} for {@link #AWAKE_TICKS}; returns how many. */
    public static int wake(ServerLevel level, BlockPos pos) {
        long until = level.getGameTime() + AWAKE_TICKS;
        int n = 0;
        for (Bat bat : level.getEntitiesOfClass(Bat.class, new AABB(pos).inflate(FLOCK))) {
            bat.setResting(false);
            bat.getPersistentData().putLong(WOKEN, until);
            n++;
        }
        return n;
    }

    /** Is this bat awake from a disturbed roost now? */
    public static boolean woken(Bat bat) {
        return bat.getPersistentData().getLong(WOKEN) > bat.level().getGameTime();
    }

    /** A woken bat swoops at the nearest player and bites on contact. */
    static final class Swoop extends Goal {
        private static final TargetingConditions PREY = TargetingConditions.forCombat().range(HUNT_RANGE);
        private final Bat bat;
        @Nullable private Player prey;
        private int cooldown;

        Swoop(Bat bat) {
            this.bat = bat;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (!woken(bat) || bat.level().getDifficulty() == Difficulty.PEACEFUL) return false;
            prey = bat.level().getNearestPlayer(PREY, bat);
            return prey != null;
        }

        @Override
        public boolean canContinueToUse() {
            return prey != null && prey.isAlive() && woken(bat) && PREY.test(bat, prey);
        }

        @Override
        public void stop() { prey = null; }

        @Override
        public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void tick() {
            if (prey == null) return;
            Vec3 to = prey.getEyePosition().subtract(0, 0.4, 0).subtract(bat.position());
            if (to.lengthSqr() > 1.0E-4) bat.setDeltaMovement(to.normalize().scale(SWOOP_SPEED));
            if (cooldown > 0) cooldown--;
            if (cooldown == 0 && bat.getBoundingBox().inflate(0.3).intersects(prey.getBoundingBox())) {
                prey.hurt(bat.damageSources().mobAttack(bat), BITE);
                cooldown = BITE_COOLDOWN;
            }
        }
    }
}
