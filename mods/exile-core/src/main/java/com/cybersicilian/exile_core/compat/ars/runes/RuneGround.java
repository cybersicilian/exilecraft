package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.spellcraft.RuneFootprint;
import com.cybersicilian.exile.rules.spellcraft.RuneFootprint.*;
import java.util.*;
import com.cybersicilian.exile.rules.spellcraft.RuneMaterials;
import com.cybersicilian.exile.rules.spellcraft.RuneMaterials.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.LevelReader;

/** Read the proposed socket and the other live inscriptions directly. The block-state links
 * are for drawing only and may lag a placement or compass turn. No chunk tickets. */
final class RuneGround implements RuneFootprint.Board {
    private final Level level;
    private final BlockPos start;
    private final UUID owner;
    private final Mark mark;
    private final Direction face;

    private RuneGround(RuneEntity root,UUID owner,Mark mark,Direction face){
        this.level=root.getLevel();
        this.start=root.getBlockPos();
        this.owner=owner;
        this.mark=mark;
        this.face=face;
    }
    static Fault inspect(RuneEntity root,UUID owner,Mark mark,Direction face){
        return RuneFootprint.inspect(new RuneGround(root,owner,mark,face));
    }
    /** Ordinary rim cells read the visible floor. A socket occupies that floor and its immediate
     * support is reserved for the glyph or path, so the rim passes one layer below the support.
     * A missing inlay counts as Stone. Structural clearance is checked on the actual ground. */
    static Base material(Level level,BlockPos pos,boolean rim){
        if(!level.hasChunkAt(pos))return Base.STONE;
        var s=level.getBlockState(pos);
        if(s.getBlock() instanceof RuneBlock)s=level.getBlockState(pos.below(rim?2:1));
        return RuneMaterials.identity(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString());
    }
    static Component substrate(RuneEntity node){
        var block=node.getLevel().getBlockState(node.getBlockPos().below()).getBlock();
        var id=BuiltInRegistries.BLOCK.getKey(block);
        if(id.getNamespace().equals("minecraft") || RuneMaterials.identity(id.toString())==Base.STONE)return null;
        return block.getName();
    }
    static boolean closed(RuneEntity node){
        var ground=new RuneGround(node,node.owner,node.circuit.mark(),node.face);
        return RuneFootprint.orbit(ground::tile).drawable();
    }
    static Fault inspect(RuneEntity root){
        var ground=new RuneGround(root,root.owner,root.circuit.mark(),root.face);
        var rings=new ArrayList<Orbit>();
        var result=RuneFootprint.inspect(ground,rings::add);
        root.surface(result.clear(),result.clear()?RuneMaterials.resolve(ground,
                c->material(ground.level,ground.start.offset(c.x(),0,c.z()),false),
                c->material(ground.level,ground.start.offset(c.x(),0,c.z()),true),rings):Surface.PLAIN);
        return result;
    }
    static Component reason(Fault fault){
        return Component.translatable("exile_core.rune.site."+fault.issue().name().toLowerCase(java.util.Locale.ROOT),
                fault.at().x(),fault.at().z());
    }
    private static boolean full(LevelReader level,BlockPos pos){
        var s=level.getBlockState(pos);
        return s.getFluidState().isEmpty() && s.isCollisionShapeFullBlock(level,pos);
    }
    static Issue site(LevelReader level,BlockPos pos,boolean placing){
        if(!level.hasChunkAt(pos))return Issue.UNLOADED;
        if(level.isOutsideBuildHeight(pos.above()) || !level.getBlockState(pos.above()).isAir()
                || !level.getFluidState(pos.above()).isEmpty())return Issue.BLOCKED;
        if(!placing && !full(level,pos))return Issue.FLOOR;
        if((placing || level.getBlockState(pos).getBlock() instanceof RuneBlock)
                && (!full(level,pos.below()) || level.getBlockState(pos.below()).getBlock() instanceof RuneBlock))return Issue.SUPPORT;
        return Issue.CLEAR;
    }
    @Override public Issue check(Cell p){return site(level,start.offset(p.x(),0,p.z()),false);}
    private static Kind kind(Mark m){
        return switch(m){
            case BLANK -> Kind.EMPTY;
            case FORK -> Kind.FORK;
            case CALL -> Kind.CALL;
            case JOIN -> Kind.JOIN;
            case RETURN -> Kind.RETURN;
            case READ -> Kind.READ;
            case STORE -> Kind.STORE;
            default -> Kind.NODE;
        };
    }
    static Tile shown(Level level,BlockPos pos){
        if(!level.hasChunkAt(pos))return Tile.UNLOADED;
        var state=level.getBlockState(pos);
        if(!(state.getBlock() instanceof RuneBlock))return Tile.EMPTY;
        var role=Mark.values()[state.getValue(RuneBlock.MARK)];
        if(role==Mark.BLANK)return Tile.DECOR;
        int links=state.getValue(RuneBlock.LINKS);
        if(role==Mark.RELAY && Integer.bitCount(links)==1){
            var d=Direction.from2DDataValue(Integer.numberOfTrailingZeros(links));
            var back=pos.relative(d.getOpposite());
            if(level.hasChunkAt(back)){
                var before=level.getBlockState(back);
                if(before.getBlock() instanceof RuneBlock && (before.getValue(RuneBlock.LINKS)&links)!=0)
                    return new Tile(Kind.SPAN,links);
            }
        }
        return new Tile(kind(role),links);
    }
    private Mark at(BlockPos pos){
        if(pos.equals(start))return mark;
        if(level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof RuneEntity rune
                && owner!=null && owner.equals(rune.owner) && !rune.isRemoved())return rune.circuit.mark();
        return Mark.BLANK;
    }
    @Override public Tile tile(Cell p){
        var pos=start.offset(p.x(),0,p.z());
        if(!level.hasChunkAt(pos))return Tile.UNLOADED;
        var m=at(pos);
        if(m==Mark.BLANK)return level.getBlockState(pos).getBlock() instanceof RuneBlock?Tile.DECOR:Tile.EMPTY;
        var d=pos.equals(start)?face:((RuneEntity)level.getBlockEntity(pos)).face;
        int ports=Circuit.ports(m,d);
        if(m==Mark.READ && Circuit.memory(at(pos.relative(d.getCounterClockWise()))))
            ports|=Circuit.bit(d.getCounterClockWise());
        if(m==Mark.RELAY && at(pos.relative(d))!=Mark.BLANK){
            var back=pos.relative(d.getOpposite());
            var previous=at(back);
            if(previous!=Mark.BLANK){
                var incoming=back.equals(start)?face:((RuneEntity)level.getBlockEntity(back)).face;
                if((Circuit.ports(previous,incoming)&ports)!=0)return new Tile(Kind.SPAN,ports);
            }
        }
        return new Tile(kind(m),ports);
    }
}
