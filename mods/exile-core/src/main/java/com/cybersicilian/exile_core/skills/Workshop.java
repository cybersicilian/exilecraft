package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.body.BodyTemperature;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.pottery.ClayFormingBlockEntity;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import static com.cybersicilian.exile_core.skills.SuperAndFightWaveOnePerks.*;
import static com.cybersicilian.exile_core.skills.OddJobsWaveNinePerks.*;

/** Commit the same workpiece at the forming station. Bids identify both buyer and finished stack. */
final class Workshop {
    private Workshop(){}
    private record Bid(UUID buyer,ItemStack goods,long until,int price){}
    private static final Map<ServerPlayer,Bid> offers=new WeakHashMap<>();

    static void init(){
        add(OFF_THE_BENCH,"a buyer and the item they bid on","Accept the bid by showing the buyer the finished piece.",
            Workshop::bid,c->{
                Bid sale=offers.remove(c.p);
                if(sale==null)return false;
                c.h.shrink(1);
                Purse.add(c.p,sale.price);
                sound(c.mob,SoundEvents.VILLAGER_YES,1);
                return true;
            });
        add(LEFT_TO_SET,"clay balls and a partly formed piece","Leave enough clay to finish the piece. Step away for ten seconds.",
                c->station(c) && c.l.getBlockEntity(c.b) instanceof ClayFormingBlockEntity be && be.form().voxels()>0,
                c->{
                    if(!(c.l.getBlockEntity(c.b) instanceof ClayFormingBlockEntity be) || !be.pull(c.p,c.h,true))return false;
                    if(!FieldMarks.place(c,"piece",0,200))return false;
                    var site=FieldMarks.get(c.l).sites.get(c.b.asLong());
                    site.putString("pattern",be.result().toString());
                    site.putLongArray("layers",be.form().layers());
                    return true;
                });
        add(ONE_PULL,"clay balls at a forming board","Choose a pot pattern and pull the whole piece at once.",
                c->station(c) && c.l.getBlockEntity(c.b) instanceof ClayFormingBlockEntity be
                        && be.result()!=null && be.result().getPath().endsWith("_pot"),
                c->c.l.getBlockEntity(c.b) instanceof ClayFormingBlockEntity be && be.pull(c.p,c.h,false));
        add(COOL_POT,"water bucket and a decorated pot","Fill the pot to cool the room until the water evaporates.",
                c->c.edit() && c.h.is(Items.WATER_BUCKET) && c.s.is(Blocks.DECORATED_POT),
                c->{
                    if(!FieldMarks.place(c,"coolPot",1,12000))return false;
                    give(c.p,new ItemStack(Items.BUCKET));
                    sound(c.p,SoundEvents.BUCKET_EMPTY,1);
                    return true;
                });
        add(KINTSUGI,"gold nugget and four pottery sherds","Mend the sherds with gold. Keep the four designs on the pot.",
                c->c.h.is(Items.GOLD_NUGGET) && sherd(c.o),Workshop::mend);
        add(SHERD_READER,"a pottery sherd","Read its excavation site and look for undisturbed sediment nearby.",
                c->sherd(c.h),Workshop::readSherd);
        ClayGuard.init();
    }
    private static boolean station(PerkAction c) {
        if(!c.edit() || !c.h.is(Items.CLAY_BALL))return false;
        var sites=FieldMarks.get(c.l).sites;
        return sites.size()<4096 && !sites.containsKey(c.b.asLong());
    }
    static boolean tick(ServerLevel l,BlockPos b,CompoundTag site){
        if(!name(l.getBlockState(b)).equals(site.getString("block")))return false;
        long now=l.getGameTime();
        if(site.getString("kind").equals("coolPot")){
            if(now>=site.getLong("end"))return false;
            if(now%40==0)for(var p:l.players())if(p.blockPosition().closerThan(b,5)
                    && l.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),b.above().getCenter(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p))
                    .getType()==net.minecraft.world.phys.HitResult.Type.MISS)BodyTemperature.coolFor(p,60);
            return true;
        }
        if(!(l.getBlockEntity(b) instanceof ClayFormingBlockEntity be) || be.result()==null
                || !site.getString("pattern").equals(be.result().toString())
                || !Arrays.equals(site.getLongArray("layers"),be.form().layers()))return false;
        var p=Characters.awake(l.getServer(),site.getUUID("owner"));
        if(p!=null && p.level()==l && p.blockPosition().closerThan(b,5)){
            site.putLong("end",now+200);
            return true;
        }
        if(now<site.getLong("end"))return true;
        be.completePaid(p);
        return false;
    }

    static void crafted(ServerPlayer p,ItemStack out){
        if(has(p,OFF_THE_BENCH) && FieldObjects.packable(out) && ready(p,"bid",200)){
            for(var m:near(p,Mob.class,10)){
                if(!town(m) || !m.hasLineOfSight(p) || m.getLookAngle().dot(p.getEyePosition().subtract(m.getEyePosition()).normalize())<.4)continue;
                int price=isKintsugi(out)?6:out.isDamageableItem()?3:1;
                offers.put(p,new Bid(m.getUUID(),out.copyWithCount(1),p.level().getGameTime()+400,price));
                tell(p,m,com.cybersicilian.exile_core.purse.BeadText.format(price)+" for "+label(out)+"?  Alt + Use");
                break;
            }
        }
        if(!has(p,OFFCUTS) || !ready(p,"offcut",60))return;
        // Both are actual pigments, usable in the dye vat or to colour terracotta before glazing.
        if(out.has(DataComponents.FOOD)) give(p,named(Items.BROWN_DYE,"Rind"));
        else if(out.isDamageableItem())give(p,named(Items.GRAY_DYE,"Slag"));
    }
    private static boolean bid(PerkAction c){
        var offer=offers.get(c.p);
        return offer!=null && c.now<offer.until && c.mob!=null && c.mob.isAlive() && c.mob.hasLineOfSight(c.p)
                && c.mob.getUUID().equals(offer.buyer) && ItemStack.isSameItemSameComponents(offer.goods,c.h);
    }
    private static boolean sherd(ItemStack s){return !s.isEmpty() && name(s).endsWith("_pottery_sherd");}
    private static boolean mend(PerkAction c){
        var pieces=new ArrayList<ItemStack>();
        pieces.add(c.o);
        for(var s:c.p.getInventory().items)if(sherd(s))pieces.add(s);
        if(pieces.stream().mapToInt(ItemStack::getCount).sum()<4)return false;
        var designs=new ArrayList<Optional<Item>>();
        for(var s:pieces)while(!s.isEmpty() && designs.size()<4){
            designs.add(Optional.of(s.getItem()));s.shrink(1);
        }
        var pot=new ItemStack(Items.DECORATED_POT);
        pot.set(DataComponents.POT_DECORATIONS,new PotDecorations(designs.get(0),designs.get(1),designs.get(2),designs.get(3)));
        markKintsugi(pot);
        sign(pot,"Gold-Mended Pot");
        crafted(c.p,pot);
        return c.make(pot);
    }
    private static boolean readSherd(PerkAction c){
        var d=tag(c.h);
        if(!d.contains("exile_dig") || !c.l.dimension().location().toString().equals(d.getString("exile_dig_world")))return false;
        var site=BlockPos.of(d.getLong("exile_dig"));
        if(c.l.hasChunkAt(site))for(var pos:BlockSense.near(c.l,site,12,s->s.getBlock() instanceof BrushableBlock,1)){
            line(c.p,c.p.getEyePosition(),pos.getCenter());return c.say(pos.toShortString());
        }
        return c.say(site.toShortString());
    }
    static void excavated(net.minecraft.world.entity.item.ItemEntity drop){
        if(!sherd(drop.getItem()) || !(drop.level() instanceof ServerLevel l) || tag(drop.getItem()).contains("exile_dig"))return;
        for(var b:BlockPos.withinManhattan(drop.blockPosition(),1,1,1))
            if(l.getBlockState(b).getBlock() instanceof BrushableBlock){
                var site=b.immutable();
                var stack=drop.getItem().copy();
                CustomData.update(DataComponents.CUSTOM_DATA,stack,t->{
                    t.putLong("exile_dig",site.asLong());
                    t.putString("exile_dig_world",l.dimension().location().toString());
                });
                drop.setItem(stack);return;
            }
    }
}
