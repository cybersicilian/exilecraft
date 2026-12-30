package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileAttachments;
import com.cybersicilian.exile_core.food.campfire.CampfireFuel;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import static com.cybersicilian.exile_core.skills.ConstructionCraftPerks.*;

/** Builder traits follow the work, not whoever currently happens to be standing near it. */
public final class BuiltWork {
    private BuiltWork() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,BuiltWork::placed);
        NeoForge.EVENT_BUS.addListener(BuiltWork::step);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,BuiltWork::breach);
    }

    private static CompoundTag at(LevelChunk chunk,BlockPos pos) {
        var all=chunk.getExistingDataOrNull(ExileAttachments.BUILT_WORK.get());
        return all==null?null:all.get(pos.asLong());
    }

    private static void remember(LevelChunk chunk,BlockPos b,CompoundTag data) {
        data.putLong("pos",b.asLong());
        chunk.getData(ExileAttachments.BUILT_WORK.get()).put(b.asLong(),data);
        chunk.setUnsaved(true);
    }

    private static boolean masonry(BlockState state) {
        return state.is(BlockTags.WALLS) || state.is(BlockTags.STONE_BRICKS) || state.is(Blocks.STONE)
                || state.is(Blocks.COBBLESTONE) || state.is(Blocks.BRICKS) || state.is(Blocks.DEEPSLATE_BRICKS)
                || state.is(Blocks.DEEPSLATE_TILES) || state.is(Blocks.NETHER_BRICKS) || state.is(Blocks.POLISHED_BLACKSTONE_BRICKS);
    }

    private static void placed(BlockEvent.EntityPlaceEvent event) {
        if(!(event.getEntity() instanceof ServerPlayer p) || event.getLevel()!=p.level())return;
        record(p,event.getPos());
    }

    static void record(ServerPlayer p, BlockPos pos) {
        var level=p.serverLevel();
        var state=level.getBlockState(pos);
        var data=new CompoundTag();
        if(state.is(BlockTags.PLANKS) && ExileSkills.has(p,MannersPerks.CREAKY))
            data.putUUID("board",Characters.id(p));
        if(state.is(BlockTags.CAMPFIRES) && ExileSkills.has(p,GOOD_DRAW)){
            data.putBoolean("draw",true);
            if(level.getBlockEntity(pos) instanceof CampfireBlockEntity fire){
                CampfireFuel.of(fire).exile$setVented(true);
                CampfireFuel.sync(level,pos,state);
            }
        }
        if(masonry(state)){
            if(ExileSkills.has(p,BASTION))data.putBoolean("mend",true);
            if(ExileSkills.has(p,"construction.dry_stone"))data.putBoolean("dry",true);
        }
        if((state.is(Blocks.GRAVEL) || state.is(Blocks.COBBLESTONE)) && ExileSkills.has(p,"construction.rubble_fill"))
            data.putBoolean("fill",true);
        if(data.isEmpty())return;
        var chunk=level.getChunkAt(pos);
        data.putString("block",BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        remember(chunk,pos,data);
        if(data.getBoolean("dry") && state.getOptionalValue(BlockStateProperties.WATERLOGGED).orElse(false))
            level.setBlockAndUpdate(pos,state.setValue(BlockStateProperties.WATERLOGGED,false));
    }

    /** The existing wall provides the shutter. A loose slab can never be upgraded to a block. */
    static boolean shutter(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) != null || !state.getFluidState().isEmpty()) return false;
        var chunk = level.getChunkAt(pos);
        var old = at(chunk, pos);
        boolean open = state.is(Blocks.COBBLESTONE) || state.is(Blocks.STONE_BRICKS);
        BlockState next;
        if (open) {
            var slab = state.is(Blocks.COBBLESTONE) ? Blocks.COBBLESTONE_SLAB : Blocks.STONE_BRICK_SLAB;
            next = slab.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE,
                    net.minecraft.world.level.block.state.properties.SlabType.TOP);
        } else {
            if (old == null || !old.getBoolean("shutter") ||
                    state.getOptionalValue(BlockStateProperties.SLAB_TYPE).orElse(null)
                            != net.minecraft.world.level.block.state.properties.SlabType.TOP) return false;
            if (state.is(Blocks.COBBLESTONE_SLAB)) next = Blocks.COBBLESTONE.defaultBlockState();
            else if (state.is(Blocks.STONE_BRICK_SLAB)) next = Blocks.STONE_BRICKS.defaultBlockState();
            else return false;
            if (!level.isUnobstructed(next, pos, CollisionContext.empty())) return false;
        }
        var data = old == null ? new CompoundTag() : old.copy();
        if (!level.setBlockAndUpdate(pos, next)) return false;
        if (open) data.putBoolean("shutter", true);
        else data.remove("shutter");
        data.putString("block", BuiltInRegistries.BLOCK.getKey(next.getBlock()).toString());
        remember(chunk, pos, data);
        return true;
    }

    static void cupboard(ServerLevel level,BlockPos b) {
        var chunk=level.getChunkAt(b);
        var data=new CompoundTag();
        data.putBoolean("cupboard",true);
        remember(chunk,b,data);
    }

    public static boolean recessed(net.minecraft.world.level.Level level,BlockPos pos) {
        if(!level.hasChunkAt(pos))return false;
        var data=at(level.getChunkAt(pos),pos);
        return data!=null && data.getBoolean("cupboard");
    }

    public static boolean draws(ServerLevel level,BlockPos b) {
        var at=at(level.getChunkAt(b),b);
        return at!=null && at.getBoolean("draw");
    }

    private static void step(VanillaGameEvent e) {
        if(e.getVanillaEvent()!=GameEvent.STEP || !(e.getCause() instanceof LivingEntity walker)
                || !(walker.level() instanceof ServerLevel level) || walker.isSpectator())return;
        var b=walker.getBlockPosBelowThatAffectsMyMovement();
        if(!level.getBlockState(b).is(BlockTags.PLANKS))return;
        var data=at(level.getChunkAt(b),b);
        if(data==null || !data.hasUUID("board"))return;
        var owner=data.getUUID("board");
        if(walker instanceof ServerPlayer p && Characters.is(p,owner))return;
        level.playSound(null,b,SoundEvents.WOOD_STEP,SoundSource.BLOCKS,1.3f,.55f);
        var host=Characters.awake(level.getServer(),owner);
        if(host!=null && host.level()==level && host.distanceToSqr(b.getCenter())<=48*48
                && PerkAction.ready(host,"creak",20))
            host.displayClientMessage(walker.getDisplayName().copy().append(" · "+b.toShortString()),true);
    }

    /** Keep the material of a blasted wall in its breach. It cannot be picked up and then repaired for free. */
    private static void breach(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate e) {
        if(!(e.getLevel() instanceof ServerLevel level))return;
        switch(e.getExplosion().getBlockInteraction()){
            case DESTROY, DESTROY_WITH_DECAY -> {}
            default -> {return;}
        }
        e.getAffectedBlocks().removeIf(b->{
            if(!level.hasChunkAt(b))return false;
            var chunk=level.getChunkAt(b);
            var data=at(chunk,b);
            var wall=chunk.getBlockState(b);
            if(data==null || !data.getBoolean("mend") || !masonry(wall)
                    || wall.hasBlockEntity() || !wall.getFluidState().isEmpty())return false;
            data.putBoolean("gap",true);
            if(!level.setBlockAndUpdate(b,Blocks.AIR.defaultBlockState())){
                data.remove("gap");
                return false;
            }
            var jobs=FieldMarks.get(level);
            jobs.cracks.add(b.asLong());
            jobs.setDirty();
            chunk.setUnsaved(true);
            return true;
        });
    }

    private static final Direction[] AXES={Direction.NORTH,Direction.EAST};

    public static boolean core(ServerLevel level,BlockPos b) {
        var data=at(level.getChunkAt(b),b);
        if(data==null || !data.getBoolean("fill"))return false;
        for(var d:AXES){
            var a=b.relative(d);
            var back=b.relative(d.getOpposite());
            if(level.hasChunkAt(a) && level.hasChunkAt(back)
                    && masonry(level.getBlockState(a)) && masonry(level.getBlockState(back)))return true;
        }
        return false;
    }

    private static boolean crack(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().startsWith("cracked_");
    }

    /** Reject crack conversions or water retention only on dry-laid cells. */
    public static boolean rejects(LevelChunk chunk,BlockPos b,BlockState next) {
        if(chunk.getLevel().isClientSide() || next.isAir())return false;
        var data=at(chunk,b);
        if(data==null || !data.getBoolean("dry") || data.getBoolean("gap"))return false;
        return crack(next) || next.getOptionalValue(BlockStateProperties.WATERLOGGED).orElse(false)
                && chunk.getBlockState(b).is(next.getBlock());
    }

    public static void changed(LevelChunk chunk,BlockPos b,BlockState before,BlockState after) {
        var data=at(chunk,b);
        if(data==null)return;
        var level=(ServerLevel)chunk.getLevel();
        if(data.getBoolean("mend") && crack(after)){
            var jobs=FieldMarks.get(level);
            jobs.cracks.add(b.asLong());
            jobs.setDirty();
            return;
        }
        if(data.getBoolean("gap") && after.isAir())return;
        if(!data.getBoolean("gap") && data.getString("block").equals(BuiltInRegistries.BLOCK.getKey(after.getBlock()).toString())
                && (!data.getBoolean("shutter") || after.getOptionalValue(BlockStateProperties.SLAB_TYPE).orElse(null)
                    == net.minecraft.world.level.block.state.properties.SlabType.TOP))return;
        chunk.getData(ExileAttachments.BUILT_WORK.get()).remove(b.asLong());
        chunk.setUnsaved(true);
        if(before.is(Blocks.GRAVEL) || masonry(before)) {
            for(var d:Direction.Plane.HORIZONTAL){
                var n=b.relative(d);
                if(level.hasChunkAt(n) && level.getBlockState(n).is(Blocks.GRAVEL))level.scheduleTick(n,Blocks.GRAVEL,2);
            }
        }
    }

    static void repair(ServerLevel level,FieldMarks jobs) {
        if(jobs.cracks.isEmpty() || level.getGameTime()%200!=0)return;
        int checked=0;
        int limit=Math.min(128,jobs.cracks.size());
        while(checked++<limit) {
            long cell=jobs.cracks.removeFirst();
            var b=BlockPos.of(cell);
            if(!level.hasChunkAt(b) || !LocalSky.nightAt(level,b)){jobs.cracks.addLast(cell);continue;}
            var data=at(level.getChunkAt(b),b);
            var current=level.getBlockState(b);
            if(data!=null && data.getBoolean("mend") && (crack(current) || current.isAir() && data.getBoolean("gap"))){
                var id=net.minecraft.resources.ResourceLocation.tryParse(data.getString("block"));
                var base=id==null?null:BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
                if(base!=null){
                    var wall=Block.updateFromNeighbourShapes(base.withPropertiesOf(current),level,b);
                    if(wall.isAir() || !wall.canSurvive(level,b) || !level.isUnobstructed(wall,b,CollisionContext.empty())){
                        jobs.cracks.addLast(cell);continue;
                    }
                    boolean gap=data.getBoolean("gap");
                    data.remove("gap");
                    if(!level.setBlockAndUpdate(b,wall)){
                        if(gap)data.putBoolean("gap",true);
                        jobs.cracks.addLast(cell);
                        continue;
                    }
                }
            }
            jobs.setDirty();
        }
    }
}
