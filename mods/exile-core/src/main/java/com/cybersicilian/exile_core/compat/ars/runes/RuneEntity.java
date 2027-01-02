package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.spellcraft.RuneLogic;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile.rules.spellcraft.RuneMaterials.Surface;
import com.cybersicilian.exile_core.compat.ars.ArsCards;
import com.cybersicilian.exile_core.compat.ars.WorkshopWards;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.resources.ResourceLocation;
import com.cybersicilian.exile_core.compat.ars.ArsSpellcraft;
import com.cybersicilian.exile_core.spellcraft.*;
import com.cybersicilian.exile_core.spellcraft.deck.*;
import com.hollingsworth.arsnouveau.api.registry.SpellCasterRegistry;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.api.ArsNouveauAPI;
import com.hollingsworth.arsnouveau.api.spell.AbstractEffect;
import com.hollingsworth.arsnouveau.api.spell.IFilter;
import com.hollingsworth.arsnouveau.common.items.SpellParchment;
import com.hollingsworth.arsnouveau.common.spell.method.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;

/** Server-only activation. The sentry supplies the casting identity, never the player's mana.
 * The transferable charge, spell and trigger edges live on this block, including on reload. */
@com.cybersicilian.exile_core.keep.KeepsState.Exempt("The installed page and binder are returned once. Site enrolments and the listening reserve belong to this location.")
public final class RuneEntity extends BlockEntity {
    private static final ArsCards CARDS=new ArsCards();
    ItemStack parchment=ItemStack.EMPTY;
    private RuneLogic logic=new RuneLogic();
    UUID owner;
    Direction face=Direction.NORTH;
    private int cost, nativeCost, circle;
    private boolean batch,permitted;
    private long spent,casts;
    RuneMeters meters=new RuneMeters();
    final RuneSites sites=new RuneSites(this);
    final RuneWorks works=new RuneWorks(this);
    final RuneFeeder feeder=new RuneFeeder(this);
    final RuneHarvest harvest=new RuneHarvest(this);
    private boolean gatherWaiting,plotWaiting;
    boolean onRipening(){return batch && logic.mode()==RuneLogic.When.RIPE;}
    boolean surveyedInput(){
        if(!validated && !parchment.isEmpty() && logic.mode()==RuneLogic.When.RIPE)validatePage();
        return onRipening();
    }
    private boolean resting(){return onRipening()?!harvest.pending():gatherWaiting;}
    @Override public void setRemoved(){harvest.detach();feeder.detach();super.setRemoved();}
    @Override public void onChunkUnloaded(){harvest.detach();feeder.detach();super.onChunkUnloaded();}
    boolean canSurvey(){return batch || circuit.mark().survey();}
    ServerPlayer operator(){
        return owner!=null && level instanceof ServerLevel w && w.getPlayerByUUID(owner) instanceof ServerPlayer p?p:null;
    }
    boolean work(int fee,java.util.function.BooleanSupplier action){
        if(!clearSite() || !live())return false;
        int price=floor.charge(fee,true);
        if(logic.receive(level.getGameTime(),price,()->action.getAsBoolean()?price:0)!=RuneLogic.Result.FIRED)return false;
        spent+=price;casts++;light(live());setChanged();return true;
    }
    private boolean validated, siteOpen, restorative;
    private Surface floor=Surface.PLAIN;
    Surface floor(){return floor;}
    void surface(boolean valid,Surface value){
        siteOpen=valid;
        floor=value;
        cost=floor.charge(nativeCost,restorative);
    }
    private List<Component> details(Component... lines){
        var rows=new ArrayList<>(RuneBenefits.details(floor,RuneGround.substrate(this),List.of(lines),restorative,nativeCost));
        if(circle>1)rows.add(Component.literal("◈ "+circle+(permitted?"":" · Check owner, Act and glyphs")));
        if(circuit.mark()==Mark.FEED)rows.add(Component.literal(feeder.reading()));
        if(canSurvey())rows.add(Component.literal("⌖ "+sites.entries.size()+" · "+casts+" actions · "+spent+" R"));
        return List.copyOf(rows);
    }
    private void price(Spell s){
        nativeCost=s==null?0:s.getCost();
        circle=s==null?0:ArsCards.circle(s);
        batch=RunePermit.plot(s);
        permitted=circle<=1 || RunePermit.authorized(operator(),s);
        restorative=RuneBenefits.restorative(s);
        cost=floor.charge(nativeCost,restorative);
    }

