package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.spellcraft.RuneLogic;
import com.cybersicilian.exile_core.compat.ars.ArsCards;
import com.cybersicilian.exile_core.compat.ars.WorkshopWards;
import com.cybersicilian.exile_core.compat.resonance.ResonanceStore;
import com.cybersicilian.exile.rules.units.ResonanceUnit;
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
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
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
public final class RuneEntity extends BlockEntity {
    private static final ArsCards CARDS=new ArsCards();
    ItemStack parchment=ItemStack.EMPTY;
    private RuneLogic logic=new RuneLogic();
    UUID owner;
    Direction face=Direction.NORTH;
    private int cost;
    private boolean validated;

    final Circuit circuit=new Circuit(this);
    boolean receive(ServerLevel l,long now,UUID target,BlockPos block){
        if(!validated)validatePage();
        if(logic.receive(now,cost,()->cast(l,worldPosition.getCenter().add(0,1.25,0),target,block,true))!=RuneLogic.Result.FIRED)return false;
        setChanged();
        light(logic.power()>=cost);
        return true;
    }
    void flash(boolean on) {
        if(!isRemoved())level.setBlock(worldPosition,getBlockState().setValue(RuneBlock.ACTIVE,on),Block.UPDATE_CLIENTS);
    }
    RuneEntity(BlockPos pos,BlockState state) {super(Runes.TYPE.get(),pos,state);}
    ItemStack removeSpell() {
        ItemStack previous=parchment;
        parchment=ItemStack.EMPTY;
        circuit.reset();
        owner=null;
        cost=0;
        setChanged();
        return previous;
    }
    private Spell spell(ItemStack stack) {
        if(!(stack.getItem() instanceof SpellParchment)) return null;
        var source=SpellCasterRegistry.from(stack);
        Spell s=source==null?null:source.getSpell();
        if(s==null || s.size()<2 || !s.isValid() || ArsCards.circle(s)!=1 || s.getCost()<=0) return null;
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
        if (when.ward().isEmpty()) return false;
        Direction to = when == RuneLogic.When.RIPE ? face : face.getOpposite();
        BlockPos at = worldPosition.relative(to);
        return l.hasChunkAt(at) ? WorkshopWards.matches(when.ward().get(), l, at, to.getOpposite()) : logic.save().high();
    }

