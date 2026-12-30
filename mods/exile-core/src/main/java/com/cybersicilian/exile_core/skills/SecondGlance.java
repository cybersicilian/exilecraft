package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** A sustained look is one observation, even when Jade polls the server repeatedly. */
public final class SecondGlance {
    private SecondGlance() {}
    private record View(ResourceKey<Level> level, UUID character, Object target, long seen, boolean twice) {}
    private static final Map<ServerPlayer,View> CURRENT = new WeakHashMap<>();
    private static final Map<ServerPlayer,View> PREVIOUS = new WeakHashMap<>();
    private static final String KEY = "observation.second_glance";

    static boolean repeat(long elapsed, boolean changed) {
        return elapsed >= 0 && elapsed <= 600 && (changed || elapsed >= 20);
    }

    public static String read(ServerPlayer p, Entity entity, BlockPos pos, boolean explicit) {
        if (!ExileSkills.has(p,KEY)) return null;
        Object target = entity == null ? pos.immutable() : entity.getUUID();
        var character = Characters.id(p);
        var dimension = p.level().dimension();
        long now = p.level().getGameTime();
        View current = CURRENT.get(p);
        boolean same = current != null && current.target.equals(target);
        View last = same ? current : PREVIOUS.get(p);
        boolean repeated = last != null && last.character.equals(character) && last.level == dimension
                && last.target.equals(target) && (same && last.twice && now - last.seen < 20
                || repeat(now-last.seen,!same || explicit));
        if (!same && current != null) PREVIOUS.put(p,current);
        CURRENT.put(p,new View(dimension,character,target,now,repeated));
        if (!repeated) return null;
        return entity == null ? block(p.level().getBlockState(pos)) : creature(entity);
    }

    private static String creature(Entity e) {
        if (e.isInvisible()) return "Invisible";
        if (e.isFullyFrozen()) return "Frozen solid";
        if (e.isOnFire()) return "Burning";
        if (e.isPassenger()) return "Riding " + e.getVehicle().getDisplayName().getString();
        if (e instanceof LivingEntity l) {
            if (!l.getActiveEffects().isEmpty()) return l.getActiveEffects().iterator().next().getEffect().value().getDisplayName().getString();
            if (l.isBaby()) return "Juvenile";
            if (l.getHealth() <= l.getMaxHealth() / 4) return "Gravely wounded";
            if (l.getAttribute(Attributes.MAX_HEALTH) != null
                    && l.getAttributeBaseValue(Attributes.MAX_HEALTH) != l.getMaxHealth()) return "Altered vitality";
            if (l instanceof Mob m && m.isNoAi()) return "Unresponsive";
            if (l instanceof Mob m && m.isLeftHanded()) return "Left-handed";
        }
        return "Nothing unusual";
    }

    private static String block(BlockState state) {
        var normal = state.getBlock().defaultBlockState();
        for (var property : state.getProperties()) {
            if (!Objects.equals(state.getValue(property),normal.getValue(property)))
                return property.getName().replace('_',' ') + " · " + state.getValue(property);
        }
        return "Nothing unusual";
    }
}
