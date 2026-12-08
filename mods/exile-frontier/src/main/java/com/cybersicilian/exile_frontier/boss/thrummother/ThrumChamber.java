package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.GroundArc;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Her side of the Royal Chamber (docs/bosses/04-thrummother.md § Summon and arena, #2580). A queen the Sealed Royal
 * Comb let out fights in her chamber: its smoke pots calm her bees ({@link #smoke}), the Swarming covers the dome's
 * lights ({@link #lights}), her honey swaps royal wax for honeyed wax ({@link #honey}, {@link #patch}), the door fills
 * with soft wax as she wakes ({@link #wake}), and her workers wax over any block placed in the chamber: it cracks at
 * {@link #CRACK} ticks and breaks at {@link #BREAK}, dropping its item ({@link #waxOver}). A queen woken from an egg has
 * no chamber, and all of it does nothing.
 *
 * <p>The geometry (where the pots, door and comb sit round the centre) is {@link RoyalChamber}'s. Honey and the
 * wax-over are {@link FightBlocks.Laid}, saved with her and undone at the fight's end.
 */
final class ThrumChamber {
    /** A lit pot's smoke column, blocks from the pot. */
    static final double SMOKE = 3.0;
    static final int CRACK = 60, BREAK = 100;

    private final ThrummotherEntity queen;
    private boolean on;
    private @Nullable List<BlockPos> lights;
    /** Royal wax her honey ran over: it lasts the fight and turns back at its end. */
    private final FightBlocks.Laid honey = new FightBlocks.Laid((level, pos, early) -> {
        if (level.getBlockState(pos).is(ThrumRegistry.HONEYED_WAX.get())) {
            level.setBlock(pos, ThrumRegistry.ROYAL_WAX.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    });
    /** Placed blocks the workers are waxing over: they show the crack at 60 ticks... */
    private final FightBlocks.Laid crack = new FightBlocks.Laid((level, pos, early) -> {
        if (!early && !level.getBlockState(pos).isAir()) level.destroyBlockProgress(breaker(pos), pos, 6);
        else level.destroyBlockProgress(breaker(pos), pos, -1);
    });
    /** ...and break at 100, the item dropping back. At the fight's end a block still standing stays. */
    private final FightBlocks.Laid wax = new FightBlocks.Laid((level, pos, early) -> {
        level.destroyBlockProgress(breaker(pos), pos, -1);
        if (!early && !level.getBlockState(pos).isAir()) level.destroyBlock(pos, true);
    });

    ThrumChamber(ThrummotherEntity queen) {
        this.queen = queen;
    }

    /** Whether she fights in a Royal Chamber (the comb let her out), not wherever an egg woke her. */
    boolean on() {
        return on;
    }

    /** The comb let her out: from now on she fights in its chamber. */
    void open() {
        on = true;
    }

    private BlockPos centre() {
        return BlockPos.containing(queen.centre());
    }

    /** A crack's id for {@code destroyBlockProgress}: one per block, apart from any entity's. */
    private static int breaker(BlockPos pos) {
        return 0x7E000000 ^ pos.hashCode();
    }

    // ---- smoke ----

    /** Whether a lit pot's smoke column fills {@code at}: no bee but her strikes there, guards don't dart, the curtain parts. */
    boolean smoke(Vec3 at) {
        if (!on) return false;
        BlockPos c = centre();
        if (at.y < c.getY() - 1.0 || at.y > c.getY() + RoyalChamber.DOME) return false;
        for (int spoke : RoyalChamber.POT_SPOKES) {
            BlockPos pot = RoyalChamber.pot(c, spoke);
            if (!ThrumChamberBlocks.SmokePot.lit(queen.level().getBlockState(pot))) continue;
            if (Math.hypot(at.x - (pot.getX() + 0.5), at.z - (pot.getZ() + 0.5)) <= SMOKE) return true;
        }
        return false;
    }

    /** The Fan's wind puts out every lit pot in its cone. */
    void fan(ServerLevel level, GroundArc cone) {
        if (!on) return;
        BlockPos c = centre();
        for (int spoke : RoyalChamber.POT_SPOKES) {
            BlockPos pot = RoyalChamber.pot(c, spoke);
            if (cone.contains(Vec3.atBottomCenterOf(pot))) ThrumChamberBlocks.SmokePot.douse(level, pot);
        }
    }

    // ---- the dome's lights ----

    /** The Swarming covers the dome's lit comb (light 12 to 4), and her end uncovers it. */
    void lights(ServerLevel level, boolean covered) {
        if (!on) return;
        if (lights == null) lights = RoyalChamber.lights(level, centre());
        for (BlockPos p : lights) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof ThrumChamberBlocks.CombLight && s.getValue(ThrumChamberBlocks.CombLight.COVERED) != covered) {
                level.setBlock(p, s.setValue(ThrumChamberBlocks.CombLight.COVERED, covered), Block.UPDATE_ALL);
            }
        }
    }

    // ---- honey ----

    /** Her honey on band {@code band}, spoke {@code spoke} (band 3 only its outer half): the cell's royal wax turns. */
    void honey(ServerLevel level, int band, int spoke) {
        if (!on) return;
        BlockPos c = centre();
        double from = band == 3 ? 10.0 : (band - 1) * ThrumDance.BAND, to = band * ThrumDance.BAND;
        Vec3 mid = Vec3.atBottomCenterOf(c);
        int reach = (int) Math.ceil(to);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double r = Math.hypot(dx, dz);
                if (r < from || r > to) continue;
                BlockPos floor = c.offset(dx, -1, dz);
                if (ThrumDance.spokeOf(mid, Vec3.atBottomCenterOf(floor)) == Math.floorMod(spoke, ThrumDance.SPOKES)) {
                    spread(level, floor);
                }
            }
        }
    }

    /** A charge that ends at the wall bleeds a 3 x 3 patch of honey from the comb there; it stays all fight. */
    void patch(ServerLevel level, Vec3 end) {
        if (!on) return;
        Vec3 c = queen.centre();
        if (Math.hypot(end.x - c.x, end.z - c.z) < ThrummotherEntity.WALL - 3.0) return; // it stopped at a pillar
        BlockPos at = BlockPos.containing(end.x, c.y - 1.0, end.z);
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 0, 1))) spread(level, p.immutable());
        ThrumRig.sound(level, end, "honey", 1.2F, 0.8F);
    }

    private void spread(ServerLevel level, BlockPos floor) {
        if (level.getBlockState(floor).is(ThrumRegistry.ROYAL_WAX.get())) {
            honey.place(level, floor, ThrumRegistry.HONEYED_WAX.get().defaultBlockState(), Long.MAX_VALUE);
        }
    }

    // ---- the door ----

    /** She wakes: the entry tunnel fills with soft wax (Hollow keeps it whole: {@link ThrumChamberEvents}). */
    void wake(ServerLevel level) {
        if (on) door(level, true);
    }

    private void door(ServerLevel level, boolean shut) {
        BlockState soft = ThrumRegistry.SOFT_WAX.get().defaultBlockState();
        for (BlockPos p : RoyalChamber.door(centre())) {
            BlockState s = level.getBlockState(p);
            if (shut && (s.isAir() || s.canBeReplaced())) level.setBlock(p, soft, Block.UPDATE_ALL);
            else if (!shut && s.is(ThrumRegistry.SOFT_WAX.get())) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** Whether {@code pos} is one of her door's cells. */
    boolean isDoor(BlockPos pos) {
        return on && RoyalChamber.door(centre()).contains(pos);
    }

    // ---- placed blocks ----

    /** Whether {@code pos} is inside her chamber (radius 16, floor to dome): placed blocks there are waxed over. */
    boolean inside(BlockPos pos) {
        if (!on) return false;
        BlockPos c = centre();
        return Math.hypot(pos.getX() - c.getX(), pos.getZ() - c.getZ()) <= ThrummotherEntity.WALL
                && pos.getY() >= c.getY() && pos.getY() <= c.getY() + RoyalChamber.DOME;
    }

    /** A block placed in the chamber during the fight: it cracks at 60 ticks and breaks at 100, the item dropping. */
    void waxOver(Level level, BlockPos pos) {
        long now = level.getGameTime();
        crack.lay(pos, now + CRACK);
        wax.lay(pos, now + BREAK);
    }

    /** Server, every tick of the fight. */
    void tick(ServerLevel level) {
        crack.tick(level);
        wax.tick(level);
        if (!wax.isEmpty() && queen.tickCount % 10 == 0) { // the workers crawl over what's being waxed
            for (BlockPos p : wax.positions()) {
                level.sendParticles(ThrumRig.WAX_DUST, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.4, 0.4, 0.4, 0.0);
            }
        }
    }

    /**
     * The fight is over (she fell, reset, or was discarded): the honey turns back to royal wax, the door opens, the
     * lights uncover, the workers stop, and the comb seals again so the knife can wake her another day.
     */
    void end(ServerLevel level) {
        if (!on) return;
        honey.undoAll(level);
        crack.undoAll(level);
        wax.undoAll(level);
        door(level, false);
        lights(level, false);
        ThrumChamberBlocks.SealedComb.seal(level, RoyalChamber.comb(centre()));
    }

    void save(CompoundTag tag) {
        tag.putBoolean("Chamber", on);
        honey.save(tag, "ChamberHoney");
        wax.save(tag, "ChamberWax");
    }

    void load(CompoundTag tag) {
        on = tag.getBoolean("Chamber");
        honey.load(tag, "ChamberHoney");
        wax.load(tag, "ChamberWax");
        List<BlockPos> waxing = new ArrayList<>(wax.positions()); // a crack shows again where a block is still waxing
        long now = queen.level().getGameTime();
        for (BlockPos p : waxing) crack.lay(p, now);
    }
}
