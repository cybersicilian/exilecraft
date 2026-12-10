package com.cybersicilian.exile_command.role.growth;

import java.util.EnumMap;
import java.util.Map;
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
import javax.annotation.Nullable;

/**
 * Lays a {@link HubLift} (#2757) chunk by chunk: the pocket at the bottom landing, the lined shaft, then each fitting.
 * Create's blocks are named by id (Exile Command does not compile against Create): its elevator pulley, redstone
 * contacts, contraption controls, water wheel and cogwheels, and one super glue over the car (an entity, written as
 * Create saves it: {@code From} and {@code To} relative to its position), so the pulley's first right-click assembles
 * the car as Create's own elevator. Without Create the shaft keeps a ladder down its east wall instead and no car.
 * Bedrock is never cut (the seam band is bedrock until Exile Wilderness's seam feature turns it, after structures).
 */
final class HubLiftBlocks {
    static final String CREATE = "create";
    private static volatile Map<HubLift.Part, BlockState> states;

    private HubLiftBlocks() {
    }

    static boolean create() {
        return ModList.get() != null && ModList.get().isLoaded(CREATE);
    }

    /** A block state from its id and properties; the bare block if a property is unknown, null if the block is. */
    @Nullable
    static BlockState state(String spec) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), spec, false).blockState();
        } catch (Exception e) {
            int bracket = spec.indexOf('[');
            if (bracket < 0) return null;
            return state(spec.substring(0, bracket));
        }
    }

    /** What each part is made of; the layer's rock parts ({@code wall}) are filled in when laid. */
    static Map<HubLift.Part, BlockState> states() {
        Map<HubLift.Part, BlockState> s = states;
        if (s != null) return s;
        s = new EnumMap<>(HubLift.Part.class);
        s.put(HubLift.Part.DECK, Blocks.SPRUCE_PLANKS.defaultBlockState());
        s.put(HubLift.Part.POST, Blocks.SPRUCE_FENCE.defaultBlockState());
        s.put(HubLift.Part.ROOF, Blocks.SPRUCE_SLAB.defaultBlockState());
        s.put(HubLift.Part.RAIL, Blocks.SPRUCE_FENCE.defaultBlockState());
        s.put(HubLift.Part.GATE, state("minecraft:spruce_fence_gate[facing=south]"));
        s.put(HubLift.Part.BEAM, Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState());
        s.put(HubLift.Part.LANTERN, Blocks.LANTERN.defaultBlockState());
        s.put(HubLift.Part.SOURCE, Blocks.WATER.defaultBlockState());
        BlockState falling = Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8);
        s.put(HubLift.Part.FALL, falling);
        s.put(HubLift.Part.DRAIN, falling);
        s.put(HubLift.Part.CELL, state("minecraft:redstone_block[power=15]"));
        s.put(HubLift.Part.BUTTON, state("minecraft:stone_button[face=floor,facing=west]"));
        if (create()) {
            put(s, HubLift.Part.PULLEY, "create:elevator_pulley[facing=north]");
            put(s, HubLift.Part.CAR_CONTACT, "create:redstone_contact[facing=east]");
            put(s, HubLift.Part.WALL_CONTACT, "create:redstone_contact[facing=west]");
            put(s, HubLift.Part.CONTROLS, "create:contraption_controls[facing=south]");
            put(s, HubLift.Part.WHEEL, "create:water_wheel[facing=east]");
            put(s, HubLift.Part.LARGE_COG, "create:large_cogwheel[axis=x]");
            put(s, HubLift.Part.SMALL_COG, "create:cogwheel[axis=x]");
        }
        states = s;
        return s;
    }

    private static void put(Map<HubLift.Part, BlockState> s, HubLift.Part part, String spec) {
        BlockState st = state(spec);
        if (st != null && !st.isAir()) s.put(part, st);
    }

    /** Whether Create's car is laid (its pulley and both contacts resolved), else the ladder. */
    static boolean riding(Map<HubLift.Part, BlockState> s) {
        return s.containsKey(HubLift.Part.PULLEY) && s.containsKey(HubLift.Part.WALL_CONTACT) && s.containsKey(HubLift.Part.CAR_CONTACT);
    }

    static void lay(WorldGenLevel level, HubLift lift, BlockState wall, BlockState paving, BoundingBox chunkBox) {
        Map<HubLift.Part, BlockState> s = states();
        boolean car = riding(s);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int x = lift.x(), z = lift.z(), bottom = lift.bottom(), floor = lift.floor();
        BlockState air = Blocks.AIR.defaultBlockState();
        // The pocket at the bottom landing: open, floored with the layer's paving round the shaft, sealed against fluids.
        for (int bx = x - HubLift.REACH; bx <= x + HubLift.REACH; bx++) {
            for (int bz = z - HubLift.REACH; bz <= z + HubLift.REACH; bz++) {
                for (int y = bottom - 2; y <= bottom + 4; y++) {
                    if (!chunkBox.isInside(p.set(bx, y, bz)) || level.getBlockState(p).is(Blocks.BEDROCK)) continue;
                    boolean inner = Math.abs(bx - x) <= 3 && Math.abs(bz - z) <= 3;
                    if (lift.pocket(bx, y, bz)) set(level, p, air);
                    else if (y == bottom - 1 && inner) set(level, p, lift.shaft(bx, bz) ? air : paving);
                    else if (y == bottom - 2 && lift.shaft(bx, bz)) {
                        if (!level.getBlockState(p).isSolid()) set(level, p, wall);   // what the car lands on
                    } else if (!level.getBlockState(p).getFluidState().isEmpty()) set(level, p, wall);
                }
            }
        }
        // The shaft: open, lined with the layer's rock, from over the pocket up through the hall's floor (the car's deck,
        // laid next, closes it at the top).
        for (int bx = x - 2; bx <= x + 2; bx++) {
            for (int bz = z - 2; bz <= z + 2; bz++) {
                for (int y = bottom + 4; y <= floor - 1; y++) {
                    if (!chunkBox.isInside(p.set(bx, y, bz)) || level.getBlockState(p).is(Blocks.BEDROCK)) continue;
                    set(level, p, lift.shaft(bx, bz) ? air : wall);
                }
            }
        }
        for (HubLift.Fitting f : lift.fittings()) {
            if (!chunkBox.isInside(p.set(f.x(), f.y(), f.z()))) continue;
            BlockState st = switch (f.part()) {
                case PEDESTAL, SPRING_ROCK -> wall;
                case DECK, POST, ROOF, BUTTON, CELL -> car ? s.get(f.part()) : null;
                default -> s.get(f.part());
            };
            if (st == null) continue;
            set(level, p, st);
            if (f.part() == HubLift.Part.DRAIN && chunkBox.isInside(p.set(f.x(), f.y() - 1, f.z()))
                    && !level.getBlockState(p).isSolid()) set(level, p, wall);
        }
        if (!car) {
            // No Create: a ladder down the shaft's east wall, the hall to the landing, on a column of rock in the pocket.
            BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST);
            for (int y = bottom; y <= floor - 1; y++) {
                if (chunkBox.isInside(p.set(x + 1, y, z))) set(level, p, ladder);
                if (y <= bottom + 3 && chunkBox.isInside(p.set(x + 2, y, z))) set(level, p, wall);
            }
        } else if (chunkBox.isInside(p.set(x - 1, floor - 1, z - 1))) {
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
        if (EntityType.byString(CREATE + ":super_glue").isEmpty()) return false;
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
