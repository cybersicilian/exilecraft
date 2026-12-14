package com.cybersicilian.exile_wilderness.world.wayworks;

import static com.cybersicilian.exile_wilderness.world.wayworks.PieceFactory.*;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.Pools;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasBinding;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

final class CustomPools {
    private CustomPools() {}

    static Optional<GenerationStub> layout(CustomLayouts.Profile p,GenerationContext ctx,Structure structure) {
        var data=p.data();
        int x=ctx.chunkPos().getMinBlockX(),z=ctx.chunkPos().getMinBlockZ();
        int y=p.height()==null ? p.number("y_offset",0) :
                p.height().sample(ctx.random(),new WorldGenerationContext(ctx.chunkGenerator(),ctx.heightAccessor()));
        String pool=p.string("start_pool","");
        String map=p.string("project_start_to_heightmap","");
        Optional<Rotation> fixed=p.flag("rotation_fixed") ? Optional.of(Rotation.NONE) : Optional.empty();
        List<BoundingBox> blocked=List.of();
        if (p.route().equals("wing")) {
            var found=WingDoors.locate(p,ctx);
            if (found.isEmpty()) return Optional.empty();
            var entry=found.get();
            x=entry.anchor().getX();
            z=entry.anchor().getZ();
            y=entry.anchor().getY();
            fixed=Optional.of(entry.rotation());
            blocked=entry.occupied();
        } else if (data.has("classic_start_pool")) {
            boolean crypt=data.has("surface_offset");
            boolean classic=(boolean)call(crypt ? structure.getClass() : structure,crypt ? "classic" : "isClassic");
            if (classic) {
                pool=p.string("classic_start_pool",pool);
                map="WORLD_SURFACE_WG";
                y=p.number("surface_offset",0);
            } else if (crypt) {
                y=(int)call(structure,"groundAround",ctx,ctx.chunkPos())+p.number("surface_offset",0);
            } else {
                if (!(boolean)call(structure,"isSiteSuitable",ctx)) return Optional.empty();
                y=p.number("summit_y",222);
            }
        } else if (data.has("land_search_direction")) {
            var column=ctx.chunkGenerator().getBaseColumn(x,z,ctx.heightAccessor(),ctx.randomState());
            int ceiling=Math.min(ctx.heightAccessor().getMaxBuildHeight()-3,
                    ctx.heightAccessor().getMinBuildHeight()+ctx.chunkGenerator().getGenDepth()-5);
            int floor=ctx.chunkGenerator().getSeaLevel();
            while (ceiling>floor && !(column.getBlock(ceiling).isAir() && column.getBlock(ceiling+1).isAir()
                    && column.getBlock(ceiling-1).isSolid())) ceiling--;
            if (ceiling<=floor) return Optional.empty();
            y+=ceiling;
            map="";
        } else if (!map.isEmpty() || data.has("min_y") || p.flag("require_sea_level")) {
            if (map.isEmpty()) map="WORLD_SURFACE_WG";
            int top=surface(ctx,x+8,z+8,Heightmap.Types.WORLD_SURFACE_WG);
            if (p.flag("require_sea_level") && top!=ctx.chunkGenerator().getSeaLevel()) return Optional.empty();
            if (top<p.number("min_y",Integer.MIN_VALUE) || top>p.number("max_y",Integer.MAX_VALUE))
                return Optional.empty();
            if (!suitable(p,ctx,x+8,top,z+8)) return Optional.empty();
        }

        var lookup=ctx.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL).getHolder(Pools.parseKey(pool));
        if (lookup.isEmpty() || lookup.get().value().size()==0) return Optional.empty();
        var root=lookup.get();
        Optional<Heightmap.Types> projection=map.isEmpty() ? Optional.empty() : Optional.of(Heightmap.Types.valueOf(map));
        var name=Optional.ofNullable(p.string("start_jigsaw_name",null)).map(ResourceLocation::parse);
        List<PoolAliasBinding> aliases=data.has("exit_pool") ? List.of(PoolAliasBinding.direct(
                Pools.parseKey("goety:crypt/corridor_exits"),Pools.parseKey(p.string("exit_pool","")))) : List.of();
        var liquids=p.string("liquid_settings","").equals("ignore_waterlogging")
                ? LiquidSettings.IGNORE_WATERLOGGING : LiquidSettings.APPLY_WATERLOGGING;
        var graph=new ConnectedPlan(root,name,p.number("size",1),p.height(),projection,
                p.flag("use_expansion_hack") || p.flag("use_bounding_box_hack"),
                p.number("max_distance_from_center",80),aliases,DimensionPadding.ZERO,liquids);
        var anchor=new BlockPos(x,y,z);
        var rotation=fixed;
        var occupied=blocked;
        boolean average=p.string("burying_type","").equals("AVERAGE_LAND");
        var start=graph.startAt(ctx,anchor,rotation,occupied,average);
        if (start.isEmpty()) return start;
        if (p.route().equals("wing") || (data.has("classic_start_pool") && pool.equals(p.string("start_pool",""))))
            start=Optional.of(WingDoors.finish(p,ctx,start.get(),()->graph.startAt(ctx,anchor,rotation,occupied,average)));
        if (data.has("surface_offset") && pool.equals(p.string("start_pool",""))) {
            if (!(boolean)call(structure,"isSiteSuitable",ctx,start.get().position())) return Optional.empty();
            var at=start.get().position();
            int ground=surface(ctx,at.getX(),at.getZ(),Heightmap.Types.WORLD_SURFACE_WG);
            return Optional.of(new GenerationStub(new BlockPos(at.getX(),ground,at.getZ()),start.get().generator()));
        }
        var range=data.getAsJsonObject("y_allowance");
        if (range!=null) {
            int floor=start.get().position().getY();
            if (range.has("min_y_allowed") && floor<range.get("min_y_allowed").getAsInt()
                    || range.has("max_y_allowed") && floor>range.get("max_y_allowed").getAsInt()) return Optional.empty();
        }
        return start;
    }

    private static boolean suitable(CustomLayouts.Profile p,GenerationContext ctx,int x,int top,int z) {
        if (p.flag("cannot_spawn_in_liquid") && surface(ctx,x,z,Heightmap.Types.OCEAN_FLOOR_WG)<top) return false;
        int radius=p.number("terrain_height_radius_check",0),limit=p.number("allowed_terrain_height_range",Integer.MAX_VALUE);
        int biome=p.number("valid_biome_radius_check",0);
        int side=Math.max(radius,biome),low=top,high=top;
        for (int i=-side;i<=side;i++) for (int j=-side;j<=side;j++) {
            if (i==0 && j==0) continue;
            int reach=Math.max(Math.abs(i),Math.abs(j)),u=x+16*i,v=z+16*j;
            if (reach<=radius) {
                int y=surface(ctx,u,v,Heightmap.Types.WORLD_SURFACE_WG);
                low=Math.min(low,y);
                high=Math.max(high,y);
                if (high-low>limit) return false;
            }
            if (reach<=biome && !ctx.validBiome().test(ctx.biomeSource().getNoiseBiome(
                    QuartPos.fromBlock(u),QuartPos.fromBlock(top),QuartPos.fromBlock(v),ctx.randomState().sampler())))
                return false;
        }
        return true;
    }
}
