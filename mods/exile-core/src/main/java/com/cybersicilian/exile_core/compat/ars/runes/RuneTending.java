package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.spellcraft.RuneGarden;
import com.cybersicilian.exile.rules.spellcraft.RuneGarden.Bed;
import com.cybersicilian.exile_core.compat.botania.GardenFlowers;
import com.mojang.authlib.GameProfile;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import static com.cybersicilian.exile_core.compat.ars.runes.RuneSites.Type.*;

/** Site controls share the circuit's activation payment and cooldown. One pulse can change
 * one bed, feed one item or advance one production step. No global scan or chunk tickets. */
record RuneTending(ServerLevel world,RuneEntity node,ServerPlayer owner){
    private static final GameProfile GARDENER=new GameProfile(
            UUID.nameUUIDFromBytes("exile_core:rune_gardener".getBytes(StandardCharsets.UTF_8)),"[Rune Garden]");
    static boolean run(ServerLevel w,RuneEntity node){
        var owner=node.operator();
        if(!RuneSites.usable(w,owner,node.getBlockPos()))return false;
        var work=new RuneTending(w,node,owner);
        return node.work(1,work::advance);
    }
    private boolean advance(){
        var barrels=node.sites.of(BARREL);
        var mark=node.circuit.mark();
        if(barrels.size()!=(mark==Mark.FEED?2:1))return false;
        var stock=RuneStock.find(world,owner,barrels.getFirst());
        if(stock==null)return false;
        return switch(mark){
            case PLACE->replace(stock);
            case NURSERY->botania() && new RuneNursery(this,stock).advance();
            case FEED->botania() && feed(stock,RuneStock.find(world,owner,barrels.getLast()));
            default->false;
        };
    }
    static boolean botania(){return ModList.get().isLoaded("botania");}
    boolean access(BlockPos pos){return RuneSites.usable(world,owner,pos);}
    boolean valid(RuneSites.Site site){return access(site.pos()) && site.same(world.getBlockState(site.pos()));}
    static Item item(String id){
        var key=ResourceLocation.tryParse(id);
        return key==null?Items.AIR:BuiltInRegistries.ITEM.getOptional(key).orElse(Items.AIR);
    }
    private boolean replace(RuneStock stock){
        var beds=node.sites.of(BED);
        for(int i=0;i<beds.size();i++){
            int index=(node.sites.cursor+i)%beds.size();
            var bed=beds.get(index);
            BlockPos at=bed.pos();
            if(!access(at) || !access(at.below()))continue;
            var state=world.getBlockState(at);
            var block=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(bed.id())).orElse(Blocks.AIR);
            boolean hydro=bed.id().equals("botania:hydroangeas");
            if(bed.same(state)){
                // Retry a lost binding on our surviving flower, never uproot it or retarget a bound one.
                if(hydro && botania() && bed.binding()!=null && access(bed.binding())
                        && GardenFlowers.spreader(world,at)==null && GardenFlowers.bind(world,at,bed.binding())){
                    node.meters.record(RuneMeters.Step.REBIND);
                    return true;
                }
                continue;
            }
            Bed status=state.isAir()?Bed.EMPTY:hydro && state.is(Blocks.DEAD_BUSH)?Bed.DEAD:Bed.FOREIGN;
            if(status==Bed.FOREIGN || !hydro && (!(block instanceof BushBlock)
                    || block instanceof DoublePlantBlock || block.defaultBlockState().hasBlockEntity()))continue;
            Item input=block.asItem();
            if(!(input instanceof BlockItem planting) || planting.getBlock()!=block)continue;
            boolean ready=!hydro || botania() && bed.binding()!=null && access(bed.binding())
                    && GardenFlowers.canBind(world,at,bed.binding());
            if(!RuneGarden.replace(status,true,stock.count(input)>0,ready,world.getGameTime(),node.sites.next))continue;
            if(!stock.use(input,one->plant(at,one,status==Bed.DEAD)))continue;
            node.meters.record(RuneMeters.Step.PLANT);
            if(hydro)node.meters.record(RuneMeters.Step.HYDRO);
            if(bed.same(world.getBlockState(at)) && (!hydro || GardenFlowers.bind(world,at,bed.binding()))){
                if(hydro)node.meters.record(RuneMeters.Step.BOUND);
                node.works.witness(com.cybersicilian.exile.rules.spellcraft.SpellStudy.Work.PLANTING);
            }
            node.sites.cursor=(index+1)%beds.size();
            node.sites.next=world.getGameTime()+(hydro?RuneGarden.STAGGER:0);
            return true;
        }
        return false;
    }
    boolean plant(BlockPos at,ItemStack one,boolean clear){
        if(!(one.getItem() instanceof BlockItem item) || !access(at) || !access(at.below()))return false;
        var before=world.getBlockState(at);
        if(clear?!before.is(Blocks.DEAD_BUSH):!before.isAir())return false;
        if(!item.getBlock().defaultBlockState().canSurvive(world,at))return false;
        var player=FakePlayerFactory.get(world,GARDENER);
        var hand=InteractionHand.MAIN_HAND;
        var old=player.getItemInHand(hand);
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,80);
        var hit=new BlockHitResult(at.getBottomCenter(),Direction.UP,at.below(),false);
        player.setItemInHand(hand,one);
        try{
            if(clear && !world.setBlock(at,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS))return false;
            var placement=new BlockPlaceContext(new UseOnContext(player,hand,hit));
            if(!placement.getClickedPos().equals(at) || !placement.canPlace())return false;
            item.place(placement);
            if(world.getBlockState(at).is(item.getBlock())){
                one.setCount(0);
                return true;
            }
            // A native placement consumed and immediately broke counts once. Never refund a drop.
            return one.isEmpty();
        }finally{
            player.setItemInHand(hand,old);
            if(clear && !one.isEmpty() && world.getBlockState(at).isAir())world.setBlock(at,before,Block.UPDATE_CLIENTS);
        }
    }
    private boolean feed(RuneStock first,RuneStock second){
        var flowers=node.sites.of(FEED);
        if(second==null || flowers.size()!=1 || !valid(flowers.getFirst()))return false;
        var at=flowers.getFirst().pos();
        if(!node.feeder.canServe(at))return false;
        int index=node.feeder.potato()?1:0;
        var stock=index==0?first:second;
        var food=index==0?Items.CARROT:Items.BAKED_POTATO;
        var sample=stock.sample(food);
        if(sample.isEmpty() || !GardenFlowers.hungry(world,at,sample))return false;
        if(!stock.use(food,one->{
            var meal=new ItemEntity(world,at.getX()+.5,at.getY()+.15,at.getZ()+.5,one.copy(),0,0,0);
            meal.setPickUpDelay(120);
            if(!world.addFreshEntity(meal))return false;
            node.feeder.sent(meal,world.getGameTime());
            one.setCount(0);
            return true;
        }))return false;
        return true;
    }
}
