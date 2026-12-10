package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile.rules.defence.Front;
import com.cybersicilian.exile.rules.defence.RaidRole;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.raid.Raider;

/**
 * What the raiders read of a town, as the post shows it (#1908): the hook a raid mod fills. The Command Post depends on
 * no raid mod; Exile Legends installs its {@code WallSurvey} reading and its invader test here when both are loaded
 * ({@code raids/defence/PostSurvey}). Without one the weak points layer stays empty and the prep list shows only what
 * the post reads itself.
 */
public final class Defences {
    /**
     * One town's edge as its raiders read it. {@code first} is side 0's bearing (radians, 0 east); {@code fronts} and
     * {@code barriers} (blocks from the centre to each side's barrier, -1 for none) run round from it; {@code side} is
     * where the next wave strikes (-1 unknown); {@code named} the roles a herald or the night's waves bring (empty when
     * nobody is coming); {@code aims} the spot each role on the strike side goes for; {@code openStores} the town's
     * stores outside strongboxes and {@code burningRoofs} roof blocks a fire-thrower can light; {@code landings} the
     * landing points open on its shore, {@code bareGround} the bare ground an erupter can burst up through and
     * {@code outranged} the sides whose bombard stand-off no gun reaches (#1946; {@code Readiness.UNREAD} for unread).
     */
    public record Survey(double first, List<Front> fronts, List<Integer> barriers, int side, Set<RaidRole> named, boolean heralded,
                         Map<RaidRole, BlockPos> aims, List<BlockPos> turrets, int openStores, int burningRoofs,
                         int landings, int bareGround, int outranged) {
    }

    /** Reads a town's edge round {@code center}. */
    public interface Surveyor {
        Optional<Survey> survey(ServerLevel level, BlockPos center, UUID town);
    }

    /** What a raid mod makes of a bell a player rang by hand, arrow or wire (#1912): a lure for its next wave. */
    public interface Lure {
        void rung(ServerLevel level, BlockPos bell, UUID town);
    }

    private static Surveyor surveyor = (level, center, town) -> Optional.empty();
    private static Lure lure = (level, bell, town) -> {
    };
    /** Vanilla raiders in a raid until a raid mod says who else is coming. */
    private static Predicate<Entity> invaders = e -> e instanceof Raider r && r.hasActiveRaid();

    private Defences() {
    }

    /** Called once by the raid mod at load. */
    public static void install(Surveyor s, Predicate<Entity> invader) {
        surveyor = s;
        invaders = invader;
    }

    /** Called once by the raid mod at load: what a bell rung as a lure does to its waves. */
    public static void installLure(Lure l) {
        lure = l;
    }

    /** The bell at {@code bell} in {@code town} was rung as a lure. */
    public static void lure(ServerLevel level, BlockPos bell, UUID town) {
        lure.rung(level, bell, town);
    }

    public static Optional<Survey> survey(ServerLevel level, BlockPos center, UUID town) {
        return surveyor.survey(level, center, town);
    }

    /** Whether {@code e} came to raid: what a guard rings the bell for and what the bell lights up. */
    public static boolean invader(Entity e) {
        return e.isAlive() && invaders.test(e);
    }
}