    private void mode(RuneLogic.When when) {
        logic.configure(when,level.getGameTime(),level.getDayTime(),signal(when));
    }
    private static Component label(String key,Object... args) {
        return Component.translatable("exile_core.rune."+key,args);
    }
    private void status(ServerPlayer p,String key) {
        if(key.equals("controls"))key=p.isShiftKeyDown()?"wards":"tools";
        p.displayClientMessage(label(key),true);
    }
    private Component reserve() {
        int casts=logic.power()/cost;
        if(casts==0) return label("low",cost-logic.power()).copy().withColor(0xEDB765);
        return (casts==1?label("one"):label("many",casts)).copy().withColor(0xB6D78B);
    }
    private Component trigger() {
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
    private Component summary() {
        return Component.empty().append(reserve()).append(" · ").append(trigger())
                .append(" · "+logic.power()+"/"+RuneLogic.CAPACITY);
    }
    /** Only the inscriber and creative players receive the spell and charge. */
    public List<Component> inspection(ServerPlayer player) {
        if(owner==null || (!owner.equals(player.getUUID()) && !player.isCreative()))return List.of();
        if(circuit.mark()!=Mark.BOLT && !parchment.isEmpty())return List.of(Component.literal(circuit.summary()));
        if(parchment.isEmpty() || !validated || cost<=0)return List.of();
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
        return player.isShiftKeyDown()
                ?List.of(title,trigger(),label("reserve",logic.power(),RuneLogic.CAPACITY,cost))
                :List.of(title,trigger());
    }
    void use(ServerPlayer p,ItemStack stack) {
        if(owner!=null && !owner.equals(p.getUUID()) && !p.isCreative()) {status(p,"locked");return;}
        if(!p.mayBuild()) return;
        if(!validated && !parchment.isEmpty())validatePage();
        if(parchment.isEmpty() && Mark.of(stack)!=Mark.BLANK){
            owner=p.getUUID();
            face=p.getDirection();
            parchment=stack.copyWithCount(1);
            if(!p.isCreative())stack.shrink(1);
            validated=true;
            circuit.bind();
            light(true);
            setChanged();
            p.sendSystemMessage(Component.literal(circuit.use(p,ItemStack.EMPTY)));
            return;
        }
        if(!parchment.isEmpty() && circuit.mark()!=Mark.BOLT && !(stack.isEmpty()&&p.isShiftKeyDown())){
            p.sendSystemMessage(Component.literal(circuit.use(p,stack)));
            return;
        }
        if(parchment.isEmpty()) {
            Spell s=spell(stack);
            if(s==null) {status(p,"help");return;}
            if(!CircleGate.mayCast(p,ArsCards.circle(s)))return;
            if(s.getCost()>Spellcraft.body().maxMana(Sentries.caster(p.serverLevel()))) {
                status(p,"expensive");
                return;
            }
            owner=p.getUUID();
            parchment=stack.copyWithCount(1);
            if(!p.isCreative())stack.shrink(1);
            cost=s.getCost();
            validated=true;
            face=p.getDirection();
            mode(logic.mode());
        } else if(stack.isEmpty() && p.isShiftKeyDown()) {
            p.getInventory().placeItemBackInInventory(removeSpell());
            light(false);
            status(p,"removed");
            return;
        } else if(cost<=0) {
            status(p,"help");
            return;
        } else if(stack.isEmpty()) {
            // A deliberate empty-hand read also works with Jade hidden. Crouch-use still removes the page.
            if(owner!=null)p.displayClientMessage(summary(),true);
            return;
        } else if(key(stack,"cycle")) {
            var options=RuneLogic.When.values();
            mode(options[(logic.mode().ordinal()+1)%options.length]);
        } else if(key(stack,"aim")) {
            face=p.getDirection();
            logic.reorient(signal(logic.mode()));
        } else if(key(stack,"charge")) {
            ArsSpellcraft.mirror(p);
            SpellBody body=Spellcraft.body();
            int n=Math.min(50,Math.min((int)body.mana(p),RuneLogic.CAPACITY-logic.power()));
            if(n>0) {
                float before=body.mana(p);
                body.addMana(p,-n);
                logic.fill(Math.min(n,(int)(before-body.mana(p))));
                ArsSpellcraft.mirror(p);
            }
        } else {
            var choice = Arrays.stream(RuneLogic.When.values())
                    .filter(v -> v.ward().isPresent() && key(stack, v.name().toLowerCase(Locale.ROOT))).findFirst();
            if (choice.isEmpty()) {status(p,"controls");return;}
            mode(choice.get());
        }
        setChanged();
        light(cost>0 && logic.power()>=cost);
    }
    private void light(boolean on) {
        if(!isRemoved() && level!=null && getBlockState().getValue(BlockStateProperties.LIT)!=on)
            level.setBlock(worldPosition,getBlockState().setValue(BlockStateProperties.LIT,on),Block.UPDATE_CLIENTS);
    }
    /** A pipe may contribute only the missing charge for one cast. It cannot siphon hand-paid mana. */
    final ResonanceStore inlet = new ResonanceStore() {
        public ResonanceUnit unit() { return ResonanceUnit.LIQUID; }
        public long stored() { return logic.power(); }
        public long capacity() { return RuneLogic.CAPACITY; }
        public long maxOut() { return 0; }
        public long maxIn() {
            return !isRemoved() && validated && !parchment.isEmpty() && owner != null
                    && level instanceof ServerLevel ? logic.request(cost) : 0;
        }
        public void add(long amount) {
            if (amount > 0 && amount <= maxIn() && logic.fill((int)amount) > 0) {
                setChanged();
                light(logic.power() >= cost);
            }
        }
    };

    boolean clear(ServerLevel l,Vec3 from,Vec3 to) {
        return l.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,
            net.minecraft.world.phys.shapes.CollisionContext.empty())).getType()==HitResult.Type.MISS;
    }
    private void recharge(ServerLevel l) {
        for(Direction direction:Direction.values()) {
            int need=logic.request(cost);
            if(need==0)return;
            BlockPos pos=worldPosition.relative(direction);
            if(!l.hasChunkAt(pos) || !(l.getBlockEntity(pos) instanceof SourceJarTile jar)
                    || jar.getClass()!=SourceJarTile.class) continue;
            var storage=jar.getSourceStorage();
            if(storage==null || !storage.canExtract())continue;
            int received=storage.extractSource(Math.min(need,storage.getMaxExtract()),false);
            if(received>0) {
                logic.fill(received);
                jar.setChanged();
                setChanged();
                light(logic.power()>=cost);
            }
        }
    }
    private void validatePage() {
        Spell s=spell(parchment);
        cost=s==null?0:s.getCost();
        validated=true;
        light(cost>0 && logic.power()>=cost);
    }
    void tick() {
        if(!(level instanceof ServerLevel l))return;
        circuit.tick(l,l.getGameTime());
        if(owner==null || circuit.mark()!=Mark.BOLT)return;
        long now=l.getGameTime();
        if(Math.floorMod(now+worldPosition.asLong(),4)!=0)return;
        if(!validated)validatePage();
        if(cost<=0)return;
        boolean observed = signal(logic.mode());
        if(logic.request(cost)>0 && Math.floorMod(now+worldPosition.asLong(),20)==0)recharge(l);
        Vec3 origin=worldPosition.getCenter().add(0,.6,0);
        List<UUID> ids=List.of();
        boolean contact=logic.mode()==RuneLogic.When.CONTACT;
        if(contact || logic.mode()==RuneLogic.When.HOSTILE) {
            AABB box=contact?new AABB(worldPosition.above()).setMaxY(worldPosition.getY()+1.35):
                    AABB.ofSize(origin,10,10,10);
            ids=l.getEntitiesOfClass(LivingEntity.class,box,e->e.isAlive() && !e.isSpectator()
                    && !owner.equals(e.getUUID()) && (contact || e instanceof Enemy && e.distanceToSqr(origin)<=25)
                    && clear(l,origin,e.getEyePosition()))
                .stream().sorted(Comparator.comparingDouble(e->e.distanceToSqr(origin)))
                .map(LivingEntity::getUUID).toList();
        }
        var before=logic.save();
        var result=logic.sample(now,l.getDayTime(),observed,
                ids,cost,()->cast(l,origin,logic.target(),null,false));
        if(!before.equals(logic.save()))setChanged();
        if(result==RuneLogic.Result.FIRED) {
            circuit.launched(l);
            light(logic.power()>=cost);
            l.sendParticles(ParticleTypes.ENCHANT,origin.x,origin.y,origin.z,16,.25,.12,.25,.3);
        }
    }
    private int cast(ServerLevel l,Vec3 origin,UUID target,BlockPos focus,boolean linked) {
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
        float supply=Math.min(logic.power(),body.maxMana(caster));
        if(supply<cost || !Sentries.within(1)) return 0;
        caster.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        caster.moveTo(origin.x,origin.y-caster.getEyeHeight(),origin.z,
            (float)Math.toDegrees(Math.atan2(-aim.x,aim.z)),(float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance())));
        caster.setYHeadRot(caster.getYRot());
        try {
            body.addMana(caster,supply-previous);
            ArsSpellcraft.mirror(caster);
            float before=body.mana(caster);
            if(before<cost || before>logic.power())return 0;
            if(!CARDS.fire(caster,parchment.copy(),Origin.at(origin,aim,Optional.of(hit))))return 0;
            ArsSpellcraft.mirror(caster);
            int spent=(int)Math.ceil(before-body.mana(caster)-.0001);
            return Math.min(logic.power(),Math.max(cost,spent));
        } finally {
            body.addMana(caster,previous-body.mana(caster));
            ArsSpellcraft.mirror(caster);
        }
    }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
        super.saveAdditional(tag,lookup);
        var s=logic.save();
        circuit.save(tag);
        tag.putInt("Energy",s.power());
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
            tag.getLong("Next"),tag.getLong("Day"),tag.getBoolean("High"),seen));
        face=Optional.ofNullable(Direction.byName(tag.getString("Face"))).orElse(Direction.NORTH);
        parchment=ItemStack.parseOptional(lookup,tag.getCompound("Spell"));
        owner=tag.hasUUID("Owner")?tag.getUUID("Owner"):null;
        circuit.load(tag);
        validated=circuit.mark()!=Mark.BOLT;
    }
}
