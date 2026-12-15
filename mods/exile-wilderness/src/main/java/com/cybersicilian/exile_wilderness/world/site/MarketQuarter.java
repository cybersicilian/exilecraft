package com.cybersicilian.exile_wilderness.world.site;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.landmark.HistorySeats;
import com.cybersicilian.exile_wilderness.world.wayworks.Districts;
import com.cybersicilian.exile_wilderness.world.wayworks.WayworksGenerator;
import com.mojang.serialization.MapCodec;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** A furnished four-parcel market. The chosen template and rotation are persisted by TemplateSitePiece. */
final class MarketQuarter extends Structure {
    static final MapCodec<MarketQuarter> CODEC = simpleCodec(MarketQuarter::new);
    /**
     * How far round the square the ground is graded to meet its streets (#3446): at one block of rise in two, the
     * apron absorbs up to twelve blocks of difference, more than the footprint's own allowed relief.
     */
    static final int APPROACH = 24;
    private MarketQuarter(StructureSettings settings) { super(settings); }

    @Override public Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        var generator = ctx.chunkGenerator();
        if (!WayworksGenerator.living(generator)) return Optional.empty();
        int x = ctx.chunkPos().getMiddleBlockX(), z = ctx.chunkPos().getMiddleBlockZ();
        if (Math.hypot(x,z)<768) return Optional.empty();
        for (String people : new String[]{"settler","starwatch","hollowed","adherent"}) {
            if (HistorySeats.near(ExileServices.realmSites(),people,x,z).isPresent()) return Optional.empty();
        }
        int[] heights = new int[81];
        int n = 0;
        for (int i=-32; i<=32; i+=8) for (int j=-32; j<=32; j+=8) {
            int h = generator.getFirstOccupiedHeight(x+i,z+j,Heightmap.Types.OCEAN_FLOOR_WG,
                    ctx.heightAccessor(),ctx.randomState());
            if (h < generator.getSeaLevel() || h > 190) return Optional.empty();
            heights[n++] = h;
        }
        Arrays.sort(heights);
        if (heights[80]-heights[0]>18) return Optional.empty();
        var section = Districts.at(ctx.seed(),x,z);
        var id = ExileWilderness.id("wayworks/"+section.name().toLowerCase(Locale.ROOT));
        var templates = ctx.structureTemplateManager();
        var template = templates.get(id).orElse(null);
        if (template == null) return Optional.empty();
        var centre = new BlockPos(x, heights[40]-1, z);
        var pos = TemplateSitePiece.origin(template.getSize(),centre);
        var rotation = Rotation.getRandom(ctx.random());
        return Optional.of(new GenerationStub(centre, builder -> builder.addPiece(new TemplateSitePiece(
                templates,id,pos,rotation,true,Optional.of(Blocks.STONE.defaultBlockState()),APPROACH))));
    }

    @Override public StructureType<?> type() { return TemplateSites.MARKET.get(); }
}
