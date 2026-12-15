package com.cybersicilian.exile_frontier.boss.concord;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Muster Yard's plan (docs/bosses/25-concord-engine.md § Summon and arena, #2074), as
 * {@code tools/structures/muster_yard.py} builds it: a round sunken yard {@link #HALF} blocks to its wall, its floor
 * {@link #DEEP} below the land, the cradle in the middle and the muster dais at its head. The floor is three thirds,
 * each an engine's own ground: the spoil third straight ahead of the dais (the Leviathan's), the work third to the
 * dais's right hand (the Foreman's) and the flight third to its left (the Harrier's), a bay in the wall at the middle
 * of each. The stall line is the yard's rim, {@link #RIM} over the floor.
 *
 * <p>The yard is read off its dais: the dais faces the yard, {@link #DAIS} blocks from the cradle's middle, and that
 * facing says which way the jigsaw turned the template. The generator mirrors these figures; change both together.
 */
public final class ConcordYard {
    /** The floor's radius, how far it is sunk, and the stall line over the floor. */
    public static final int HALF = 36, DEEP = 12;
    public static final double RIM = 24.0;
    /** The dais stands this many blocks from the cradle's middle, against the wall. */
    public static final int DAIS = HALF - 1;
    /** The cradle's ring, 11 across; an engine's place in its third, and its bay's mouth, from the middle. */
    public static final double CRADLE = 5.5, GROUND = 20.0, BAY = HALF - 3.0;
    /** The template's size and where the cradle's middle (its floor's first air layer) sits in it (muster_yard.py). */
    static final int SIZE = 2 * (HALF + 14) + 1, MIDDLE = HALF + 14, FLOOR = 2;

    /** The three thirds of the floor, each an engine's own ground. */
    public enum Third {
        /** Spoil over plate, diggable, the bait hooks: straight ahead of the dais. */
        SPOIL(0.0),
        /** Sand over range stone, girder stacks and gantry frames: to the dais's right. */
        WORK(120.0),
        /** The stepped galleries, the heat vents and the beacon mast: to the dais's left. */
        FLIGHT(-120.0);

        /** Degrees clockwise from straight ahead of the dais to its middle. */
        final double bearing;

        Third(double bearing) {
            this.bearing = bearing;
        }
    }

    private final Vec3 middle;
    private final Direction ahead;

    /** The yard whose cradle's middle (on its floor) is {@code middle}, lying {@code ahead} of its dais. */
    public ConcordYard(Vec3 middle, Direction ahead) {
        this.middle = middle;
        this.ahead = ahead;
    }

    /** The yard whose dais stands at {@code dais}, facing {@code facing} into it. */
    public static ConcordYard ofDais(BlockPos dais, Direction facing) {
        return new ConcordYard(Vec3.atBottomCenterOf(dais.relative(facing, DAIS)), facing);
    }

    public Vec3 middle() {
        return middle;
    }

    public Direction ahead() {
        return ahead;
    }

    /** Straight ahead of the dais, flat and unit. */
    public Vec3 aheadWay() {
        return new Vec3(ahead.getStepX(), 0.0, ahead.getStepZ());
    }

    /** Degrees clockwise (from above) from straight ahead of the dais to {@code at}, -180 to 180. */
    public double bearing(Vec3 at) {
        double dx = at.x - middle.x, dz = at.z - middle.z;
        double ax = ahead.getStepX(), az = ahead.getStepZ();
        double fore = dx * ax + dz * az, right = dx * -az + dz * ax;
        return Math.toDegrees(Math.atan2(right, fore));
    }

    /** The third {@code at} stands in. */
    public Third third(Vec3 at) {
        double b = bearing(at);
        if (Math.abs(b) <= 60.0) return Third.SPOIL;
        return b > 0.0 ? Third.WORK : Third.FLIGHT;
    }

    /** The point {@code out} blocks from the middle along {@code third}'s middle, on the floor. */
    public Vec3 along(Third third, double out) {
        double a = Math.toRadians(third.bearing);
        double ax = ahead.getStepX(), az = ahead.getStepZ();
        double fore = Math.cos(a) * out, right = Math.sin(a) * out;
        return new Vec3(middle.x + ax * fore - az * right, middle.y, middle.z + az * fore + ax * right);
    }

    /** An engine's place on its own ground, and the mouth of its bay. */
    public Vec3 ground(Third third) {
        return along(third, GROUND);
    }

    public Vec3 bay(Third third) {
        return along(third, BAY);
    }

    /** How far {@code at} is from the cradle's middle, flat. */
    public double out(Vec3 at) {
        double dx = at.x - middle.x, dz = at.z - middle.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Inside the yard's wall, from under its floor to far over its rim: who is in the fight and whose blows land. */
    public boolean holds(Vec3 at) {
        return out(at) <= HALF + 1.5 && at.y >= middle.y - 6.0 && at.y <= middle.y + 96.0;
    }

    /** Over the rim: above the stall line. */
    public boolean overRim(Vec3 at) {
        return at.y > middle.y + RIM;
    }

    /** The turn that takes the template (its dais facing east) to this yard. */
    private Rotation turn() {
        return switch (ahead) {
            case SOUTH -> Rotation.CLOCKWISE_90;
            case WEST -> Rotation.CLOCKWISE_180;
            case NORTH -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /**
     * Puts the yard back as it was built (the empty-yard reset, and a won fight): trenches filled, stacks, frames,
     * galleries and bait hooks whole. The template is laid again over itself; blocks players set in the yard go with
     * it, as loose spoil does. False where the template is not to be had.
     */
    public boolean restore(ServerLevel level) {
        Optional<StructureTemplate> found = level.getStructureManager().get(ExileFrontier.id("muster_yard"));
        if (found.isEmpty()) return false;
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(turn()).setIgnoreEntities(true);
        BlockPos centre = BlockPos.containing(middle);
        BlockPos origin = centre.subtract(StructureTemplate.calculateRelativePosition(settings, new BlockPos(MIDDLE, FLOOR, MIDDLE)));
        return found.get().placeInWorld(level, origin, origin, settings, level.getRandom(), 2);
    }

    public void save(CompoundTag tag) {
        CompoundTag t = new CompoundTag();
        t.putDouble("X", middle.x);
        t.putDouble("Y", middle.y);
        t.putDouble("Z", middle.z);
        t.putInt("Ahead", ahead.get2DDataValue());
        tag.put("ConcordYard", t);
    }

    public static @Nullable ConcordYard load(CompoundTag tag) {
        if (!tag.contains("ConcordYard")) return null;
        CompoundTag t = tag.getCompound("ConcordYard");
        return new ConcordYard(new Vec3(t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z")), Direction.from2DDataValue(t.getInt("Ahead")));
    }
}
