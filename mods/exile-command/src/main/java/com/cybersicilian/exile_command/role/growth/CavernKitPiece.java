package com.cybersicilian.exile_command.role.growth;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * One part of a cavern town's kit (#2759): a wall room with its ledge, a shelf farm or a bridge ({@link CavernKitPlan}),
 * laid after the hollow and before the buildings, in the dressing of the people who lead the town ({@link CavernKit},
 * drawn at generation by {@link DeepPeoples#lead}; the founding gives the town that lead, so the folk match the stone).
 * It is cut in the layer's own rock ({@code wall}, {@code paving}), and water or lava at the edge of what it opens is
 * sealed with that rock, as the chamber's is. Bedrock is never cut.
 */
public final class CavernKitPiece extends StructurePiece {
    final CavernKitPlan.Bay bay;
    /** The lead people whose kit dresses it. */
    final String people;
    final BlockState wall, paving;

    CavernKitPiece(CavernKitPlan.Bay bay, String people, BlockState wall, BlockState paving) {
        super(Settlements.CAVERN_KIT.get(), 0, bay.box().inflatedBy(1));
        this.bay = bay;
        this.people = people;
        this.wall = wall;
        this.paving = paving;
    }

    public CavernKitPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(Settlements.CAVERN_KIT.get(), tag);
        CavernKitPlan.Part part;
        try {
            part = CavernKitPlan.Part.valueOf(tag.getString("part"));
        } catch (IllegalArgumentException e) {
            part = CavernKitPlan.Part.ROOMS;
        }
        Direction into = Optional.ofNullable(Direction.byName(tag.getString("into"))).filter(d -> d.getAxis().isHorizontal()).orElse(Direction.NORTH);
        this.bay = new CavernKitPlan.Bay(part, tag.getInt("x"), tag.getInt("z"), into, tag.getInt("floor"), tag.getBoolean("tiers"),
                tag.getBoolean("porch"), tag.getInt("length"));
        this.people = tag.getString("people");
        var blocks = ctx.registryAccess().lookupOrThrow(Registries.BLOCK);
        this.wall = tag.contains("wall") ? NbtUtils.readBlockState(blocks, tag.getCompound("wall")) : CavernSite.DEFAULT_WALL;
        this.paving = tag.contains("paving") ? NbtUtils.readBlockState(blocks, tag.getCompound("paving")) : CavernSite.DEFAULT_PAVING;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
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
    }

    /**
     * The kit round a planned hollow: on the hub's hall walls when it has a {@link CavernPiece.Kind#HALL}, else on the
     * chamber's, clear of the buildings, the mouth and the lift. Empty where the hollow has no chamber.
     */
    static List<CavernKitPiece> plan(List<CavernPiece> hollow, List<SettlementPiece> buildings, Settlements.Size size, String people,
                                     CavernSite.Rock rock) {
        CavernPiece chamber = null, hall = null;
        List<BoundingBox> keep = new ArrayList<>();
        for (SettlementPiece b : buildings) keep.add(b.getBoundingBox());
        for (CavernPiece p : hollow) {
            switch (p.kind) {
                case CHAMBER -> chamber = p;
                case HALL -> hall = p;
                case MOUTH, LIFT -> keep.add(p.getBoundingBox());
            }
        }
        if (chamber == null) return List.of();
        List<CavernKitPlan.Bay> bays;
        if (hall != null) {
            keep.add(chamber.getBoundingBox());
            bays = CavernKitPlan.hall(hall.shape(), size, keep, rock);
        } else {
            bays = CavernKitPlan.chamber(chamber.getBoundingBox(), chamber.floor, size, keep, rock);
        }
        List<CavernKitPiece> out = new ArrayList<>();
        for (CavernKitPlan.Bay b : bays) out.add(new CavernKitPiece(b, people, chamber.wall, chamber.paving));
        return out;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        lay(level, chunkBox);
    }

    /** Lays its share inside {@code chunkBox}: the cells, the rails and ropes joined along their runs, then the seals. */
    void lay(WorldGenLevel level, BoundingBox chunkBox) {
        CavernKit.Kit kit = CavernKit.of(people);
        CavernKit.Farm farm = kit.farm(level.getLevel().dimension().location().toString()).orElse(null);
        List<CavernKitPlan.Cell> cells = bay.cells();
        Set<Long> mine = new HashSet<>(), rails = new HashSet<>();
        for (CavernKitPlan.Cell c : cells) {
            long at = bay.at(c).asLong();
            mine.add(at);
            if (c.role() == CavernKitPlan.Role.RAIL || c.role() == CavernKitPlan.Role.ROPE) rails.add(at);
        }
        BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos();
        for (CavernKitPlan.Cell c : cells) {
            BlockPos p = bay.at(c);
            if (!chunkBox.isInside(p) || level.getBlockState(p).is(Blocks.BEDROCK)) continue;
            BlockState s = state(c, kit, farm);
            if (c.role() == CavernKitPlan.Role.RAIL || c.role() == CavernKitPlan.Role.ROPE) {
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    BooleanProperty side = side(d);
                    if (s.hasProperty(side)) s = s.setValue(side, rails.contains(p.relative(d).asLong()));
                }
            }
            level.setBlock(p, s, 2);
        }
        // Seal what it opened: water or lava next to a cell of its own, outside it, becomes the layer's rock.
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

    /** The block a cell takes in this kit, in this layer's farm (null: none, the farm's parts stand bare). */
    BlockState state(CavernKitPlan.Cell c, CavernKit.Kit kit, CavernKit.Farm farm) {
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
