package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.spellcraft.RuneGarden;
import com.cybersicilian.exile_core.compat.botania.GardenFlowers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;

import com.cybersicilian.exile_core.compat.ars.runes.RuneMeters.Step;
import static com.cybersicilian.exile_core.compat.ars.runes.RuneSites.Type.*;
import static com.cybersicilian.exile_core.compat.ars.runes.RuneTending.item;

/** One pulse completes one native recipe operation. Plants, composter level, bowl contents
 * and real stock carry all in-progress work through unloads and interruptions. */
record RuneNursery(RuneTending work,RuneStock stock){
    private static final String BLUE="botania:blue_mystical_petal",CYAN="botania:cyan_mystical_petal";
    private static final int PETAL_LIMIT=12, MEAL_LIMIT=6;
    private boolean measured(Step step,boolean used){
        if(used)work.node().meters.record(step);
        return used;
    }
    private ServerLevel world(){return work.world();}
    boolean advance(){
        var sites=work.node().sites;
        Item flower=item("botania:hydroangeas"),blue=item(BLUE),cyan=item(CYAN);
        if(flower==Items.AIR || blue==Items.AIR || cyan==Items.AIR)return false;
        // Never consume a seed or begin a new batch at the stock limit.
        if(stock.count(flower)>=RuneGarden.STOCK)return false;
        for(var site:sites.of(BASIN))if(work.valid(site) && work.access(site.pos().above())
                && basin(site.pos(),flower,blue,cyan))return true;
        var beds=sites.of(SOIL);
        for(int i=0;i<beds.size();i++){
            int index=(sites.cursor+i)%beds.size();
            var site=beds.get(index);
            if(!work.valid(site) || !grow(site))continue;
            sites.cursor=(index+1)%beds.size();
            return true;
        }
        for(var site:sites.of(COMPOST))if(work.valid(site) && work.access(site.pos().above())
                && compost(site.pos()))return true;
        return false;
    }
    private boolean basin(BlockPos at,Item flower,Item blue,Item cyan){
        var stockpile=new RuneGarden.Basket(stock.count(blue),stock.count(cyan),stock.count(Items.WHEAT_SEEDS),
                stock.count(flower),stock.count(Items.WATER_BUCKET),stock.fits(new ItemStack(flower)));
        var step=GardenFlowers.next(world(),at,stockpile,blue,cyan,stock.sample(Items.WHEAT_SEEDS),flower);
        var input=switch(step){
            case WAIT->Items.AIR;
            case WATER->Items.WATER_BUCKET;
            case BLUE->blue;
            case CYAN->cyan;
            case SEED->Items.WHEAT_SEEDS;
        };
        if(input==Items.AIR)return false;
        if(step==RuneGarden.Step.SEED){
            int before=stock.count(flower);
            boolean brewed=stock.collect(at,flower,()->offer(at,input));
            if(brewed && stock.count(flower)==before+1){
                work.node().meters.record(Step.BREWED);
                work.node().works.witness(com.cybersicilian.exile.rules.spellcraft.SpellStudy.Work.NURSERY);
            }
            return measured(Step.SEED,brewed);
        }
        return measured(switch(step){
            case WATER->Step.WATER;
            case BLUE->Step.BLUE;
            case CYAN->Step.CYAN;
            default->throw new IllegalStateException("Unexpected bowl operation");
        },offer(at,input));
    }
    private boolean offer(BlockPos at,Item item){
        return stock.use(item,one->{
            ItemEntity entity=new ItemEntity(world(),at.getX()+.5,at.getY()+.8,at.getZ()+.5,one.copy());
            if(!GardenFlowers.offer(world(),at,entity))return false;
            one.setCount(0);
            // The engine changes a handled water bucket into an empty one. Keep only its real remainder.
            if(entity.isAlive() && !entity.getItem().isEmpty())stock.give(entity.getItem());
            return true;
        });
    }
    private boolean grow(RuneSites.Site site){
        if(!site.state().equals(BLUE) && !site.state().equals(CYAN))return false;
        var petal=item(site.state());
        BlockPos at=site.pos().above();
        if(!work.access(at) || !work.access(at.above()) || !(petal instanceof BlockItem buried))return false;
        var lower=world().getBlockState(at);
        var upper=world().getBlockState(at.above());
        if(lower.isAir()){
            if(!upper.isAir() || stock.count(petal)>=PETAL_LIMIT)return false;
            return measured(Step.SOW,stock.use(petal,one->work.plant(at,one,false)));
        }
        if(lower.is(buried.getBlock()) && upper.isAir()){
            return measured(Step.MEAL,stock.use(Items.BONE_MEAL,one->{
                BoneMealItem.applyBonemeal(one,world(),at,work.owner());
                return one.isEmpty();
            }));
        }
        if(!RuneSites.key(lower).equals(site.state().replace("_mystical_petal","_tall_mystical_flower"))
                || !upper.is(lower.getBlock()) || !lower.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                || lower.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)!=DoubleBlockHalf.LOWER
                || upper.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)!=DoubleBlockHalf.UPPER)return false;
        // This pack's tall flower drops a single lower-half item. Refuse another loot table or
        // recipe instead of assuming four petals, manufacturing a drop, or erasing a remainder.
        var drops=Block.getDrops(lower,world(),at,null,null,ItemStack.EMPTY);
        if(drops.size()!=1 || drops.getFirst().getCount()!=1 || !drops.getFirst().is(lower.getBlock().asItem()))return false;
        var input=CraftingInput.of(1,1,List.of(drops.getFirst()));
        var recipe=world().getRecipeManager().getRecipeFor(RecipeType.CRAFTING,input,world());
        if(recipe.isEmpty())return false;
        var transform=recipe.get().value();
        var out=transform.assemble(input,world().registryAccess());
        if(!out.is(petal) || out.getCount()!=4 || !stock.fits(out)
                || transform.getRemainingItems(input).stream().anyMatch(s->!s.isEmpty()))return false;
        if(!world().removeBlock(at,false))return false;
        stock.give(out);
        return measured(site.state().equals(BLUE)?Step.BLUE_BATCH:Step.CYAN_BATCH,true);
    }
    private boolean compost(BlockPos at){
        var state=world().getBlockState(at);
        if(!state.is(Blocks.COMPOSTER) || stock.count(Items.BONE_MEAL)>=MEAL_LIMIT)return false;
        int level=state.getValue(ComposterBlock.LEVEL);
        if(level==8)return measured(Step.EXTRACT,stock.collect(at,Items.BONE_MEAL,()->{
            ComposterBlock.extractProduce(work.owner(),state,world(),at);
            return world().getBlockState(at)!=state;
        }));
        if(level>=7)return false;
        // Wheat first. Protect the stock of seeds for the apothecary from composting.
        Item item=stock.count(Items.WHEAT)>0?Items.WHEAT:Items.WHEAT_SEEDS;
        if(item==Items.WHEAT_SEEDS && stock.count(item)<=RuneGarden.STOCK)return false;
        return measured(Step.COMPOST,stock.use(item,one->{
            ComposterBlock.insertItem(work.owner(),state,world(),one,at);
            return one.isEmpty();
        }));
    }
}
