package com.hbm.ntm.missile;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.StrikeGuard;
import com.hbm.ntm.nuke.NukeDevice;
import com.hbm.ntm.nuke.NukeKind;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * What a strategic missile carries (docs/plans/hbm-port.md § 2.3, #2528). NTM's missile tiers are not ported: the
 * conventional payloads are Superb Warfare's warheads, matched by the item tags {@code hbm:warheads/<id>} (its
 * {@code he_head}, {@code cm_head}, {@code wp_head}, {@code ap_head}); the nuclear payloads are slice 5's cores, on the
 * crater engine; the EMP warhead is the port's own ({@link Emp}). Every one asks the pack's {@link StrikeGuard} first:
 * a forbidden target fizzles.
 */
public enum Warhead {
    /** High explosive: one big blast. */
    HE,
    /** Cluster munitions: bomblets over a wide patch. */
    CLUSTER,
    /** White phosphorus: a blast that sets the patch burning. */
    INCENDIARY,
    /** Armour piercing: bores down before it bursts (bunkers, vaults). */
    PENETRATOR,
    /** An HEU slug: the gun-type crater. */
    GUN_TYPE,
    /** A plutonium pit: the implosion crater. */
    IMPLOSION,
    /** FE machines and wires in its radius stop for two minutes. */
    EMP;

    public final TagKey<Item> tag = TagKey.create(Registries.ITEM, HbmNtm.id("warheads/" + id()));

    public String id() { return name().toLowerCase(Locale.ROOT); }

    /** The warhead {@code stack} is, or {@code null}. */
    public static @Nullable Warhead of(ItemStack stack) {
        if (stack.isEmpty()) return null;
        for (Warhead w : values()) if (stack.is(w.tag)) return w;
        return null;
    }

    public static Warhead byId(String id) {
        for (Warhead w : values()) if (w.id().equals(id)) return w;
        return HE;
    }

    /** Sets it off at {@code at} (the ground under the impact). False when the guard forbids the target. */
    public boolean strike(ServerLevel level, BlockPos at, @Nullable UUID owner) {
        StrikeGuard guard = StrikeGuard.get();
        if (this == GUN_TYPE || this == IMPLOSION) {
            return NukeDevice.strike(level, at, this == GUN_TYPE ? NukeKind.GUN_TYPE : NukeKind.IMPLOSION, owner, 0);
        }
        if (guard.forbids(level, at)) return false;
        double x = at.getX() + 0.5, y = at.getY() + 0.5, z = at.getZ() + 0.5;
        RandomSource r = level.random;
        switch (this) {
            case HE -> level.explode(null, x, y, z, 8f, Level.ExplosionInteraction.TNT);
            case CLUSTER -> {
                for (int i = 0; i < 10; i++) {
                    double dx = (r.nextDouble() - 0.5) * 24, dz = (r.nextDouble() - 0.5) * 24;
                    level.explode(null, x + dx, y + 1, z + dz, 3f, Level.ExplosionInteraction.TNT);
                }
            }
            case INCENDIARY -> {
                level.explode(null, x, y, z, 4f, true, Level.ExplosionInteraction.TNT);
                for (int i = 0; i < 6; i++) {
                    double dx = (r.nextDouble() - 0.5) * 14, dz = (r.nextDouble() - 0.5) * 14;
                    level.explode(null, x + dx, y + 1, z + dz, 1.5f, true, Level.ExplosionInteraction.TNT);
                }
            }
            case PENETRATOR -> {
                for (int d = 0; d <= 12; d += 3) level.explode(null, x, y - d, z, 4f, Level.ExplosionInteraction.TNT);
            }
            case EMP -> Emp.pulse(level, at);
            default -> { }
        }
        guard.struck(level, at, owner, "missile_" + id());
        return true;
    }

    /** Chunks round the impact that stay loaded while the warhead works: a crater's reach, else the impact's own. */
    int reachChunks() {
        return switch (this) {
            case GUN_TYPE -> (NukeKind.GUN_TYPE.radius >> 4) + 1;
            case IMPLOSION -> (NukeKind.IMPLOSION.radius >> 4) + 1;
            case EMP -> (Emp.RADIUS >> 4) + 1;
            default -> 1;
        };
    }
}
