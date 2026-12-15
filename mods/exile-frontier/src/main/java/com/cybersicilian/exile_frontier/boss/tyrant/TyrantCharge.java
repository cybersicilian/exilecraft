package com.cybersicilian.exile_frontier.boss.tyrant;

import com.cybersicilian.exile_frontier.boss.tyrant.ArcTyrantEntity.Blow;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Charged Air (docs/bosses/18-arc-tyrant.md § Phase 3; #3146): every {@link #EVERY} ticks each player in the fight
 * crackles for {@link #TELL}, then an arc jumps between every two charged players within {@link #LINK} blocks. 15% a
 * link, never more than 30% to one player. Spread out. (The Grounding band that keeps you from charging is the Exile
 * Tinkers modifier's to add.)
 */
final class TyrantCharge {
    static final int EVERY = 240, TELL = 40;
    static final double LINK = 6.0;
    static final float PER_LINK = 0.6F, MOST = 1.2F;

    private final ArcTyrantEntity tyrant;
    private int in = EVERY, tell = -1;

    TyrantCharge(ArcTyrantEntity tyrant) {
        this.tyrant = tyrant;
    }

    void tick(ServerLevel level) {
        if (tell >= 0) {
            List<Player> players = tyrant.players(ArcTyrantEntity.PRESENT);
            // a Grounding band means you never charge (#3453): no sparks, no link, no part in anyone else's
            players.removeIf(p -> p instanceof net.minecraft.server.level.ServerPlayer sp
                    && com.cybersicilian.exile_core.body.Grounding.grounded(sp));
            if (tell % 3 == 0) {
                for (Player p : players) {
                    level.sendParticles(TyrantRig.fx(TyrantRig.P_SPARK), p.getX(), p.getY() + 1.0, p.getZ(), 2, 0.3, 0.6, 0.3, 0.02);
                }
            }
            if (tell % 10 == 0) for (Player p : players) TyrantRig.sound(level, p.position(), TyrantRig.S_CHARGE_BUZZ, 1.0F, 1.0F + (TELL - tell) / 40.0F);
            if (--tell < 0) discharge(level, players);
            return;
        }
        if (--in <= 0) {
            in = EVERY;
            tell = TELL;
        }
    }

    private void discharge(ServerLevel level, List<Player> players) {
        Map<UUID, Float> taken = new HashMap<>();
        for (int i = 0; i < players.size(); i++) {
            for (int j = i + 1; j < players.size(); j++) {
                Player a = players.get(i), b = players.get(j);
                if (a.distanceTo(b) > LINK) continue;
                draw(level, a.position().add(0.0, 1.0, 0.0), b.position().add(0.0, 1.0, 0.0));
                for (Player p : new Player[]{a, b}) {
                    float sum = taken.getOrDefault(p.getUUID(), 0.0F);
                    if (sum + PER_LINK > MOST + 1.0E-3) continue;
                    if (tyrant.strike(p, Blow.CHARGE, PER_LINK, p.position(), 0.0)) taken.put(p.getUUID(), sum + PER_LINK);
                }
            }
        }
    }

    private static void draw(ServerLevel level, Vec3 a, Vec3 b) {
        for (int k = 0; k <= 12; k++) {
            Vec3 p = a.lerp(b, k / 12.0);
            level.sendParticles(TyrantRig.ARC, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
        }
    }

    void cancel() {
        tell = -1;
        in = Math.max(in, 80);
    }
}
