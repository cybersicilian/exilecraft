package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.body.BodyTemperature;
import com.cybersicilian.exile_core.work.CrankedBlockEntity;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Worker;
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
public final class Workshop {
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
        add(LEFT_TO_SET,"clay for a partly formed piece or an empty hand at a partly turned crank",
                "Leave enough material for the current piece and step away for ten seconds.",
                c->station(c) && c.l.getBlockEntity(c.b) instanceof ClayFormingBlockEntity be && be.form().voxels()>0
                        || c.edit() && c.h.isEmpty() && c.l.getBlockEntity(c.b) instanceof CrankedBlockEntity crank && crank.inProgress(),
                c->{
                    if(c.l.getBlockEntity(c.b) instanceof CrankedBlockEntity crank) {
                        if(!FieldMarks.place(c,"piece",0,200))return false;
                        var job=UUID.randomUUID();
                        crank.reserve(job);
                        FieldMarks.get(c.l).sites.get(c.b.asLong()).putUUID("job",job);
                        return true;
                    }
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
        add(SHERD_READER,"a pottery sherd","Find the rest of the pot. Brush the spot with this sherd in your other hand.",
                c->sherd(c.h),BuriedPots::read);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(BuriedPots::brush);
        ClayGuard.init();
    }
    private static boolean station(PerkAction c) {
        if(!c.edit() || !c.h.is(PotteryRegistry.CLAY))return false;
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
        if(site.hasUUID("job"))return turn(l,b,site,now);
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

    private record SelfTurning(ServerPlayer body, BlockPos pos) implements Worker {
        public boolean unattended() { return true; }
        public boolean spends() { return true; }
        public boolean bulk() { return false; }
        public int level(com.cybersicilian.exile.rules.Skill skill) { return 1; }
        public void receive(ItemStack stack) { Block.popResource(body.serverLevel(),pos,stack); }
        public void cue(java.util.function.Consumer<ServerPlayer> show) {}
    }

    private static boolean turn(ServerLevel l,BlockPos b,CompoundTag site,long now) {
        var job=site.getUUID("job");
        if(!(l.getBlockEntity(b) instanceof CrankedBlockEntity crank) || !crank.reserved(job)
                || !(crank instanceof Workable.Station station) || !crank.inProgress())return false;
        var p=Characters.awake(l.getServer(),site.getUUID("owner"));
        if(p==null || p.level()!=l)return true;
        if(!has(p,LEFT_TO_SET) || !allowed(p,b) || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(l,b,p))return false;
        if(p.blockPosition().closerThan(b,5)){
            site.putLong("end",now+200);
            return true;
        }
        if(now<site.getLong("end"))return true;
        if(!station.stroke(new SelfTurning(p,b),ItemStack.EMPTY) || !crank.inProgress())return false;
        crank.reserve(job);
        site.putLong("end",now+station.strokeTicks());
        FieldMarks.get(l).setDirty();
        return true;
    }

    public static void crafted(ServerPlayer p,ItemStack out){
        if (out.isEmpty() || !com.cybersicilian.exile_core.event.NicheActs.real(p)) return;
        if(has(p,OFF_THE_BENCH) && FieldObjects.packable(out) && ready(p,"bid",200)){
            for(var m:near(p,Mob.class,10)){
                if(!town(m) || !m.hasLineOfSight(p) || m.getLookAngle().dot(p.getEyePosition().subtract(m.getEyePosition()).normalize())<.4)continue;
                int price=isKintsugi(out)?6:out.isDamageableItem()?3:1;
                offers.put(p,new Bid(m.getUUID(),out.copyWithCount(1),p.level().getGameTime()+400,price));
                tell(p,m,com.cybersicilian.exile_core.purse.BeadText.format(price)+" for "+label(out)+"?  Alt + Use");
                break;
            }
        }
        if(!has(p,OFFCUTS) || out.getItem() instanceof DyeItem || marked(out,"offcut"))return;
        ItemStack scrap;
        if(out.has(DataComponents.FOOD) || out.getItem() instanceof PotionItem)
            scrap=named(Items.BROWN_DYE,"Rind");
        else if(out.isDamageableItem() || name(out).startsWith("cut_"))
            scrap=named(Items.GRAY_DYE,"Slag");
        else if(name(out).startsWith("unfired_") || out.is(Items.DECORATED_POT))
            scrap=named(Items.RED_DYE,"Clay Ochre");
        else if(out.is(net.minecraft.tags.ItemTags.WOOL_CARPETS) || out.is(net.minecraft.tags.ItemTags.BANNERS))
            scrap=named(Items.STRING,"Loose Thread");
        else return;
        mark(scrap,"offcut","scrap");
        give(p,scrap);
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
}
