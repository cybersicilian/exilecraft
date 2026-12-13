package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * How the Hollow Star's blows land (docs/bosses/20-hollow-star.md, "Attacks"): each a share of the player's health,
 * under hit grace (10 ticks after a hit, 20 after a knockdown, shell contact on its own 40), and a knockdown drops the
 * star they carry.
 */
final class HollowStrikes {
    static final int GRACE = 10, KNOCK_GRACE = 20, SHELL_GRACE = 40;

    private final HollowStarEntity star;
    private final Map<UUID, Long> grace = new HashMap<>();
    private final Map<UUID, Long> shellGrace = new HashMap<>();

    HollowStrikes(HollowStarEntity star) {
        this.star = star;
    }

    /** {@code share} of {@code p}'s health as damage type {@code hollow_star_<type>}; true if it landed. */
    boolean hit(ServerLevel level, Player p, float share, String type) {
        return land(level, p, share, type, grace, GRACE, null, 0.0);
    }

    /** A knockdown: as {@link #hit}, then pushed {@code blocks} away from {@code from}, dropping their star. */
    boolean knock(ServerLevel level, Player p, float share, String type, Vec3 from, double blocks) {
        return land(level, p, share, type, grace, KNOCK_GRACE, from, blocks);
    }

    /** Shell contact, on its own grace. */
    boolean shell(ServerLevel level, Player p, float share, Vec3 from, double blocks) {
        return land(level, p, share, "shell", shellGrace, SHELL_GRACE, from, blocks);
    }

    private boolean land(ServerLevel level, Player p, float share, String type, Map<UUID, Long> book, int ticks,
            Vec3 from, double blocks) {
        long now = level.getGameTime();
        Long until = book.get(p.getUUID());
        if (until != null && until > now) return false;
        book.put(p.getUUID(), now + ticks);
        p.hurt(damage(type), p.getMaxHealth() * share);
        if (from != null) {
            Vec3 away = new Vec3(p.getX() - from.x, 0.0, p.getZ() - from.z);
            away = away.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : away.normalize();
            double v = Math.sqrt(blocks) * 0.42; // about {@code blocks} out over a short hop
            p.push(away.x * v, 0.35, away.z * v);
            p.hurtMarked = true;
            star.hoard().dropFrom(p);
        }
        return true;
    }

    /** Nothing of the Star's lands on {@code p} for {@code ticks} (set down by the Underdraw). */
    void shield(ServerLevel level, Player p, int ticks) {
        long until = level.getGameTime() + ticks;
        grace.merge(p.getUUID(), until, Math::max);
        shellGrace.merge(p.getUUID(), until, Math::max);
    }

    DamageSource damage(String type) {
        ResourceKey<DamageType> key = ResourceKey.create(Registries.DAMAGE_TYPE, ExileFrontier.id("hollow_star_" + type));
        return new DamageSource(star.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(key), star);
    }
}
