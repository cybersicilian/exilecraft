package com.cybersicilian.exile_command.role.growth;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * One building of a settlement laid out at generation ({@link TownPlan.Lot}): its blueprint's first stage, set on
 * ground its piece levels first (earth cut down to the floor over the footprint, hollows under it filled with dirt, as
 * the town's builders would; {@code BuildWork.groundwork}). The hall's piece also carries what the town is founded from
 * (its layout and size, and its street's line, #2804), and sets the Town Ledger on the hall's first sign point. Every chunk lays its own share.
 */
public final class SettlementPiece extends StructurePiece {
    /** Earth over the floor cut away up to this far above the building's top. */
    static final int HEADROOM = 4;
    /** How far below the floor hollows are filled. */
    static final int FILL = 8;
    private static final ResourceLocation LEDGER = ResourceLocation.fromNamespaceAndPath("exile_commons", "town_ledger");

    final ResourceLocation blueprint;
    final String variant;
    final ResourceLocation structure;
    final BlockPos origin;
    final Rotation rotation;
    final BlockPos size;
    final int ground;
    final boolean hall;
    /** The settlement's layout and size, on its first piece only (empty layout on the others). */
    final String layout;
    final Settlements.Size settlement;
    /** In a cavern settlement its chamber has levelled and floored the ground already ({@link CavernPiece}). */
    final boolean cavern;
    /** The street's line as {x, z} pairs flattened, on the first piece only ({@link TownPlan.Plan#street}); empty without one. */
    final int[] street;

    SettlementPiece(TownPlan.Lot lot, boolean first, ResourceLocation layout, Settlements.Size settlement, boolean cavern) {
        this(lot, first, layout, settlement, cavern, List.of());
    }

    SettlementPiece(TownPlan.Lot lot, boolean first, ResourceLocation layout, Settlements.Size settlement, boolean cavern,
                    List<int[]> street) {
        super(Settlements.PIECE.get(), 0, box(lot.origin(), lot.rotation(), lot.stage().size(), lot.stage().ground()));
        this.blueprint = lot.blueprint();
        this.variant = lot.variant();
        this.structure = lot.stage().structure();
        this.origin = lot.origin();
        this.rotation = lot.rotation();
        this.size = lot.stage().size();
        this.ground = lot.stage().ground();
        this.hall = lot.tier() == com.cybersicilian.exile.rules.growth.VillageGrowth.Tier.CENTRE;
        this.layout = first ? layout.toString() : "";
        this.settlement = settlement;
        this.cavern = cavern;
        this.street = new int[first ? street.size() * 2 : 0];
        for (int i = 0; i < this.street.length / 2; i++) {
            this.street[2 * i] = street.get(i)[0];
            this.street[2 * i + 1] = street.get(i)[1];
        }
    }

    public SettlementPiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(Settlements.PIECE.get(), tag);
        this.blueprint = ResourceLocation.parse(tag.getString("blueprint"));
        this.variant = tag.getString("variant");
        this.structure = ResourceLocation.parse(tag.getString("structure"));
        this.origin = BlockPos.of(tag.getLong("origin"));
        Rotation r;
        try {
            r = Rotation.valueOf(tag.getString("rotation"));
        } catch (IllegalArgumentException e) {
            r = Rotation.NONE;
        }
        this.rotation = r;
        this.size = BlockPos.of(tag.getLong("size"));
        this.ground = tag.getInt("ground");
        this.hall = tag.getBoolean("hall");
        this.layout = tag.getString("layout");
        this.settlement = Settlements.Size.CODEC.byName(tag.getString("settlement"), Settlements.Size.HAMLET);
        this.cavern = tag.getBoolean("cavern");
        this.street = tag.getIntArray("street");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putString("blueprint", blueprint.toString());
        tag.putString("variant", variant);
        tag.putString("structure", structure.toString());
        tag.putLong("origin", origin.asLong());
        tag.putString("rotation", rotation.name());
        tag.putLong("size", size.asLong());
        tag.putInt("ground", ground);
        tag.putBoolean("hall", hall);
        tag.putString("layout", layout);
        tag.putString("settlement", settlement.getSerializedName());
        tag.putBoolean("cavern", cavern);
        if (street.length > 0) tag.putIntArray("street", street);
    }

    /** The footprint, from the fill under the floor to the headroom over the top. */
    static BoundingBox box(BlockPos origin, Rotation rotation, BlockPos size, int ground) {
        int[] fp = StageSteps.footprint(size, rotation);
        int floor = origin.getY() - ground;
        return new BoundingBox(origin.getX(), Math.min(origin.getY(), floor) - FILL, origin.getZ(),
                origin.getX() + fp[0] - 1, origin.getY() + size.getY() + HEADROOM, origin.getZ() + fp[1] - 1);
    }

    /** The level the building stands on: the first open block over the ground it was planned at. */
    public int floor() {
        return origin.getY() - ground;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        if (!cavern) groundwork(level, chunkBox);
        Optional<StructureTemplate> template = level.getLevel().getStructureManager().get(structure);
        if (template.isEmpty()) return; // its plan left the data: the ground stays levelled, growth may raise it later
        StructurePlaceSettings settings = StageSteps.settings(rotation).setBoundingBox(chunkBox)
                .addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
        BlockPos at = StageSteps.place(origin, rotation, size, BlockPos.ZERO);
        template.get().placeInWorld(level, at, at, settings, random, Block.UPDATE_CLIENTS);
        fittings(level, chunkBox);
        if (hall) ledger(level, chunkBox);
    }

    /**
     * A workshop's fittings (#2750): the station and in and out Work Crates a town's builders add by its work spot
     * ({@link Fittings}), set as the template is; their lids are chalked when the town is founded ({@link SettlementFounding}).
     */
    void fittings(WorldGenLevel level, BoundingBox chunkBox) {
        Blueprints.INSTANCE.get(blueprint).ifPresent(bp -> bp.variant(variant).ifPresent(v -> v.stage(0)
                .flatMap(st -> Fittings.plan(level.getLevel(), bp, v, st)).ifPresent(p -> {
                    for (StageSteps.Step s : StageSteps.turned(new StageSteps.Steps(p.raised(), Map.of()), origin, rotation, size)) {
                        if (chunkBox.isInside(s.rel())) level.setBlock(s.rel(), s.state(), 2);
                    }
                })));
    }

    /** Cuts the earth standing over the floor and fills the hollows under it, column by column in this chunk. */
    void groundwork(WorldGenLevel level, BoundingBox chunkBox) {
        BoundingBox box = getBoundingBox();
        int floor = floor(), top = origin.getY() + size.getY() + HEADROOM;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = Math.max(box.minX(), chunkBox.minX()); x <= Math.min(box.maxX(), chunkBox.maxX()); x++) {
            for (int z = Math.max(box.minZ(), chunkBox.minZ()); z <= Math.min(box.maxZ(), chunkBox.maxZ()); z++) {
                int open = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                for (int y = floor; y < Math.min(open, top); y++) level.setBlock(p.set(x, y, z), Blocks.AIR.defaultBlockState(), 2);
                for (int y = Math.max(open, floor - FILL); y < floor; y++) {
                    BlockState fill = y == floor - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState();
                    level.setBlock(p.set(x, y, z), fill, 2);
                }
            }
        }
    }

    /** The Town Ledger on the hall's first sign point (Millénaire's village sign), where Commons' desk stands. */
    void ledger(WorldGenLevel level, BoundingBox chunkBox) {
        Optional<Block> block = BuiltInRegistries.BLOCK.getOptional(LEDGER);
        if (block.isEmpty()) return;
        Blueprints.INSTANCE.get(blueprint).flatMap(b -> b.variant(variant)).flatMap(v -> v.stage(0))
                .flatMap(st -> st.points().stream().filter(pt -> pt.kind().equals("sign")).findFirst())
                .map(pt -> StageSteps.place(origin, rotation, size, pt.pos()))
                .filter(chunkBox::isInside)
                .ifPresent(at -> level.setBlock(at, block.get().defaultBlockState(), 2));
    }

    /** The street's line as {x, z} points; empty on every piece but the first, and on a settlement without one. */
    List<int[]> street() {
        List<int[]> out = new ArrayList<>();
        for (int i = 0; i + 1 < street.length; i += 2) out.add(new int[] {street[i], street[i + 1]});
        return out;
    }

    /** The middle of the footprint, on the floor: where the town's hall stands when this is its hall. */
    public BlockPos middle() {
        int[] fp = StageSteps.footprint(size, rotation);
        return new BlockPos(origin.getX() + fp[0] / 2, floor(), origin.getZ() + fp[1] / 2);
    }
}