    final Circuit circuit=new Circuit(this);
    boolean receive(ServerLevel l,long now,UUID target,BlockPos block,Set<UUID> drops){
        if(!validated)validatePage();
        if(!clearSite() || !live() || logic.receive(now,cost,()->cast(l,worldPosition.getCenter().add(0,1.25,0),target,block,true,drops))!=RuneLogic.Result.FIRED)return false;
        setChanged();
        light(logic.power()>=cost);
        return true;
    }
    void flash(boolean on) {
        if(!isRemoved() && getBlockState().getValue(RuneBlock.ACTIVE)!=on)
            level.setBlock(worldPosition,getBlockState().setValue(RuneBlock.ACTIVE,on),Block.UPDATE_CLIENTS);
    }
    RuneEntity(BlockPos pos,BlockState state) {super(Runes.TYPE.get(),pos,state);}
    ItemStack removeSpell() {
        ItemStack previous=parchment;
        parchment=ItemStack.EMPTY;
        circuit.reset();
        if (Runes.SYLLABARY && previous.is(Runes.SIGN.get())) syncDrawing();
        sites.clear();plotWaiting=gatherWaiting=false;feeder.clear();works.clear();spent=casts=0;meters=new RuneMeters();
        owner=null;
        price(null);
        surface(false,Surface.PLAIN);
        setChanged();
        return previous;
    }
    private Spell spell(ItemStack stack) {
        if(!(stack.getItem() instanceof SpellParchment)) return null;
        var source=SpellCasterRegistry.from(stack);
        Spell s=source==null?null:source.getSpell();
        if(s==null || s.size()<2 || s.size()>32 || !s.isValid() || s.unsafeList().stream().anyMatch(g->!g.isEnabled()) || s.getCost()<=0) return null;
        var api=ArsNouveauAPI.getInstance();
        if(s.getCost()>RuneLogic.CAPACITY || s.unsafeList().stream().noneMatch(
                part->part instanceof AbstractEffect && !(part instanceof IFilter)))return null;
        if(!api.getSpellCraftingSpellValidator().validate(new ArrayList<>(s.unsafeList())).isEmpty()
                || !api.getSpellCastingSpellValidator().validate(new ArrayList<>(s.unsafeList())).isEmpty())return null;
        return s.getCastMethod() instanceof MethodProjectile || s.getCastMethod() instanceof MethodTouch ? s:null;
    }
    private static boolean key(ItemStack stack, String name) {
        return stack.is(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_core", "rune/"+name)));
    }

    /** A machine sits behind the rune so the spell can fly away from it. Harvest faces its crop.
     * Keep the previous level at a chunk boundary instead of arming a false rising edge. */
    private boolean signal(RuneLogic.When when) {
        if (!(level instanceof ServerLevel l)) return false;
        if (when == RuneLogic.When.PULSE) return l.hasNeighborSignal(worldPosition);
        if (when == RuneLogic.When.RIPE && batch) return false; // The survey owns this trigger.
        if (when.ward().isEmpty()) return false;
        Direction to = when == RuneLogic.When.RIPE ? face : face.getOpposite();
        BlockPos at = worldPosition.relative(to);
        return l.hasChunkAt(at) ? WorkshopWards.matches(when.ward().get(), l, at, to.getOpposite()) : logic.save().high();
    }

    private void mode(RuneLogic.When when) {
        harvest.detach();
        logic.configure(when,level.getGameTime(),level.getDayTime(),signal(when));
    }
    private static Component label(String key,Object... args) {
        return Component.translatable("exile_core.rune."+key,args);
    }
    private void status(ServerPlayer p,String key) {
        switch(key){
            case "locked" -> Cue.no(p,worldPosition,Why.OWNED);
            case "removed","fitted" -> Cue.mark(p,worldPosition);
            case "expensive" -> Cue.no(p,worldPosition,Why.UNSKILLED);
            case "controls" -> Cue.read(p,List.of(label("tools"),label("wards")));
            default -> Cue.no(p,worldPosition,Why.WRONG_TOOL);
        }
    }
    private Component reserve() {
        int casts=logic.power()/cost;
        if(casts==0) return label("low",cost-logic.power()).copy().withColor(0xEDB765);
        return (casts==1?label("one"):label("many",casts)).copy().withColor(0xB6D78B);
    }
    private Component trigger() {
        if(onRipening())return label("plots",harvest.count(),sites.of(RuneSites.Type.PLOT).size());
        String arrow=switch(face) {
            case NORTH -> "↑";
            case SOUTH -> "↓";
            case EAST -> "→";
            case WEST -> "←";
            default -> "";
        };
        return label(logic.mode().name().toLowerCase(Locale.ROOT)).copy()
                .append("   "+arrow+" ").append(label(face.getName()));
    }
    private Component upkeep() {
        return Component.empty().append(inlet.fitted()?label("conduit"):Component.empty())
                .append(label("upkeep",RuneBenefits.interval(floor)));
    }
    private void glance(ServerPlayer player){
        Cue.glance(player,worldPosition,Cue.Gauge.FILL,logic.power()/(double)RuneLogic.CAPACITY,
                new ItemStack(parchment.getItem()));
    }
    /** Only the inscriber and creative players receive the spell and charge. */
    public List<Component> inspection(ServerPlayer player) {
        return inspection(player,player.isShiftKeyDown());
    }
    private List<Component> inspection(ServerPlayer player,boolean expanded) {
        if(owner==null || (!owner.equals(player.getUUID()) && !player.isCreative()))return List.of();
        var site=RuneGround.inspect(this);
        if(!site.clear())return List.of(Component.literal("◇ ").append(RuneGround.reason(site)),
                label("charge",logic.power(),RuneLogic.CAPACITY));
        if(circuit.mark()!=Mark.BOLT && !parchment.isEmpty()){
            if(gatherWaiting){
                var wait=Component.literal("◇ "+circuit.summary());
                return expanded?details(wait,label("wait_gather"),label("charge",logic.power(),RuneLogic.CAPACITY))
                        :List.of(wait,label("wait_gather"));
            }
            if (circuit.mark() == Mark.SYLLABLE && level instanceof ServerLevel world) {
                var desk = Syllabary.source(world, this);
                String status = desk == null ? "Check binding or range" : desk.status(world);
                return details(Component.literal("Syllabary · " + status), label("charge",logic.power(),RuneLogic.CAPACITY));
            }
            var info=Component.literal((live()?"◆ ":"◇ ")+circuit.summary());
            var state=live()?label("listening"):label("low",1);
            return expanded?details(info,state,label("charge",logic.power(),RuneLogic.CAPACITY),upkeep())
                    :List.of(info,state);
        }
        if(parchment.isEmpty() || !validated || cost<=0)return List.of();
        if(!permitted)return List.of(Component.literal("◇ Circle "+circle+" · Check owner, Act and glyphs"),
                label("reserve",logic.power(),RuneLogic.CAPACITY,cost));
        if(onRipening() && resting()){
            var state=label(sites.of(RuneSites.Type.PLOT).isEmpty()?"mark_plots":"wait_plots");
            return expanded?details(state,trigger(),label("reserve",logic.power(),RuneLogic.CAPACITY,cost))
                    :List.of(state,trigger());
        }
        var written=SpellCasterRegistry.from(parchment);
        var spell=written==null?null:written.getSpell();
        String name=spell==null?null:spell.name();
        var title=Component.empty().append(Component.literal(logic.power()>=cost?"◆ ":"◇ ")
                .withColor(logic.power()>=cost?0xB6D78B:0xEDB765));
        if(name!=null && !name.isBlank()) {
            String text=name.replaceAll("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}§]"," ").strip();
            if(text.codePointCount(0,text.length())>18)text=text.substring(0,text.offsetByCodePoints(0,17))+"…";
            if(!text.isEmpty())title.append(Component.literal(text).withColor(0xD9B76C)).append("   ");
        }
        if(logic.power()>=cost)title.append(label("ready")).append(" · ");
        title.append(reserve());
        return expanded
                ?details(title,trigger(),label("reserve",logic.power(),RuneLogic.CAPACITY,cost),upkeep())
                :List.of(title,trigger());
    }
    private void readMeters(ServerPlayer p){
        var rows=new ArrayList<>(inspection(p,true));
        if(rows.isEmpty())return;
        works.inspect(p);
        if(onRipening())rows.add(Component.literal(harvest.reading()));
        meters.report(rows,circuit.mark(),batch);
        if(!canSurvey() && casts>0)rows.add(Component.literal(casts+" casts · "+spent+" R"));
        Cue.read(p,rows);
    }
    void use(ServerPlayer p,ItemStack stack) {
        if(owner!=null && !owner.equals(p.getUUID()) && !p.isCreative()) {status(p,"locked");return;}
        if(!p.mayBuild()) return;
        if(!validated && !parchment.isEmpty())validatePage();
        // A page can always be recovered. Every other operation checks the proposed geometry first.
        if(!(p.isShiftKeyDown() && stack.isEmpty() && !parchment.isEmpty())){
            var next=parchment.isEmpty()?Mark.of(stack):circuit.mark();
            if(parchment.isEmpty() && next==Mark.BLANK && spell(stack)!=null)next=Mark.BOLT;
            boolean turn=!parchment.isEmpty() && (next==Mark.BOLT?key(stack,"aim"):stack.is(Items.COMPASS));
            if(next!=Mark.BLANK) {
                var fault=RuneGround.inspect(this,owner==null?p.getUUID():owner,next,
                        parchment.isEmpty() || turn?p.getDirection():face);
                if(!fault.clear()){
                    var bad=worldPosition.offset(fault.at().x(),0,fault.at().z());
                    Cue.no(p,bad,Why.PLACE);
                    if(stack.isEmpty())Cue.read(p,inspection(p,true));
                    return;
                }
                if(!parchment.isEmpty() && !turn)clearSite();
            }
        }
        if(!parchment.isEmpty() && SourceConduit.fits(stack)){
            if(!inlet.fitted()){
                level.setBlock(worldPosition,getBlockState().setValue(RuneBlock.CONDUIT,true),Block.UPDATE_CLIENTS);
                if(!p.isCreative())stack.shrink(1);
            }
            status(p,"fitted");
            return;
        }
        if(!parchment.isEmpty() && stack.isEmpty() && p.isShiftKeyDown()){
            if(inlet.fitted()){
                level.setBlock(worldPosition,getBlockState().setValue(RuneBlock.CONDUIT,false),Block.UPDATE_CLIENTS);
                p.getInventory().placeItemBackInInventory(SourceConduit.binder());
            }
            p.getInventory().placeItemBackInInventory(removeSpell());
            light(false);
            status(p,"removed");
            return;
        }
        if(parchment.isEmpty() && Mark.of(stack)!=Mark.BLANK){
            owner=p.getUUID();
            face=p.getDirection();
            parchment=stack.copyWithCount(1);
            if (circuit.mark()==Mark.SYLLABLE && Syllabary.source(p.serverLevel(), this)==null) {
                parchment=ItemStack.EMPTY;
                owner=null;
                Cue.read(p, List.of(Component.literal("Check the writer, binding and range.")));
                return;
            }
            if(!p.isCreative())stack.shrink(1);
            validated=true;
            circuit.bind();
            if (circuit.mark() == Mark.SYLLABLE) syncDrawing();
            clearSite();
            light(live());
            setChanged();
            glance(p);
            return;
        }
        if(!parchment.isEmpty() && key(stack,"charge")){
            if(minimum()<=0){status(p,"help");return;}
            ArsSpellcraft.mirror(p);
            SpellBody body=Spellcraft.body();
            int n=Math.min(50,Math.min((int)body.mana(p),RuneLogic.CAPACITY-logic.power()));
            if(n>0){
                float before=body.mana(p);
                body.addMana(p,-n);
                accept(Math.min(n,(int)(before-body.mana(p))));
                ArsSpellcraft.mirror(p);
            }
            glance(p);
            return;
        }
        if(!parchment.isEmpty() && circuit.mark()!=Mark.BOLT){
            if(stack.isEmpty()){readMeters(p);}
            else {circuit.use(p,stack);glance(p);}
            return;
        }
        if(parchment.isEmpty()) {
            Spell s=spell(stack);
            if(s==null) {status(p,"help");return;}
            if(ArsCards.circle(s)>1 && !RunePermit.authorized(p,s)){Cue.no(p,worldPosition,Why.MISSING);return;}
            if(s.getCost()>Spellcraft.body().maxMana(Sentries.caster(p.serverLevel()))) {
                status(p,"expensive");
                return;
            }
            owner=p.getUUID();
            parchment=stack.copyWithCount(1);
            if(!p.isCreative())stack.shrink(1);
            price(s);
            validated=true;
            face=p.getDirection();
            mode(logic.mode());
        } else if(cost<=0) {
            status(p,"help");
            return;
        } else if(stack.isEmpty()) {
            // A deliberate empty-hand read also works with Jade hidden. Crouch-use still removes the page.
            if(owner!=null){readMeters(p);}
            return;
        } else if(key(stack,"cycle")) {
            var options=RuneLogic.When.values();
            mode(options[(logic.mode().ordinal()+1)%options.length]);
        } else if(key(stack,"aim")) {
            face=p.getDirection();
            logic.reorient(signal(logic.mode()));
        } else {
            var choice = Arrays.stream(RuneLogic.When.values())
                    .filter(v -> v.ward().isPresent() && key(stack, v.name().toLowerCase(Locale.ROOT))).findFirst();
            if (choice.isEmpty()) {status(p,"controls");return;}
            mode(choice.get());
        }
        setChanged();
        clearSite();
        light(live());
        glance(p);
    }
    private void light(boolean on) {
        if(!isRemoved() && level!=null && getBlockState().getValue(BlockStateProperties.LIT)!=on)
            level.setBlock(worldPosition,getBlockState().setValue(BlockStateProperties.LIT,on),Block.UPDATE_CLIENTS);
    }
    final SourceConduit inlet=new SourceConduit(this);
    byte[] drawing;
    void syncDrawing() {
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        var data = new CompoundTag();
        if (circuit.mark() == Mark.SYLLABLE) {
            data.putByteArray("Drawing", Syllabary.sign(parchment).getByteArray("Drawing"));
            data.putString("Face", face.getName());
        }
        return data;
    }

    @Override public void onDataPacket(net.minecraft.network.Connection connection,
            net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket packet, HolderLookup.Provider lookup) {
        handleUpdateTag(packet.getTag(), lookup);
    }

    @Override public void handleUpdateTag(CompoundTag data, HolderLookup.Provider lookup) {
        drawing = data.getByteArray("Drawing");
        face = Optional.ofNullable(Direction.byName(data.getString("Face"))).orElse(Direction.NORTH);
    }

    private int minimum() {
        if(!validated || parchment.isEmpty() || owner==null || isRemoved())return 0;
        return switch(circuit.mark()){case BLANK -> 0;case BOLT -> permitted?cost:0;default -> 1;};
    }
    boolean clearSite(){return RuneGround.inspect(this).clear();}
    boolean connected(){return minimum()>0 && clearSite();}
    boolean live(){return !resting() && siteOpen && logic.powered(minimum());}
    int demand(){
        if(resting())return 0;
        // A distributor can visit a newly paired Gather before its first tick.
        if(circuit.mark()==Mark.GATHER && level instanceof ServerLevel world
                && circuit.waitForPlots(world,false))return 0;
        return logic.demand(minimum());
    }
    void accept(int amount){
        if(logic.fill(amount)>0){setChanged();light(live());}
    }

    boolean clear(ServerLevel l,Vec3 from,Vec3 to) {
        return l.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,
            net.minecraft.world.phys.shapes.CollisionContext.empty())).getType()==HitResult.Type.MISS;
    }
    private void validatePage() {
        Spell s=spell(parchment);
        price(s);
        validated=true;
    }
    void tick() {
        if(!(level instanceof ServerLevel l))return;
        long now=l.getGameTime();
        if(owner!=null && !validated)validatePage();
        if(onRipening())harvest.update(l);
        gatherWaiting=circuit.waitForPlots(l,gatherWaiting);
        boolean waiting=resting();
        if(owner!=null && circle>1 && !waiting && (plotWaiting || Math.floorMod(now+worldPosition.asLong(),20)==0))
            validatePage();
        plotWaiting=onRipening() && waiting;
        // A change to physical crop state supplies the wake edge. No fluid demand or listening
        // while parked. Partial upkeep debt and any already stored energy survive sleep.
        boolean valid=!waiting && minimum()>0 && clearSite();
        int minimum=minimum();
        if(valid && minimum>0){
            long phase=now+worldPosition.asLong();
            if(Math.floorMod(phase,20)==0 && (inlet.fitted() || demand()>0))inlet.draw(l);
            int before=logic.power();
            boolean active=logic.listen(minimum,floor.upkeep());
            // Persist partial upkeep without causing a neighbour update every tick.
            if(before>=minimum){meters.listen(before-logic.power());l.blockEntityChanged(worldPosition);}
            if(before!=logic.power())setChanged();
            light(active && (circuit.mark()!=Mark.SYLLABLE || circuit.bindingReady(l)));
        }else {
            if(!waiting && !parchment.isEmpty() && !logic.save().sleeping()){
                logic.listen(0);
                setChanged();
            }
            light(false);
            if(!waiting && getBlockState().getValue(RuneBlock.ACTIVE))flash(false);
        }
        circuit.tick(l,now);
        if(!live() || circuit.mark()!=Mark.BOLT)return;
        if(onRipening()){
            if(harvest.attempt(now))harvestReady(l,now);
            return;
        }
        if(Math.floorMod(now+worldPosition.asLong(),4)!=0)return;
        boolean observed = signal(logic.mode());
        Vec3 origin=worldPosition.getCenter().add(0,.6,0);
        List<UUID> ids=List.of();
        boolean contact=logic.mode()==RuneLogic.When.CONTACT;
        if(contact || logic.mode()==RuneLogic.When.HOSTILE) {
            double range=floor.range(5);
            AABB box=contact?new AABB(worldPosition.above()).setMaxY(worldPosition.getY()+1.35):
                    AABB.ofSize(origin,range*2,range*2,range*2);
            ids=l.getEntitiesOfClass(LivingEntity.class,box,e->e.isAlive() && !e.isSpectator()
                    && !owner.equals(e.getUUID()) && (contact || e instanceof Enemy && e.distanceToSqr(origin)<=range*range)
                    && clear(l,origin,e.getEyePosition()))
                .stream().sorted(Comparator.comparingDouble(e->e.distanceToSqr(origin)))
                .map(LivingEntity::getUUID).toList();
        }
        var before=logic.save();
        Set<UUID> drops=new LinkedHashSet<>();
        var result=logic.sample(now,l.getDayTime(),observed,
                ids,cost,()->cast(l,origin,logic.target(),null,false,drops));
        if(!before.equals(logic.save()))setChanged();
        if(result==RuneLogic.Result.FIRED) {
            circuit.launched(l,drops);
            light(logic.power()>=cost);
            l.sendParticles(ParticleTypes.ENCHANT,origin.x,origin.y,origin.z,16,.25,.12,.25,.3);
        }
    }
    private void harvestReady(ServerLevel world,long now){
        var drops=new LinkedHashSet<UUID>();
        var result=logic.receive(now,cost,()->cast(world,worldPosition.getCenter(),null,null,false,drops));
        if(result==RuneLogic.Result.FAILED)harvest.blocked(now);
        if(result!=RuneLogic.Result.FIRED)return;
        circuit.launched(world,drops);
        light(live());
        setChanged();
    }
    private int cast(ServerLevel l,Vec3 origin,UUID target,BlockPos focus,boolean linked,Set<UUID> drops) {
        works.harvested=false;
        if(!clearSite() || !live())return 0;
        Spell page=spell(parchment);
        if(page==null || page.getCost()!=nativeCost || ArsCards.circle(page)!=circle
                || circle>1 && !RunePermit.authorized(operator(),page))return 0;
        RunePlots.Target plot=null;
        if(batch){
            if(target!=null || (plot=RunePlots.select(l,this,operator(),focus))==null || plot.eye()==null)return 0;
            if(!circuit.collectionReady(l))return 0;
            focus=plot.at();origin=plot.eye();
        }
        Surface source=floor;
        int beforeDiscount=nativeCost;
        boolean tending=restorative;
        HitResult hit;
        boolean crop = logic.mode() == RuneLogic.When.RIPE;
        if(target!=null) {
            if(!(l.getEntity(target) instanceof LivingEntity e) || !e.isAlive())return 0;
            Vec3 spot=linked?e.getBoundingBox().getCenter():e.getEyePosition();
            if(linked && (!clear(l,origin,spot)||spot.distanceToSqr(origin)>256))return 0;
            hit=new EntityHitResult(e,spot);
        } else {
            BlockPos to=focus==null?worldPosition.relative(face):focus;
            if(!l.hasChunkAt(to))return 0;
            if(focus!=null){
                if(to.getCenter().distanceToSqr(origin)>25)return 0;
                var ray=l.clip(new ClipContext(origin,to.getCenter(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,net.minecraft.world.phys.shapes.CollisionContext.empty()));
                if(ray.getType()!=HitResult.Type.MISS&&!to.equals(ray.getBlockPos()))return 0;
            }
            hit = new BlockHitResult(crop || focus!=null ? to.getCenter() : to.getCenter().add(0,.5,0), Direction.UP, to, false);
        }
        // Projectiles leave above the rune. Level flight would pass over the crop that tripped it.
        Vec3 aim = target == null && focus==null && !crop ? Vec3.atLowerCornerOf(face.getNormal())
                : hit.getLocation().subtract(origin).normalize();
        ServerPlayer caster=Sentries.caster(l);
        SpellBody body=Spellcraft.body();
        ArsSpellcraft.mirror(caster);
        float previous=body.mana(caster);
        float supply=Math.min(source.allowance(logic.power(),tending),body.maxMana(caster));
        if(supply<beforeDiscount)return 0;
        caster.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        caster.moveTo(origin.x,origin.y-caster.getEyeHeight(),origin.z,
            (float)Math.toDegrees(Math.atan2(-aim.x,aim.z)),(float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance())));
        caster.setYHeadRot(caster.getYRot());
        try {
            body.addMana(caster,supply-previous);
            ArsSpellcraft.mirror(caster);
            float before=body.mana(caster);
            if(before<beforeDiscount || before>supply)return 0;
            var plant=tending && hit instanceof BlockHitResult b?b.getBlockPos():null;
            var beforePlant=plant==null?null:l.getBlockState(plant);
            var shot=Origin.at(origin,aim,Optional.of(hit));
            BlockPos field=tending && hit instanceof BlockHitResult b?b.getBlockPos():null;
            var capture=Gather.watch(l,field);
            if(!Sentries.castPage(caster,circle,()->CARDS.fire(caster,parchment.copy(),shot)))return 0;
            capture.add(l,drops);
            boolean replanted=plant!=null && beforePlant.getBlock() instanceof net.minecraft.world.level.block.CropBlock cropBlock
                    && cropBlock.isMaxAge(beforePlant) && l.getBlockState(plant).is(cropBlock)
                    && cropBlock.getAge(l.getBlockState(plant))==1;
            if(plot!=null){
                if(onRipening())harvest.harvested(plot.index(),replanted);
                meters.harvested(l,sites,plot.at());
                sites.cursor=(plot.index()+1)%Math.max(1,sites.of(RuneSites.Type.PLOT).size());
            }
            if(replanted){
                meters.replanted(plant,l.getGameTime());
                works.harvested=true;
                works.witness(com.cybersicilian.exile.rules.spellcraft.SpellStudy.Work.POWERED_CAST);
                if(batch)works.witness(com.cybersicilian.exile.rules.spellcraft.SpellStudy.Work.HARVEST);
                if(!linked)works.worked(l,Set.of(worldPosition));
                if(source.growth()>0 && clearSite())RuneBenefits.afterHarvest(l,plant,beforePlant,source.growth());
            }
            ArsSpellcraft.mirror(caster);
            int spent=(int)Math.ceil(before-body.mana(caster)-.0001);
            int paid=source.charge(Math.max(beforeDiscount,spent),tending);
            this.spent+=paid;casts++;
            return paid;
        } finally {
            body.addMana(caster,previous-body.mana(caster));
            ArsSpellcraft.mirror(caster);
        }
    }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
        super.saveAdditional(tag,lookup);
        var s=logic.save();
        circuit.save(tag);
        if(gatherWaiting)tag.putBoolean("AwaitingPlots",true);
        if(circuit.mark()==Mark.FEED)feeder.save(tag);
        works.save(tag);
        sites.save(tag);harvest.save(tag);meters.save(tag);tag.putLong("PaidCasts",casts);tag.putLong("CastSpend",spent);
        inlet.save(tag);
        tag.putInt("Energy",s.power());
        tag.putInt("Listening",s.listening());
        tag.putInt("ListeningPart",s.fraction());
        tag.putBoolean("Sleeping",s.sleeping());
        tag.putString("When",s.when().name());
        tag.putString("Face",face.getName());
        tag.putLong("Ready",s.ready());
        tag.putLong("Next",s.next());
        tag.putLong("Day",s.day());
        tag.putBoolean("High",s.high());
        ListTag seen=new ListTag();
        for(UUID id:s.inside()) seen.add(NbtUtils.createUUID(id));
        tag.put("Inside",seen);
        if(owner!=null) tag.putUUID("Owner",owner);
        if(!parchment.isEmpty())tag.put("Spell",parchment.save(lookup));
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
        super.loadAdditional(tag,lookup);
        Set<UUID> seen=new HashSet<>();
        for(Tag id:tag.getList("Inside",Tag.TAG_INT_ARRAY))seen.add(NbtUtils.loadUUID(id));
        var when=Arrays.stream(RuneLogic.When.values()).filter(v->v.name().equals(tag.getString("When")))
            .findFirst().orElse(RuneLogic.When.HOSTILE);
        logic=new RuneLogic(new RuneLogic.Saved(tag.getInt("Energy"),when,tag.getLong("Ready"),
            tag.getLong("Next"),tag.getLong("Day"),tag.getBoolean("High"),seen,tag.getInt("Listening"),tag.getBoolean("Sleeping"),tag.getInt("ListeningPart")));
        face=Optional.ofNullable(Direction.byName(tag.getString("Face")))
                .filter(d->d.getAxis().isHorizontal()).orElse(Direction.NORTH);
        price(null);
        surface(false,Surface.PLAIN);
        parchment=ItemStack.parseOptional(lookup,tag.getCompound("Spell"));
        owner=tag.hasUUID("Owner")?tag.getUUID("Owner"):null;
        circuit.load(tag);
        feeder.load(tag);
        works.load(tag);
        gatherWaiting=circuit.mark()==Mark.GATHER && tag.getBoolean("AwaitingPlots");
        plotWaiting=false;
        sites.load(tag);harvest.load(tag);meters.load(tag,sites);casts=Math.max(0,tag.getLong("PaidCasts"));spent=Math.max(0,tag.getLong("CastSpend"));
        inlet.load(tag);
        validated=circuit.mark()!=Mark.BOLT;
    }
}
