package com.cybersicilian.exile_wilderness.world.wonder;

import java.util.EnumMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.fml.ModList;

/**
 * Lays a {@link RopeLift} a chunk at a time, as Exile Command's {@code HubLiftBlocks} lays a hub's (#2757): the open
 * room at the head and the pocket at the landing, the lined shaft between them, then each fitting. Create's blocks
 * are named by id (Exile Wilderness does not compile against Create): its elevator pulley, redstone contacts,
 * contraption controls, water wheel and cogwheels, and one super glue over the car (an entity, written as Create saves
 * it), so the pulley's first right-click assembles the car as Create's own elevator. Without Create the shaft keeps a
 * ladder down its east wall and no car, so the way is never shut.
 */
public final class RopeLiftBlocks {
    static final String CREATE = "create";
    private static volatile Map<RopeLift.Part, BlockState> states;

    private RopeLiftBlocks() {
    }

    static boolean create() {
        return ModList.get() != null && ModList.get().isLoaded(CREATE);
    }

    /** A block state from its id and properties; the bare block if a property is unknown, null if the block is. */
    @Nullable
    public static BlockState state(String spec) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), spec, false).blockState();
        } catch (Exception e) {
            int bracket = spec.indexOf('[');
            return bracket < 0 ? null : state(spec.substring(0, bracket));
        }
    }

    /** What each part is made of; the stone parts are the caller's. */
    static Map<RopeLift.Part, BlockState> states() {
        Map<RopeLift.Part, BlockState> s = states;
        if (s != null) {
            return s;
        }
        s = new EnumMap<>(RopeLift.Part.class);
        s.put(RopeLift.Part.DECK, Blocks.DARK_OAK_PLANKS.defaultBlockState());
        s.put(RopeLift.Part.POST, Blocks.DARK_OAK_FENCE.defaultBlockState());
        s.put(RopeLift.Part.ROOF, Blocks.DARK_OAK_SLAB.defaultBlockState());
        s.put(RopeLift.Part.RAIL, Blocks.DARK_OAK_FENCE.defaultBlockState());
        s.put(RopeLift.Part.GATE, state("minecraft:dark_oak_fence_gate[facing=south]"));
        s.put(RopeLift.Part.BEAM, Blocks.STRIPPED_DARK_OAK_WOOD.defaultBlockState());
        s.put(RopeLift.Part.LANTERN, Blocks.LANTERN.defaultBlockState());
        s.put(RopeLift.Part.SOURCE, Blocks.WATER.defaultBlockState());
        BlockState falling = Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8);
        s.put(RopeLift.Part.FALL, falling);
        s.put(RopeLift.Part.DRAIN, falling);
        s.put(RopeLift.Part.CELL, Blocks.REDSTONE_BLOCK.defaultBlockState());
        s.put(RopeLift.Part.BUTTON, state("minecraft:stone_button[face=floor,facing=west]"));
        if (create()) {
            put(s, RopeLift.Part.PULLEY, "create:elevator_pulley[facing=north]");
            put(s, RopeLift.Part.CAR_CONTACT, "create:redstone_contact[facing=east]");
            put(s, RopeLift.Part.WALL_CONTACT, "create:redstone_contact[facing=west]");
            put(s, RopeLift.Part.CONTROLS, "create:contraption_controls[facing=south]");
            put(s, RopeLift.Part.WHEEL, "create:water_wheel[facing=east]");
            put(s, RopeLift.Part.LARGE_COG, "create:large_cogwheel[axis=x]");
            put(s, RopeLift.Part.SMALL_COG, "create:cogwheel[axis=x]");
        }
        states = s;
        return s;
    }

    private static void put(Map<RopeLift.Part, BlockState> s, RopeLift.Part part, String spec) {
        BlockState st = state(spec);
        if (st != null && !st.isAir()) {
            s.put(part, st);
        }
    }

    /** Whether Create's car is laid (its pulley and both contacts resolved), else the ladder. */
    static boolean riding(Map<RopeLift.Part, BlockState> s) {
        return s.containsKey(RopeLift.Part.PULLEY) && s.containsKey(RopeLift.Part.WALL_CONTACT)
                && s.containsKey(RopeLift.Part.CAR_CONTACT);
    }

    /**
     * Lays the lift's share of {@code box}: {@code wall} lines the shaft and walls the two rooms, {@code paving}
     * floors them. The rooms are cut out of whatever stands there and walled where they would otherwise be open.
     */
    public static void lay(WorldGenLevel level, RopeLift lift, BlockState wall, BlockState paving, BoundingBox box) {
        Map<RopeLift.Part, BlockState> s = states();
        boolean car = riding(s);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int x = lift.x();
        int z = lift.z();
        int bottom = lift.bottom();
        int floor = lift.floor();
        BlockState air = Blocks.AIR.defaultBlockState();
        // The pocket at the landing: open, floored round the shaft, and what the car lands on under it.
        for (int bx = x - RopeLift.REACH; bx <= x + RopeLift.REACH; bx++) {
            for (int bz = z - RopeLift.REACH; bz <= z + RopeLift.REACH; bz++) {
                for (int y = bottom - 2; y <= bottom + RopeLift.POCKET_HIGH; y++) {
                    if (!box.isInside(p.set(bx, y, bz)) || level.getBlockState(p).is(Blocks.BEDROCK)) {
                        continue;
                    }
                    boolean inner = Math.abs(bx - x) <= 3 && Math.abs(bz - z) <= 3;
                    if (lift.pocket(bx, y, bz)) {
                        set(level, p, air);
                    } else if (y == bottom - 1 && inner) {
                        set(level, p, lift.shaft(bx, bz) ? air : paving);
                    } else if (y == bottom - 2 && lift.shaft(bx, bz)) {
                        set(level, p, wall);
                    } else if (y == bottom + RopeLift.POCKET_HIGH && inner && !lift.shaft(bx, bz)) {
                        set(level, p, wall); // the pocket's ceiling
                    } else if (!level.getBlockState(p).getFluidState().isEmpty()) {
                        set(level, p, wall);
                    }
                }
            }
        }
        // The shaft: open and lined, from over the pocket up to the head's floor (the car's deck closes it there).
        for (int bx = x - 2; bx <= x + 2; bx++) {
            for (int bz = z - 2; bz <= z + 2; bz++) {
                for (int y = bottom + RopeLift.POCKET_HIGH; y <= floor - 1; y++) {
                    if (!box.isInside(p.set(bx, y, bz)) || level.getBlockState(p).is(Blocks.BEDROCK)) {
                        continue;
                    }
                    set(level, p, lift.shaft(bx, bz) ? air : wall);
                }
            }
        }
        // The head's room: open over a paved floor.
        for (int bx = x - RopeLift.REACH; bx <= x + RopeLift.REACH; bx++) {
            for (int bz = z - RopeLift.REACH; bz <= z + RopeLift.REACH; bz++) {
                for (int y = floor - 1; y <= floor + RopeLift.HEAD; y++) {
                    if (!box.isInside(p.set(bx, y, bz))) {
                        continue;
                    }
                    if (y == floor - 1) {
                        if (!lift.shaft(bx, bz)) {
                            set(level, p, paving);
                        }
                    } else {
                        set(level, p, air);
                    }
                }
            }
        }
        for (RopeLift.Fitting f : lift.fittings()) {
            if (!box.isInside(p.set(f.x(), f.y(), f.z()))) {
                continue;
            }
            BlockState st = switch (f.part()) {
                case PEDESTAL, SPRING_ROCK -> wall;
                case DECK, POST, ROOF, BUTTON, CELL -> car ? s.get(f.part()) : null;
                default -> s.get(f.part());
            };
            if (st == null) {
                continue;
            }
            set(level, p, st);
            if (f.part() == RopeLift.Part.DRAIN && box.isInside(p.set(f.x(), f.y() - 1, f.z()))
                    && !level.getBlockState(p).isSolid()) {
                set(level, p, wall);
            }
        }
        if (!car) {
            // No Create: a ladder down the shaft's east wall, the head to the landing, on a column of stone in the pocket.
            BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST);
            for (int y = bottom; y <= floor - 1; y++) {
                if (box.isInside(p.set(x + 1, y, z))) {
                    set(level, p, ladder);
                }
                if (y < bottom + RopeLift.POCKET_HIGH && box.isInside(p.set(x + 2, y, z))) {
                    set(level, p, wall);
                }
            }
        } else if (box.isInside(p.set(x - 1, floor - 1, z - 1))) {
            glue(level, x - 1, floor - 1, z - 1, 3, 4, 3);
        }
    }

    private static void set(WorldGenLevel level, BlockPos p, BlockState st) {
        level.setBlock(p, st, 2);
    }

    /**
     * Create's super glue over a box of blocks from ({@code x}, {@code y}, {@code z}), {@code dx} by {@code dy} by
     * {@code dz}, so the pulley lifts them as one cabin. Built from its saved form so nothing here names Create's classes.
     */
    static boolean glue(WorldGenLevel level, int x, int y, int z, int dx, int dy, int dz) {
        if (EntityType.byString(CREATE + ":super_glue").isEmpty()) {
            return false;
        }
        CompoundTag tag = new CompoundTag();
        tag.putString("id", CREATE + ":super_glue");
        tag.put("Pos", vec(x, y, z));
        tag.put("From", vec(0, 0, 0));
        tag.put("To", vec(dx, dy, dz));
        return EntityType.create(tag, level.getLevel()).map(e -> {
            level.addFreshEntity(e);
            return true;
        }).orElse(false);
    }

    private static ListTag vec(double x, double y, double z) {
        ListTag l = new ListTag();
        l.add(DoubleTag.valueOf(x));
        l.add(DoubleTag.valueOf(y));
        l.add(DoubleTag.valueOf(z));
        return l;
    }
}
