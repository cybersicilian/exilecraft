package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Being chased (#2421), once a second over whatever has you as its mark ({@link MovePerks#chasers}):
 * <ul>
 *   <li><b>Running Away's Not the Fastest</b>: running past an ally (within 2 blocks, while you sprint), your chasers
 *       take them as their mark instead (once every ten seconds).</li>
 *   <li><b>Standing Still's Waiting Game</b>: a chaser that has lost sight of you gives up after three seconds while
 *       you stand still, not the long search it would make.</li>
 * </ul>
 * Bosses keep their mark.
 */
public final class ChasePerks {
    public static final String NOT_THE_FASTEST = "running_away.not_the_fastest", WAITING_GAME = "standing_still.waiting_game";
    static final double PAST = 2;
    static final int HAND_OFF_EVERY = 200, WAIT = 60;

    private ChasePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ChasePerks::onTick);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || !NicheActs.real(p)) return;
        List<Mob> chasers = MovePerks.chasers(p).stream().filter(m -> !m.getType().is(Tags.EntityTypes.BOSSES)).toList();
        if (chasers.isEmpty()) return;
        if (p.isSprinting() && ExileSkills.has(p, NOT_THE_FASTEST)) {
            Player ally = p.level().getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(PAST),
                    a -> a != p && a.isAlive() && !a.isCreative() && !a.isSpectator()).stream().findFirst().orElse(null);
            if (ally != null && NicheActs.rationed(p, "not_the_fastest", HAND_OFF_EVERY)) {
                chasers.forEach(m -> m.setTarget(ally));
                return;
            }
        }
        if (StillnessPerks.stillTicks(p) >= WAIT && ExileSkills.has(p, WAITING_GAME)) {
            for (Mob m : chasers) {
                if (!m.getSensing().hasLineOfSight(p)) m.setTarget(null);
            }
        }
    }
}
