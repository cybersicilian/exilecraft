package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.FightBlocks;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Kaplan's three actors and the arena's voice, kept together (docs/bosses/23-kaplan.md § Attacks: three actors at
 * once; #1942, not compiled). He is too big to do one thing at a time: the {@link KaplanAxe Axe} (ember lanes, wedges
 * and footprints), the {@link KaplanHand Hand} (black shadows, from phase 2) and the {@link KaplanClamp Clamp} (smoke
 * and coal) each ask the AttackDirector as an actor of their own, with one tell slot each, and the Pit's {@link
 * GapSpouts gaps} are a fourth (from phase 3). Across them the director lands at most two blows on any one player in
 * thirty ticks. This also holds what the actors share: the tells that don't hold his feet ({@link KaplanTells}), what
 * burns on the floor ({@link KaplanEmbers}), the fire cages, the colliers, the blocks players placed that char, and Dissonant's {@link KaplanKiln Kiln}.
 */
final class KaplanActors {
    static final String AXE = "axe", HAND = "hand", CLAMP = "clamp", ARENA = "arena";
    /** Ticks a block placed on his floor lasts before it crumbles. */
    static final int CHAR = 100;

    private final KaplanEntity him;
    final KaplanTells tells = new KaplanTells();
    final KaplanEmbers embers;
    final KaplanAxe axe;
    final KaplanHand hand;
    final KaplanClamp clamp;
    final GapSpouts spouts;
    final KaplanCages cages;
    final KaplanAdds adds;
    /** Dissonant's Kiln: the bays his Ember Wake sets alight (real fire), and the fight floor held fireproof. */
    final KaplanKiln kiln;
    /** Blocks players placed on the Span, the dais or over the Pit: each chars at once and crumbles. */
    final FightBlocks.Laid charred = new FightBlocks.Laid(KaplanChar::crumble);

    KaplanActors(KaplanEntity him) {
        this.him = him;
        embers = new KaplanEmbers(him);
        axe = new KaplanAxe(him);
        hand = new KaplanHand(him);
        clamp = new KaplanClamp(him);
        spouts = new GapSpouts(him);
        cages = new KaplanCages(him);
        adds = new KaplanAdds(him);
        kiln = new KaplanKiln(him);
    }

    /** A share of an on-band player's health, as damage. */
    static float share(float share) {
        return (float) (KaplanEntity.BAND * share);
    }

    /** Asks the director for {@code actor}'s one slot, for a tell landing in {@code tell} ticks on {@code target} (null: the floor). */
    boolean admit(String actor, @Nullable Player target, int tell) {
        return him.director().admit(actor, target == null ? null : target.getUUID(), him.level().getGameTime(), tell);
    }

    /** Everyone in the fight: alive on the fight floor, and not held out of it by the ash hoist. */
    List<Player> players(ServerLevel level) {
        return level.getEntitiesOfClass(Player.class, him.arena().floor(),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative() && !him.hoist().hauling(p));
    }

    /** The {@code count} players farthest from his feet, farthest first. */
    List<Player> farthest(ServerLevel level, int count) {
        Vec3 feet = him.feetAt();
        return players(level).stream().sorted(Comparator.comparingDouble((Player p) -> -p.distanceToSqr(feet)))
                .limit(Math.max(0, count)).toList();
    }

    /** His Span's keys. */
    List<SpanKey> keys(ServerLevel level) {
        return level.getEntitiesOfClass(SpanKey.class, him.arena().overSpan().inflate(2.0), k -> k.heldBy(him) && !k.isRemoved());
    }

    /**
     * A clear cell of the deck near {@code near}: on a standing bay, clear of anything burning, off the footprints and
     * away from the edges. A held player is always thrown onto one; with no bay to stand on, the landing.
     */
    Vec3 clearCell(ServerLevel level, Vec3 near) {
        KaplanArena arena = him.arena();
        int from = arena.nearestBay(near.z);
        for (int d = 0; d < KaplanArena.BAYS; d++) {
            for (int bay : new int[] {from - d, from + d}) {
                if (!him.bays().standing(bay) || him.bays().state(bay) == SpanBays.Bay.CREAKING) continue;
                for (double dx : new double[] {10.0, -10.0, 0.0, 12.0, -12.0}) {
                    for (double dz : new double[] {0.0, 3.0, -3.0}) {
                        Vec3 at = arena.onBay(bay, dx, dz);
                        boolean underFoot = Math.abs(dx) < 9.0 && him.stride().feetOn(bay) > 0;
                        if (!underFoot && !embers.burning(at)) return at;
                    }
                }
            }
        }
        return arena.landing();
    }

    /** Server, every tick the fight is on, whatever he is doing: what flies lands, what burns burns. */
    void always(ServerLevel level) {
        tells.tick(level);
        embers.tick(level);
        spouts.tick(level);
        adds.tick(level);
        charred.tick(level);
        kiln.tick(level);
        if (him.clampActs()) clamp.tick(level);
    }

    /** Server, each tick he is on his feet and free: the Axe and the Hand take their turns. */
    void onFeet(ServerLevel level, @Nullable Player target) {
        axe.tick(level, target);
        hand.tick(level, target);
    }

    /** His feet are taken from under him (brought low, a Fall): the Axe's and the Hand's blows are lost. */
    void drop() {
        axe.reset();
        hand.reset();
    }

    /** A leash reset or his death: nothing is left in flight or burning; at a reset the cages and clamps are whole again. */
    void reset(ServerLevel level, boolean wipe) {
        him.director().clear();
        drop();
        clamp.reset();
        spouts.reset();
        tells.clear();
        embers.clear();
        kiln.clear(level);
        charred.undoAll(level);
        cages.restoreAll(level);
        adds.reset(level, wipe);
    }

    void settle(ServerLevel level, KaplanArena arena) {
        cages.settle(level, arena);
    }

    /** A block was placed on his floor: it chars, and crumbles {@link #CHAR} ticks on. */
    void placed(ServerLevel level, BlockPos pos) {
        charred.lay(pos, level.getGameTime() + CHAR);
        KaplanChar.scorch(level, pos);
    }

    /** The chains set timber back in {@code box}: whatever a player had placed there is the bay's own block now. */
    void relaid(net.minecraft.world.level.levelgen.structure.BoundingBox box) {
        for (BlockPos p : List.copyOf(charred.positions())) {
            if (box.isInside(p)) charred.forget(p);
        }
    }

    void save(CompoundTag tag) {
        tag.put("Cages", cages.save());
        tag.put("Adds", adds.save());
        charred.save(tag, "Charred");
        kiln.save(tag);
    }

    void load(CompoundTag tag, KaplanArena arena, HolderGetter<Block> blocks) {
        cages.load(tag.getCompound("Cages"), arena, blocks);
        adds.load(tag.getCompound("Adds"));
        charred.load(tag, "Charred");
        kiln.load(tag);
    }
}
