package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile_core.ExileCore;
import java.lang.ref.WeakReference;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * Ordinary mobs scale with the players near them (Ian's card, 2026-12-06; docs/progression/balance.md § Multiplayer,
 * #2476): at a natural spawn of a monster, the players within {@link PartyScaling#RADIUS} blocks are counted (capped at
 * four) and the mob gets {@link Scaling#partyMobHealth} times its health, as a saved modifier, and
 * {@link Scaling#partyMobJoiners} more of its kind join it beside it. Damage is not scaled. Counted at spawn only, so a
 * party's mob stays a party's mob. Bosses scale on their own ({@link PartyScaling}); world generation's creatures
 * (spawned off the server thread) and spawners are left alone.
 */
public final class PartyMobs {
    public static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "party_mob_health");
    private PartyMobs() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(PartyMobs::onSpawn);
    }

    private static void onSpawn(FinalizeSpawnEvent event) {
        Mob mob = event.getEntity();
        MobSpawnType type = event.getSpawnType();
        if (type != MobSpawnType.NATURAL && type != MobSpawnType.PATROL && type != MobSpawnType.REINFORCEMENT) return;
        if (mob.getType().getCategory() != MobCategory.MONSTER || mob.getType().is(PartyScaling.SCALED)) return;
        ServerLevel level = event.getLevel().getLevel();
        int players = atSpawn(event);
        if (players <= 1) return;
        scale(mob, Scaling.partyMobHealth(players));
        if (type == MobSpawnType.REINFORCEMENT) return;   // joiners (and a zombie's own reinforcements) call in none
        int joiners = Scaling.partyMobJoiners(players, mob.getRandom().nextDouble());
        if (joiners > 0) {
            BlockPos at = mob.blockPosition();
            EntityType<?> kind = mob.getType();
            level.getServer().execute(() -> join(level, kind, at, joiners));   // after this spawn settles
        }
    }

    /**
     * Apotheosis' elite chance for a mob spawning here (#2484, compat mixin {@code apotheosis.EliteChanceMixin}): plus
     * {@link Scaling#PARTY_ELITE_CHANCE} per extra player near, for the same spawns and mobs the party's health counts.
     */
    public static float eliteChance(float chance, FinalizeSpawnEvent event) {
        Mob mob = event.getEntity();
        MobSpawnType type = event.getSpawnType();
        if (type != MobSpawnType.NATURAL && type != MobSpawnType.PATROL) return chance;
        if (mob.getType().getCategory() != MobCategory.MONSTER || mob.getType().is(PartyScaling.SCALED)) return chance;
        int players = atSpawn(event);
        return players <= 1 ? chance : (float) Scaling.partyEliteChance(chance, players);
    }

    // Apotheosis and our listener can run in either order. Share only this exact event at this
    // position. Nested spawns just evict the entry. Never retain the mob or level after dispatch.
    private static WeakReference<FinalizeSpawnEvent> lastSpawn = new WeakReference<>(null);
    private static Vec3 lastPosition;
    private static int lastCount;

    private static int atSpawn(FinalizeSpawnEvent event) {
        ServerLevel level = event.getLevel().getLevel();
        Vec3 at = event.getEntity().position();
        if (!level.getServer().isSameThread() || event.getSpawnType() == MobSpawnType.REINFORCEMENT)
            return playersNear(level, at.x, at.y, at.z);
        if (lastSpawn.get() == event && at.equals(lastPosition)) return lastCount;
        int count = playersNear(level, at.x, at.y, at.z);
        lastSpawn = new WeakReference<>(event);
        lastPosition = at;
        lastCount = count;
        return count;
    }

    /** Players alive and in play within the radius of a point. */
    public static int playersNear(ServerLevel level, double x, double y, double z) {
        double r = PartyScaling.RADIUS;
        return playersIn(level, new AABB(x - r, y - r, z - r, x + r, y + r, z + r));
    }

    /** Use the level's live roster for ordinary parties. Keep the spatial index for large
     * populations and off-thread callers. Intersect hitboxes, just as the spatial query does. */
    static int playersIn(ServerLevel level, AABB bounds) {
        if (!level.getServer().isSameThread() || level.players().size() > 64)
            return level.getEntitiesOfClass(Player.class, bounds, p -> p.isAlive() && !p.isSpectator()).size();
        int count = 0;
        var players = level.players();
        for (int i = 0; i < players.size(); i++) {
            Player p = players.get(i);
            if (bounds.intersects(p.getBoundingBox()) && p.isAlive() && !p.isSpectator()) count++;
        }
        return count;
    }

    /** Sets the mob's party health factor and fills it to the new maximum (it has just spawned). */
    public static void scale(Mob mob, double factor) {
        AttributeInstance hp = mob.getAttribute(Attributes.MAX_HEALTH);
        if (hp == null || factor <= 1) return;
        hp.addOrReplacePermanentModifier(new AttributeModifier(MODIFIER, factor - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        mob.setHealth(mob.getMaxHealth());
    }

    /** Spawns the joiners beside the first, as reinforcements, so they are scaled but call in none of their own. */
    private static void join(ServerLevel level, EntityType<?> kind, BlockPos at, int count) {
        for (int i = 0; i < count; i++) {
            BlockPos near = at.offset(level.random.nextInt(5) - 2, 0, level.random.nextInt(5) - 2);
            if (!level.getBlockState(near).isAir() || !level.getBlockState(near.above()).isAir()) near = at;
            kind.spawn(level, near, MobSpawnType.REINFORCEMENT);
        }
    }
}
