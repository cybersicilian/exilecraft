package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The honey on her floor (docs/bosses/04-thrummother.md § The memorable moment, § Resonance modes; #2581). In the
 * Swarming the royal comb splits and honey pours round band 4 both ways from spoke 0, one spoke every 10 ticks each
 * way, the fronts meeting at spoke 6; a Dissonant world's Cluster floods band 3's outer half (radius 10 to 12) too.
 * Honey works as a vanilla honey block does: it slows you to {@link #SLOW} of your speed and you can't jump, and it
 * never hurts. The Fan's wind can't move anyone it holds.
 *
 * <p>It is a state of the dial first. In the Royal Chamber (#2580) the same cells swap royal wax for honeyed wax
 * ({@link ThrumChamber#honey}), and the block itself holds you, as a honey block does; a queen woken from an egg floods
 * no one's floor, and there its hold is two transient attribute modifiers, taken off as you leave it and when she dies
 * or resets. Honeyed wax holds anyone on it either way, a charge's patch included ({@link #holds}).
 */
final class ThrumFlood {
    /** Honey's hold: a honey block's 0.4 of your speed, and no jump. */
    static final double SLOW = 0.4;
    private static final ResourceLocation HELD = ExileFrontier.id("thrum_honey");
    private static final double BAND_THREE_FROM = 10.0;

    private final ThrummotherEntity queen;
    /** Flooded cells, a spoke mask per band (bands 3 and 4). */
    private final int[] flooded = new int[ThrumDance.BANDS + 1];
    private final Set<UUID> held = new HashSet<>();

    ThrumFlood(ThrummotherEntity queen) {
        this.queen = queen;
    }

    /** Floods band {@code band} on {@code spoke} (band 3 only its outer half); in her chamber, its royal wax turns. */
    void flood(ServerLevel level, int band, int spoke) {
        flooded[band] |= 1 << Math.floorMod(spoke, ThrumDance.SPOKES);
        queen.chamber().honey(level, band, spoke);
    }

    boolean flooded(int band, int spoke) {
        return (flooded[band] & 1 << Math.floorMod(spoke, ThrumDance.SPOKES)) != 0;
    }

    /** Whether honey holds {@code at}: honeyed wax underfoot, or a flooded cell of the dial. */
    boolean holds(Vec3 at) {
        if (queen.level().getBlockState(BlockPos.containing(at.x, at.y - 0.2, at.z)).is(ThrumRegistry.HONEYED_WAX.get())) {
            return true;
        }
        Vec3 c = queen.centre();
        double r = Math.hypot(at.x - c.x, at.z - c.z);
        if (r > ThrummotherEntity.WALL || Math.abs(at.y - c.y) > 1.5) return false;
        int band = ThrumDance.bandOf(c, at);
        if (band < 3 || band == 3 && r < BAND_THREE_FROM) return false;
        return flooded(band, ThrumDance.spokeOf(c, at));
    }

    /** Server, every tick: honey takes hold of whoever stands in it and lets go of whoever left; it glistens. */
    void tick(ServerLevel level) {
        boolean any = false;
        for (int m : flooded) any |= m != 0;
        if (!any && held.isEmpty()) return;
        boolean chamber = queen.chamber().on(); // there the honeyed wax holds you itself
        for (Player p : queen.players(ThrummotherEntity.PRESENT)) {
            boolean in = !chamber && holds(p.position());
            if (in && held.add(p.getUUID())) hold(p, true);
            else if (!in && held.remove(p.getUUID())) hold(p, false);
        }
        held.removeIf(id -> { // gone from the chamber: let go
            Player p = level.getPlayerByUUID(id);
            if (p != null && p.distanceTo(queen) <= ThrummotherEntity.PRESENT) return false;
            if (p != null) hold(p, false);
            return true;
        });
        if (queen.tickCount % 10 == 0) glisten(level);
    }

    private void glisten(ServerLevel level) {
        Vec3 c = queen.centre();
        for (int band = 3; band <= ThrumDance.BANDS; band++) {
            for (int s = 0; s < ThrumDance.SPOKES; s++) {
                if (!flooded(band, s)) continue;
                double r = band == 3 ? 11.0 : 14.0;
                Vec3 at = c.add(ThrumDance.along(s).scale(r));
                level.sendParticles(ThrumRig.fx(ThrumRig.P_HONEY), at.x, at.y + 0.1, at.z, 3, 1.5, 0.0, 1.5, 0.0);
            }
        }
    }

    private static void hold(Player p, boolean on) {
        modify(p.getAttribute(Attributes.MOVEMENT_SPEED), on, SLOW - 1.0);
        modify(p.getAttribute(Attributes.JUMP_STRENGTH), on, -1.0);
    }

    private static void modify(AttributeInstance attribute, boolean on, double by) {
        if (attribute == null) return;
        attribute.removeModifier(HELD);
        if (on) attribute.addTransientModifier(new AttributeModifier(HELD, by, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** The honey drains and lets everyone go: her death, her reset. */
    void dry(ServerLevel level) {
        for (UUID id : held) {
            Player p = level.getPlayerByUUID(id);
            if (p != null) hold(p, false);
        }
        held.clear();
        Arrays.fill(flooded, 0);
    }

    void save(CompoundTag tag) {
        tag.putIntArray("Honey", flooded);
    }

    void load(CompoundTag tag) {
        int[] saved = tag.getIntArray("Honey");
        System.arraycopy(saved, 0, flooded, 0, Math.min(saved.length, flooded.length));
    }
}
