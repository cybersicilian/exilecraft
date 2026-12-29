package com.cybersicilian.exile_command.role.growth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * One part of a cavern town's kit (#2759): a wall room with its ledge, a shelf farm or a bridge ({@link CavernKitPlan}),
 * laid after the hollow and before the buildings, in the dressing of the people who lead the town ({@link CavernKit},
 * drawn at generation by {@link DeepPeoples#lead}; the founding gives the town that lead, so the folk match the stone).
 * It is cut in the layer's own rock ({@code wall}, {@code paving}), and water or lava at the edge of what it opens is
 * sealed with that rock, as the chamber's is. Bedrock is never cut. A seeded share of a town's rooms is laid derelict
 * (#2790, {@link CavernRooms#ruins}): its beds gone and rubble in its doorways, for the town's growth to reopen.
 */
public final class CavernKitPiece extends StructurePiece {
    final CavernKitPlan.Bay bay;
    /** The lead people whose kit dresses it. */
    final String people;
    final BlockState wall, paving;
    /** Laid half-collapsed (#2790): no beds, rubble in the doorways. */
    final boolean derelict;
    private final boolean humble;

    CavernKitPiece(CavernKitPlan.Bay bay, String people, BlockState wall, BlockState paving) {
        this(bay, people, wall, paving, false);
    }

    CavernKitPiece(CavernKitPlan.Bay bay, String people, BlockState wall, BlockState paving, boolean derelict) {
        this(bay, people, wall, paving, derelict, false);
    }

    private CavernKitPiece(CavernKitPlan.Bay bay, String people, BlockState wall, BlockState paving,
                           boolean derelict, boolean humble) {
        super(Settlements.CAVERN_KIT.get(), 0, bay.box().inflatedBy(1));
        this.humble = humble;
        this.bay = bay;
        this.people = people;
        this.wall = wall;
        this.paving = paving;
        this.derelict = derelict;
    }

    public CavernKitPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(Settlements.CAVERN_KIT.get(), tag);
        Cut cut = Cut.load(tag, ctx.registryAccess().lookupOrThrow(Registries.BLOCK));
        this.bay = cut.bay();
        this.people = cut.people();
        this.wall = cut.wall();
        this.paving = cut.paving();
        this.derelict = cut.derelict();
        this.humble = tag.getBoolean("humble");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.merge(cut().save());
        if (humble) tag.putBoolean("humble", true);
    }

    /** What it cuts, without the piece: a town keeps its kit's cuts as its cut rooms ({@link CavernRooms}, #2784). */
    Cut cut() {
        return new Cut(bay, people, wall, paving, derelict);
    }

    /**
     * One part of the kit, where and for whom, in which rock, and whether generation laid it derelict (#2790): a piece's
     * data, and a town's record of a cut room.
     */
    record Cut(CavernKitPlan.Bay bay, String people, BlockState wall, BlockState paving, boolean derelict) {
        Cut(CavernKitPlan.Bay bay, String people, BlockState wall, BlockState paving) {
            this(bay, people, wall, paving, false);
        }

        /** The same cut once reopened. */
        Cut whole() {
            return derelict ? new Cut(bay, people, wall, paving, false) : this;
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("part", bay.part().name());
            tag.putInt("x", bay.x());
            tag.putInt("z", bay.z());
            tag.putString("into", bay.into().getName());
            tag.putInt("floor", bay.floor());
            tag.putBoolean("tiers", bay.tiers());
            tag.putBoolean("porch", bay.porch());
            tag.putInt("length", bay.length());
            tag.putString("people", people);
            tag.put("wall", NbtUtils.writeBlockState(wall));
            tag.put("paving", NbtUtils.writeBlockState(paving));
            if (derelict) tag.putBoolean("derelict", true);
            return tag;
        }

        static Cut load(CompoundTag tag, HolderGetter<Block> blocks) {
            CavernKitPlan.Part part;
            try {
                part = CavernKitPlan.Part.valueOf(tag.getString("part"));
            } catch (IllegalArgumentException e) {
                part = CavernKitPlan.Part.ROOMS;
            }
            Direction into = Optional.ofNullable(Direction.byName(tag.getString("into"))).filter(d -> d.getAxis().isHorizontal()).orElse(Direction.NORTH);
            CavernKitPlan.Bay bay = new CavernKitPlan.Bay(part, tag.getInt("x"), tag.getInt("z"), into, tag.getInt("floor"), tag.getBoolean("tiers"),
                    tag.getBoolean("porch"), tag.getInt("length"));
            BlockState wall = tag.contains("wall") ? NbtUtils.readBlockState(blocks, tag.getCompound("wall")) : CavernSite.DEFAULT_WALL;
            BlockState paving = tag.contains("paving") ? NbtUtils.readBlockState(blocks, tag.getCompound("paving")) : CavernSite.DEFAULT_PAVING;
            return new Cut(bay, tag.getString("people"), wall, paving, tag.getBoolean("derelict"));
        }

        /** Its blocks in the world ({@link CavernKitPiece#steps}). */
        List<StageSteps.Step> steps(String dimension) {
            return CavernKitPiece.steps(bay, people, paving, dimension);
        }
    }

    /**
     * The kit round a planned hollow: on the hub's hall walls when it has a {@link CavernPiece.Kind#HALL}, else on the
     * chamber's, clear of the buildings, the mouth and the lift; a seeded share of its rooms derelict ({@link
     * CavernRooms#ruins}). Empty where the hollow has no chamber.
     */
    static List<CavernKitPiece> plan(List<CavernPiece> hollow, List<SettlementPiece> buildings, Settlements.Size size, String people,
                                     CavernSite.Rock rock, long seed) {
        Optional<CavernRooms.Walls> walls = CavernRooms.Walls.of(hollow, buildings);
        Optional<CavernPiece> chamber = hollow.stream().filter(p -> p.kind == CavernPiece.Kind.CHAMBER).findFirst();
        if (walls.isEmpty() || chamber.isEmpty()) return List.of();
        CavernRooms.Walls w = walls.get();
        List<CavernKitPlan.Bay> bays = w.hall().map(h -> CavernKitPlan.hall(h, size, w.keep(), rock))
                .orElseGet(() -> CavernKitPlan.chamber(w.chamber(), w.floor(), size, w.keep(), rock));
        Set<Integer> ruins = CavernRooms.ruins(bays, seed);
        List<CavernKitPiece> out = new ArrayList<>();
        for (int i = 0; i < bays.size(); i++) {
            out.add(new CavernKitPiece(bays.get(i), people, chamber.get().wall, chamber.get().paving,
                    ruins.contains(i), size != Settlements.Size.HUB));
        }
        return out;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        lay(level, chunkBox);
    }

    /**
     * Lays its share inside {@code chunkBox}: the cells, the rails and ropes joined along their runs, then the seals. A
     * derelict room is laid without its beds and with its doorways choked with rubble, the layer's paving.
     */
    void lay(WorldGenLevel level, BoundingBox chunkBox) {
        Set<Long> beds = new HashSet<>(), doors = new HashSet<>();
        if (derelict) {
            for (CavernKitPlan.Cell c : bay.cells()) {
                switch (c.role()) {
                    case BED_FOOT, BED_HEAD -> beds.add(bay.at(c).asLong());
                    case DOOR_LOW, DOOR_HIGH -> doors.add(bay.at(c).asLong());
                    default -> {
                    }
                }
            }
        }
        for (StageSteps.Step step : cut().steps(level.getLevel().dimension().location().toString())) {
            BlockPos p = step.rel();
            if (!chunkBox.isInside(p) || level.getBlockState(p).is(Blocks.BEDROCK)) continue;
            long at = p.asLong();
            BlockState s = beds.contains(at) ? Blocks.AIR.defaultBlockState() : doors.contains(at) ? paving : step.state();
            level.setBlock(p, humble ? VillageFurnishings.humble(s) : s, 2);
        }
        // Seal what it opened: water or lava next to a cell of its own, outside it, becomes the layer's rock.
        List<CavernKitPlan.Cell> cells = bay.cells();
        Set<Long> mine = new HashSet<>();
        for (CavernKitPlan.Cell c : cells) mine.add(bay.at(c).asLong());
        BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos();
        for (CavernKitPlan.Cell c : cells) {
            BlockPos p = bay.at(c);
            for (Direction d : Direction.values()) {
                n.setWithOffset(p, d);
                if (mine.contains(n.asLong()) || !chunkBox.isInside(n)) continue;
                BlockState there = level.getBlockState(n);
                if (!there.getFluidState().isEmpty() && !there.is(Blocks.BEDROCK)) level.setBlock(n, wall, 2);
            }
        }
    }

    /**
     * Every block it sets, in the world, in this people's dressing and the dimension's farm, rails and ropes joined
     * along their runs, ordered for the builders ({@link BuildWork}, #2784): the cut first, then the structure, then the
     * fittings, a bed's or door's second half last. Generation lays the same blocks at once.
     */
    static List<StageSteps.Step> steps(CavernKitPlan.Bay bay, String people, BlockState paving, String dimension) {
        CavernKit.Kit kit = CavernKit.of(people);
        CavernKit.Farm farm = kit.farm(dimension).orElse(null);
        List<CavernKitPlan.Cell> cells = bay.cells();
        Set<Long> rails = new HashSet<>();
        for (CavernKitPlan.Cell c : cells) {
            if (c.role() == CavernKitPlan.Role.RAIL || c.role() == CavernKitPlan.Role.ROPE) rails.add(bay.at(c).asLong());
        }
        List<StageSteps.Step> out = new ArrayList<>();
        for (CavernKitPlan.Cell c : cells) {
            BlockPos p = bay.at(c);
            BlockState s = state(bay, paving, c, kit, farm);
            if (c.role() == CavernKitPlan.Role.RAIL || c.role() == CavernKitPlan.Role.ROPE) {
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    BooleanProperty side = side(d);
                    if (s.hasProperty(side)) s = s.setValue(side, rails.contains(p.relative(d).asLong()));
                }
            }
            out.add(new StageSteps.Step(p, s, phase(c.role(), s)));
        }
        out.sort(Comparator.comparing(StageSteps.Step::phase));   // stable: laying order within a phase
        return out;
    }

    private static StageSteps.Phase phase(CavernKitPlan.Role role, BlockState s) {
        if (s.isAir()) return StageSteps.Phase.CLEAR;
        return switch (role) {
            case BED_HEAD, DOOR_HIGH -> StageSteps.Phase.LAST;
            case BED_FOOT, DOOR_LOW, STORE, LAMP_HUNG, LAMP_STOOD, CROP, GLOW -> StageSteps.Phase.FITTING;
            default -> StageSteps.Phase.STRUCTURE;
        };
    }

    /** The block a cell takes in this kit, in this layer's farm (null: none, the farm's parts stand bare). */
    static BlockState state(CavernKitPlan.Bay bay, BlockState paving, CavernKitPlan.Cell c, CavernKit.Kit kit, CavernKit.Farm farm) {
        Direction along = bay.along(), into = bay.into();
        return switch (c.role()) {
            case AIR -> Blocks.AIR.defaultBlockState();
            case PAVING -> paving;
            case FLOOR -> kit.floor().state();
            case TRIM -> kit.trim().state();
            case PLANKS -> kit.planks().state();
            case RAIL -> kit.rail().state();
            case ROPE -> kit.rope().state();
            case STEP -> facing(kit.steps().state(), along.getOpposite());
            case LAMP_HUNG -> CavernKit.hung(kit.lamp().state(), true);
            case LAMP_STOOD -> CavernKit.hung(kit.lamp().state(), false);
            case BED_FOOT, BED_HEAD -> {
                BlockState bed = facing(kit.bed().state(), into);
                yield bed.hasProperty(BedBlock.PART) ? bed.setValue(BedBlock.PART, c.role() == CavernKitPlan.Role.BED_HEAD ? BedPart.HEAD : BedPart.FOOT) : bed;
            }
            case STORE -> {
                BlockState store = kit.store().state();
                yield store.hasProperty(BlockStateProperties.FACING) ? store.setValue(BlockStateProperties.FACING, Direction.UP) : store;
            }
            case DOOR_LOW, DOOR_HIGH -> {
                BlockState door = facing(kit.door().state(), into.getOpposite());   // faces out of the rock, into the cave
                yield door.hasProperty(DoorBlock.HALF) ? door.setValue(DoorBlock.HALF,
                        c.role() == CavernKitPlan.Role.DOOR_HIGH ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER) : door;
            }
            case WATER -> Blocks.WATER.defaultBlockState();
            case SOIL -> farm == null || farm.rows().isEmpty() ? paving : row(farm, c.row()).soil().state();
            case CROP -> farm == null || farm.rows().isEmpty() ? Blocks.AIR.defaultBlockState() : CavernKit.ripe(row(farm, c.row()).crop().state());
            case GLOW -> farm == null ? Blocks.AIR.defaultBlockState() : farm.glow().map(g -> CavernKit.ripe(g.state())).orElse(Blocks.AIR.defaultBlockState());
        };
    }

    private static CavernKit.Row row(CavernKit.Farm farm, int i) {
        return farm.rows().get(Math.floorMod(i, farm.rows().size()));
    }

    private static BlockState facing(BlockState s, Direction d) {
        return s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? s.setValue(BlockStateProperties.HORIZONTAL_FACING, d) : s;
    }

    private static BooleanProperty side(Direction d) {
        return switch (d) {
            case NORTH -> BlockStateProperties.NORTH;
            case SOUTH -> BlockStateProperties.SOUTH;
            case EAST -> BlockStateProperties.EAST;
            default -> BlockStateProperties.WEST;
        };
    }
}
