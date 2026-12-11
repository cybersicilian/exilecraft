package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * The Echoes' finishers (docs/bosses/finishers.md, row 21), one each, keyed in {@code BossFinishers} by the Echo's
 * entity id. All three let go by the Echo's own verb (slice 2 calls {@code finisher().free()}):
 * <ul>
 *   <li><b>Foreseen</b> (the Fall): it shows the spent player their death three seconds ahead, their ghost falling where
 *       they stand; the ring is the ghost's. Be somewhere else when it lands. Death: "saw it coming, and".</li>
 *   <li><b>Unison</b> (the Chord): it sings the player's note with its own until the two cancel. The group stands
 *       together on the call and the chord breaks.</li>
 *   <li><b>Last Word</b> (the Voice): it speaks the player's name, and the word lands. Strike the first voice before
 *       it finishes.</li>
 * </ul>
 */
public final class EchoFinishers {
    private EchoFinishers() {
    }

    // Each Echo's own four beats (echoes_clips.FINISHERS, #3148): the seize's last frame held, the kill's impact in ticks.
    public static final BossFinisher.Spec FORESEEN = spec(EchoesRig.Echo.FALL, 3.0, 0.0, BossFinisher.Grip.at(0.0, 0.0),
            10, 10); // the dive lands 10 ticks into the kill
    public static final BossFinisher.Spec UNISON = spec(EchoesRig.Echo.CHORD, 4.0, 0.0, BossFinisher.Grip.at(2.0, 1.5),
            10, 60);
    public static final BossFinisher.Spec LAST_WORD = spec(EchoesRig.Echo.VOICE, 2.5, 2.0, BossFinisher.Grip.at(2.0, 1.0),
            8, 25);

    private static BossFinisher.Spec spec(EchoesRig.Echo echo, double ring, double forward, BossFinisher.Grip grip,
            int seizeAt, int killAt) {
        return new BossFinisher.Spec(echo.model, BossFinisher.Rung.LATE, ring, forward, grip,
                new BossFinisher.Clips("finisher_mark", "finisher_seize", seizeAt, "finisher_kill", killAt,
                        "finisher_break"),
                List.of(), (level, at) -> landing(level, at, echo));
    }

    private static void landing(ServerLevel level, Vec3 at, EchoesRig.Echo echo) {
        level.sendParticles(EchoesRig.fx(EchoesRig.P_STARFIRE), at.x, at.y + 1.0, at.z, 30, 0.5, 0.9, 0.5, 0.12);
        level.sendParticles(EchoesRig.fx(EchoesRig.P_RING), at.x, at.y + 0.1, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        BossSound.play(level, at, echo.sound("set_in_sky"), 3.0F, 1.5F);
        BossImpact.shake(level, at, 12.0, 0.4F, 10);
    }
}
