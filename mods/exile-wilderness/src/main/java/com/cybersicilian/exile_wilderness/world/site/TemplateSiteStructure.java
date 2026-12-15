package com.cybersicilian.exile_wilderness.world.site;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * One structure template placed whole: turned a random quarter about its centre, centred on its start chunk, its base
 * (the template's y 0) set on the median ground under its footprint less {@code sink}. The {@link TemplateSitePiece}
 * clears its plot and builds a foundation under it; vanilla's template piece lays only each chunk's share, so a site
 * of any size up to the reach of a start (eight chunks round it: {@link #MAX_HALF} blocks from the centre) has no
 * seams.
 *
 * <pre>
 * {"type": "exile_wilderness:template_site", "template": "exile_wilderness:sites/basilica_of_the_lens",
 *  "ground": "surface", "sink": 1, "clear": true, "foundation": {"Name": "minecraft:polished_diorite"}, "apron": 0,
 *  "biomes": "#minecraft:is_overworld", "step": "surface_structures", "spawn_overrides": {}, "terrain_adaptation": "none"}
 * </pre>
 */
public final class TemplateSiteStructure extends Structure {
    public static final MapCodec<TemplateSiteStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            ResourceLocation.CODEC.fieldOf("template").forGetter(s -> s.template),
            Ground.CODEC.optionalFieldOf("ground", Ground.SURFACE).forGetter(s -> s.ground),
            Codec.intRange(-64, 64).optionalFieldOf("sink", 0).forGetter(s -> s.sink),
            Codec.BOOL.optionalFieldOf("clear", true).forGetter(s -> s.clear),
            BlockState.CODEC.optionalFieldOf("foundation").forGetter(s -> s.foundation),
            Codec.intRange(0, 48).optionalFieldOf("apron", 0).forGetter(s -> s.apron)
    ).apply(i, TemplateSiteStructure::new));

    /** Furthest a template may reach from its centre: a start's pieces must stay within eight chunks of it. */
    static final int MAX_HALF = 120;
    /** Ground sample spacing over the footprint. */
    private static final int STEP = 6;

    /** Which ground the base stands on: the dry surface (water's top counts) or the floor under water. */
    public enum Ground implements StringRepresentable {
        SURFACE("surface", Heightmap.Types.WORLD_SURFACE_WG),
        OCEAN_FLOOR("ocean_floor", Heightmap.Types.OCEAN_FLOOR_WG);

        static final Codec<Ground> CODEC = StringRepresentable.fromEnum(Ground::values);
        final String id;
        final Heightmap.Types heightmap;

        Ground(String id, Heightmap.Types heightmap) {
            this.id = id;
            this.heightmap = heightmap;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    final ResourceLocation template;
    final Ground ground;
    final int sink;
    final boolean clear;
    final Optional<BlockState> foundation;
    /** How wide a band round the footprint is graded into walkable slopes ({@link SiteApron}); 0, none. */
    final int apron;

    public TemplateSiteStructure(StructureSettings settings, ResourceLocation template, Ground ground, int sink, boolean clear,
                                 Optional<BlockState> foundation, int apron) {
        super(settings);
        this.template = template;
        this.ground = ground;
        this.sink = sink;
        this.clear = clear;
        this.foundation = foundation;
        this.apron = apron;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        StructureTemplate t = ctx.structureTemplateManager().get(template).orElse(null);
        if (t == null) {
            return Optional.empty();
        }
        Vec3i size = t.getSize();
        if (Math.max(size.getX(), size.getZ()) / 2 + apron > MAX_HALF || size.getX() < 1 || size.getZ() < 1) {
            return Optional.empty();
        }
        ChunkPos chunk = ctx.chunkPos();
        int cx = chunk.getMiddleBlockX();
        int cz = chunk.getMiddleBlockZ();
        // the footprint is square enough to sample unturned: the larger side both ways covers every quarter turn
        int half = Math.max(size.getX(), size.getZ()) / 2;
        int baseY = medianGround(ctx, cx, cz, half) + 1 - sink;
        Rotation rotation = Rotation.getRandom(ctx.random());
        BlockPos pos = TemplateSitePiece.origin(size, new BlockPos(cx, baseY, cz));
        return Optional.of(new GenerationStub(pos, builder -> builder.addPiece(new TemplateSitePiece(
                ctx.structureTemplateManager(), template, pos, rotation, clear, foundation, apron))));
    }

    /** The median ground height over a square of half-side {@code half} round x, z. */
    private int medianGround(GenerationContext ctx, int x, int z, int half) {
        int n = 2 * (half / STEP) + 1;
        int[] heights = new int[n * n];
        int k = 0;
        for (int i = -half / STEP; i <= half / STEP; i++) {
            for (int j = -half / STEP; j <= half / STEP; j++) {
                heights[k++] = ctx.chunkGenerator().getFirstOccupiedHeight(x + i * STEP, z + j * STEP, ground.heightmap,
                        ctx.heightAccessor(), ctx.randomState());
            }
        }
        Arrays.sort(heights, 0, k);
        return heights[k / 2]; // the top occupied block: land, or water's top on the surface heightmap
    }

    @Override
    public StructureType<?> type() {
        return TemplateSites.STRUCTURE.get();
    }
}
