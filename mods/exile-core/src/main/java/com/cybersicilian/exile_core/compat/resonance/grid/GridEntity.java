package com.cybersicilian.exile_core.compat.resonance.grid;

import com.cybersicilian.exile.rules.spellcraft.ResonanceGrid;
import com.cybersicilian.exile.rules.spellcraft.SpellStudy.Work;
import com.cybersicilian.exile_core.spellcraft.SpellPractice;
import com.cybersicilian.exile.rules.spellcraft.ResonanceGrid.Role;
import com.cybersicilian.exile.rules.spellcraft.ResonanceSources;
import com.cybersicilian.exile.rules.spellcraft.ResonanceSources.*;
import com.cybersicilian.exile.rules.units.ResonanceUnit;
import com.cybersicilian.exile_core.compat.resonance.*;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import java.util.*;
import javax.annotation.Nullable;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;

final class GridEntity extends BlockEntity implements KeepsState,Tell {
    final Kind kind;
    private UUID owner,bolt;
    private final GridFeed feed=new GridFeed();
    private Tank tank=Tank.EMPTY;
    private ResonanceGrid grid=new ResonanceGrid();
    private boolean routing,commissioned;
    private void witness(){
        if(!commissioned && owner!=null && level instanceof ServerLevel server
                && server.getPlayerByUUID(owner) instanceof ServerPlayer p && SpellPractice.player(p))
            commissioned=true;
    }
    private final long[] moved=new long[6];
    private int last=-1;
    private long glow;
    // Installation-only meters. Count every source change, including brief reversals between two inspections.
    private long switches,reconfigured,since;
    private final long[] outputs=new long[6];
    private int clock;
    GridEntity(BlockPos at,BlockState state){
        super(ResonanceWorks.TYPE.get(),at,state);
        kind=((GridBlock)state.getBlock()).kind;
    }
    void bind(ServerPlayer player){owner=player.getUUID();setChanged();}
    private boolean paused(){
        return isRemoved() || owner==null || !(level instanceof ServerLevel world)
                || world.hasNeighborSignal(worldPosition);
    }
    /** Externally pumped liquid may enter renewable buffers only. Backup faces expose no drain or fill. */
    @Nullable IFluidHandler fluid(@Nullable Direction side){
        if(kind==Kind.DISTRIBUTOR && (side==null || grid.role(side.get3DDataValue())!=Role.FIRST))return null;
        return new ResonanceFluidHandler(new Port(side==null?0:side.get3DDataValue()));
    }
    private final class Port implements ResonanceStore {
        private final int port;
        Port(int port){this.port=port;}
        private boolean inlet(){return kind==Kind.DISTRIBUTOR;}
        @Override public ResonanceUnit unit(){return ResonanceUnit.LIQUID;}
        @Override public long stored(){return inlet()?grid.held(port):tank.liquid();}
        @Override public long capacity(){return inlet()?ResonanceGrid.CAPACITY:ResonanceSources.CAPACITY;}
        @Override public long maxIn(){
            return inlet() && !routing && !paused()?grid.fill(port,ResonanceGrid.CAPACITY,false):0;
        }
        @Override public long maxOut(){return inlet() || paused()?0:tank.liquid();}
        @Override public void add(long amount){
            if(amount>0 && amount<=maxIn())grid.fill(port,(int)amount,true);
            else if(amount<0 && amount>=-maxOut()){tank=tank.drain((int)-amount);witness();}
            else return;
            setChanged();
        }
    }
    void strike(UUID id){
        if(kind!=Kind.LIGHTNING || owner==null || id.equals(bolt) || isRemoved()
                || !(level instanceof ServerLevel world))return;
        bolt=id;
        // The rod itself sends a signal during this strike. Do not suppress its own generation.
        var next=tank.lightning(world.isThundering(),world.getBlockState(worldPosition.above()).is(Blocks.LIGHTNING_ROD));
        if(next!=tank){tank=next;flash();}
        setChanged();
    }
    private void flash(){
        glow=level.getGameTime()+30;
        light(true);
    }
    private void light(boolean active){
        if(!isRemoved() && getBlockState().getValue(LIT)!=active)
            level.setBlock(worldPosition,getBlockState().setValue(LIT,active),Block.UPDATE_CLIENTS);
    }
    void tick(){
        if(!(level instanceof ServerLevel world))return;
        long now=world.getGameTime();
        if(getBlockState().getValue(LIT) && now>=glow)light(false);
        if(paused())return;
        if(kind==Kind.DISTRIBUTOR){
            if(Math.floorMod(now+worldPosition.asLong(),5)!=0 || routing)return;
            routing=true;
            try{
                var faces=GridTransfer.faces(world,worldPosition,grid);
                if(faces==null)return;
                var before=grid.save();
                var transfer=grid.route(now,faces);
                if(transfer.isPresent()){
                    var tx=transfer.get();
                    if(last!=tx.from()){
                        if(last>=0)switches++;
                        since=now;
                    }
                    last=tx.from();
                    outputs[tx.to()]+=tx.amount();
                    moved[last]+=tx.amount();
                    witness();
                    flash();
                }
                if(transfer.isPresent() || !before.equals(grid.save()))setChanged();
            }finally{routing=false;}
        }else if(kind.period>0 && tank.fuel()>0 && tank.liquid()<ResonanceSources.CAPACITY){
            if(++clock<5)return;
            clock=0;
            var next=tank.advance(kind,GridFeed.sample(world,worldPosition),5);
            if(next!=tank){
                if(next.liquid()>tank.liquid())flash();
                tank=next;setChanged();
            }
        }
    }
    private static Item symbol(Role role){
        return switch(role){
            case FIRST -> Items.SUNFLOWER;
            case RESERVE -> Items.BARREL;
            case LAST -> Items.RED_DYE;
            case OUT -> Items.HOPPER;
            case AUX -> Items.BUCKET;
            case OFF -> Items.BARRIER;
        };
    }
    @Override public Dial dial(){
        if(kind==Kind.DISTRIBUTOR)return null;
        return Dial.of(Cue.Gauge.FILL,tank.liquid()/(double)ResonanceSources.CAPACITY);
    }
    @Override public List<Figure> figures(ServerPlayer p){
        if(owner==null || !owner.equals(p.getUUID()) && !p.isCreative())return List.of();
        if(kind!=Kind.DISTRIBUTOR)return List.of(
                Figure.of(Figure.COUNT,getBlockState().getBlock(),tank.liquid()+"/450 R"),
                Figure.of(Figure.FUEL,Items.CLOCK,"+"+tank.fuel()+" R"));
        var lines=new ArrayList<Figure>();
        for(var d:Direction.values()){
            int i=d.get3DDataValue();
            lines.add(Figure.of(Figure.COUNT,symbol(grid.role(i)),d.getName()+" · "+grid.role(i).label));
        }
        return lines;
    }
    void use(ServerPlayer p,ItemStack held,Direction side){
        if(!ResonanceWorks.allowed(p,kind) || !p.level().mayInteract(p,worldPosition))return;
        if(owner!=null && !owner.equals(p.getUUID()) && !p.isCreative()){
            Cue.no(p,worldPosition,Why.OWNED);return;
        }
        if(owner==null)bind(p);
        if(held.isEmpty() && commissioned)SpellPractice.inspect(p,owner,
                List.of(kind==Kind.DISTRIBUTOR?Work.DISTRIBUTION:Work.GENERATION));
        if(kind==Kind.DISTRIBUTOR){
            int i=side.get3DDataValue();
            if(held.is(Items.COMPASS)){
                if(!grid.set(i,grid.role(i).turn(1))){
                    Cue.no(p,worldPosition,Why.FULL);return;
                }
                reconfigured++;
                level.invalidateCapabilities(worldPosition);
                level.updateNeighborsAt(worldPosition,getBlockState().getBlock());
                p.getCooldowns().addCooldown(Items.COMPASS,8);
                setChanged();
                Cue.show(p,worldPosition,new ItemStack(symbol(grid.role(i))));
                return;
            }
            if(!held.isEmpty()){Cue.want(p,worldPosition,new ItemStack(Items.COMPASS));return;}
            var lines=new ArrayList<Component>();
            lines.add(Component.literal((paused()?"Ⅱ ":"◆ ")+kind.label));
            for(Direction d:Direction.values()){
                int port=d.get3DDataValue();
                lines.add(Component.translatable("exile_core.grid.port",(last==port?"→ ":"")+d.getName(),
                        grid.role(port).label,grid.held(port),grid.role(port).output()?outputs[port]:moved[port]));
            }
            lines.add(Component.translatable("exile_core.grid.priority"));
            Cue.read(p,lines);
        }else {
            var next=feed.load(p,held,side,kind,tank);
            if(next==null)return;
            if(next!=tank){
                if(next.liquid()>tank.liquid())flash();
                tank=next;setChanged();
                p.getInventory().setChanged();
                Cue.glance(p,worldPosition,Cue.Gauge.FILL,tank.liquid()/(double)ResonanceSources.CAPACITY);
            }else if(held.isEmpty()){
                Cue.read(p,List.of(Component.literal((paused()?"Ⅱ ":"◆ ")+kind.label),
                        Component.translatable("exile_core.grid.level",tank.liquid(),ResonanceSources.CAPACITY,tank.fuel()),
                        Component.literal(kind.hint),Component.translatable("exile_core.grid.gate",kind.act,kind.arcana)));
            }else Cue.no(p,worldPosition,tank.fuel()>0?Why.FULL:Why.WRONG_TOOL);
        }
    }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider lookup){
        super.saveAdditional(tag,lookup);
        if(commissioned)tag.putBoolean("Commissioned",true);
        if(owner!=null)tag.putUUID("Operator",owner);
        if(bolt!=null)tag.putUUID("LastStrike",bolt);
        if(kind!=Kind.DISTRIBUTOR){
            tag.putInt("Liquid",tank.liquid());tag.putInt("Allowance",tank.fuel());
            tag.putInt("Ticks",tank.elapsed());tag.putInt("Sample",clock);
            return;
        }
        var saved=grid.save();
        for(int i=0;i<6;i++){
            tag.putString("Role"+i,saved.modes().get(i));
            tag.putInt("Held"+i,saved.held().get(i));
            tag.putLong("Sent"+i,moved[i]);tag.putLong("Out"+i,outputs[i]);
        }
        tag.putLong("Switches",switches);tag.putLong("RoleEdits",reconfigured);tag.putLong("Since",since);
        tag.putInt("Last",last);tag.putInt("Refill",saved.needs());
        tag.putLong("WaterWait",saved.after().get(0));tag.putLong("StockWait",saved.after().get(1));
        tag.putInt("NextFrom",saved.from());tag.putInt("NextTo",saved.to());
    }
    @Override public Set<String> spilledKeys(){return Set.of("Operator","Commissioned","LastStrike","WaterWait","StockWait","Refill","Since");}
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider lookup){
        super.loadAdditional(tag,lookup);
        commissioned=tag.hasUUID("Operator") && tag.getBoolean("Commissioned");
        owner=tag.hasUUID("Operator")?tag.getUUID("Operator"):null;
        bolt=tag.hasUUID("LastStrike")?tag.getUUID("LastStrike"):null;
        if(kind!=Kind.DISTRIBUTOR){
            tank=new Tank(Math.clamp(tag.getInt("Liquid"),0,ResonanceSources.CAPACITY),
                    Math.clamp(tag.getInt("Allowance"),0,kind.allowance),
                    Math.clamp(tag.getInt("Ticks"),0,Math.max(0,kind.period-1)));
            clock=Math.clamp(tag.getInt("Sample"),0,4);
            return;
        }
        if(!tag.contains("Role0"))return;
        var roles=new ArrayList<String>();
        var amounts=new ArrayList<Integer>();
        for(int i=0;i<6;i++){
            var role=tag.getString("Role"+i);
            try{Role.valueOf(role);}catch(IllegalArgumentException e){role=Role.OFF.name();}
            int n=Math.clamp(tag.getInt("Held"+i),0,ResonanceGrid.CAPACITY);
            roles.add(n>0 && !Role.valueOf(role).input()?Role.FIRST.name():role);
            amounts.add(n);moved[i]=Math.max(0,tag.getLong("Sent"+i));
            outputs[i]=Math.max(0,tag.getLong("Out"+i));
        }
        switches=Math.max(0,tag.getLong("Switches"));
        since=tag.getLong("Since");reconfigured=Math.max(0,tag.getLong("RoleEdits"));
        last=Math.clamp(tag.getInt("Last"),-1,5);
        var after=List.of(tag.contains("WaterWait")?tag.getLong("WaterWait"):Long.MIN_VALUE,
                tag.contains("StockWait")?tag.getLong("StockWait"):Long.MIN_VALUE);
        grid=ResonanceGrid.read(new ResonanceGrid.Saved(roles,amounts,tag.getInt("Refill"),after,
                tag.getInt("NextFrom"),tag.getInt("NextTo")));
    }
}
