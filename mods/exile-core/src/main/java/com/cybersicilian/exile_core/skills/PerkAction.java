package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import java.util.function.Predicate;
import com.cybersicilian.exile_core.net.ToClient;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A deliberate action, separate from ordinary Use. The client supplies only an id.
 * Rebuild the target from server sight lines and check both hands, permission and any required ability again on selection. */
final class PerkAction {
    record Action(int order, String needs, String how, Predicate<PerkAction> matches, Predicate<PerkAction> run) {}
    static final Map<String, Action> actions = new LinkedHashMap<>();
    static void add(String id, String needs, String how, Predicate<PerkAction> matches, Predicate<PerkAction> run) {
        if (actions.putIfAbsent(id, new Action(actions.size(), needs, how, matches, run)) != null)
            throw new IllegalArgumentException(id);
    }

    /** A paid recipe has an authored action and a practice bonus. Its own match defines what the hands can do. */
    static final Set<String> recipes = new LinkedHashSet<>();
    static void recipe(String id, String needs, String how, Predicate<PerkAction> matches, Predicate<PerkAction> run) {
        if (id.startsWith("feat.")) throw new IllegalArgumentException(id);
        add(id, needs, how, matches, run);
        recipes.add(id);
    }

    private boolean available(String id) {
        if (!recipes.contains(id)) return has(p, id);
        return (h.isEmpty() || HandCosts.stock(h)) && (o.isEmpty() || HandCosts.stock(o));
    }

    record Request(String id) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("exile_core","perk_use"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = ByteBufCodecs.stringUtf8(96).map(Request::new, Request::id).cast();
        public Type<Request> type() { return TYPE; }
    }
    record Choices(List<String> rows) implements CustomPacketPayload {
        static final Type<Choices> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("exile_core","perk_choices"));
        static final StreamCodec<FriendlyByteBuf, Choices> CODEC = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(512))
                .map(Choices::new, Choices::rows).cast();
        public Type<Choices> type() { return TYPE; }
    }
    static void init(IEventBus modBus) {
        TreeRings.init(modBus);
        FieldGear.init(modBus);
        CampWildlife.init(modBus);
        register();
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
            .playToServer(Request.TYPE, Request.CODEC, (msg, ctx) -> {
                if (ctx.player() instanceof ServerPlayer p) use(p, msg.id);
            }).playToClient(Choices.TYPE, Choices.CODEC, (msg, ctx) -> PerkPicker.open(msg.rows)));
        if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT)
            PerkPicker.register(modBus);
    }

    static void register() {
        FieldMedicine.init();
        FieldMovement.init();
        MiningPerks.registerCuts();
        FieldAnimals.init();
        FieldLab.init();
        SmithingFieldWork.init();
        FieldCraft.init();
        FieldWays.init();
        FieldShots.init();
        FieldMarks.init();
        FieldObjects.init();
        FieldSociety.init();
        GiftPerks.register();
        FieldOrders.init();
        FieldSongs.init();
        FieldAftermath.init();
        FieldSignals.init();
        FeatKit.init();
    }

    private static UUID vehicleOf(ServerPlayer p) {
        return p.getVehicle() == null ? null : p.getVehicle().getUUID();
    }

    // A menu is a short-lived offer, never authority to run an action on another target.
    record Offer(long expires, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> world,
            UUID owner, UUID target, UUID vehicle, Hitchhiking.Target ride, BlockPos block, BlockPos fluid, ItemStack main, ItemStack off, Set<String> ids,
            boolean crouched, long bracedTicks, ItemStack selected, Map<String,ItemStack> hats, CounterCredit.Quote loan) {
        boolean valid(PerkAction c,String id) {
            if (!world.equals(c.l.dimension()) || expires < c.now || !ids.contains(id)
                    || !owner.equals(Characters.id(c.p)) || !ItemStack.matches(main,c.h) || !ItemStack.matches(off,c.o))
                return false;
            // On moving water the block under the cursor changes every few ticks. The vessel and
            // any named swimmer are the actual targets. RescueLine rechecks the swimmer on selection.
            if (id.startsWith("hitchhiking.")) {
                c.ride = ride;
                return Objects.equals(vehicle,vehicleOf(c.p)) && Hitchhiking.valid(c.p,id,ride);
            }
            if (id.startsWith("helm.")) return Objects.equals(vehicle,vehicleOf(c.p));
            return Objects.equals(target,c.target==null?null:Characters.idOf(c.target))
                    && (!id.equals("feat.trusted_hand") || crouched || ItemStack.matches(selected,c.selected()))
                    && (fluid==null || Objects.equals(fluid,c.pool())) && Objects.equals(block,c.block?c.b:null);
        }
    }
    static final Map<ServerPlayer,Offer> offers=new WeakHashMap<>();

    /** Consider hand recipes alongside owned abilities in the original picker order. */
    static List<String> candidates(Set<String> perks, Set<String> verbs) {
        List<String> result = new ArrayList<>(recipes);
        for (String key : perks)
            if (!key.startsWith("feat.") && !recipes.contains(key) && actions.containsKey(key)) result.add(key);
        for (String verb : verbs) {
            String key = "feat." + verb;
            if (actions.containsKey(key)) result.add(key);
        }
        result.sort(Comparator.comparingInt(key -> actions.get(key).order()));
        return result;
    }

    // Saved grant IDs may predate the current name. Resolve them in the server catalog.
    static String displayName(String key) {
        if (key.startsWith("feat."))
            return SkillTable.feat(key.substring(5)).map(f -> f.name()).orElse("Feat");
        return SkillTable.node(key).map(n -> n.name()).orElseGet(() -> {
            String id = key.substring(key.indexOf('.') + 1);
            return java.util.Arrays.stream(id.split("_")).filter(s -> !s.isBlank())
                    .map(s -> Character.toUpperCase(s.charAt(0)) + s.substring(1))
                    .collect(java.util.stream.Collectors.joining(" "));
        });
    }

    static void use(ServerPlayer p, String id) {
        if (!p.isAlive() || p.isSpectator() || ContainerHide.seated(p) || p.isSleeping() || !p.mayBuild()) return;
        if (id.equals("wall_kick")) {
            if (!p.onGround() && !p.isPassenger() && !p.isInWaterOrBubble() && !p.isInLava()
                    && !p.isFallFlying() && !p.getAbilities().flying && p.isShiftKeyDown()
                    && has(p, MovePerks.AGILITY_WALL_KICK)) MovePerks.tryAgilityWallKick(p);
            return;
        }
        if (id.equals("kip_up") || id.equals("air_dash")) {
            FieldMovement.jumpPressed(p, id.equals("kip_up"));
            return;
        }
        if (!ready(p, id.isEmpty() ? "picker" : "action", 4)) return;
        if (id.equals("next") || id.equals("prev")) { FieldShots.cycle(p,id.equals("next")?1:-1); return; }
        PerkAction c = new PerkAction(p);
        if (id.isEmpty()) {
            offers.remove(p);
            Set<String> ids=new HashSet<>();
            List<String> rows = new ArrayList<>();
            var verbs = Characters.verbs(p);
            for (String key : candidates(ExileSkills.progress(p).perks(), verbs)) {
                Action a = actions.get(key);
                if (c.available(key) && a.matches.test(c) && ids.add(key)) {
                    String tip = a.how;
                    if (recipes.contains(key) && !has(p, key)) tip += Stance.crouchingFor(p) >= HandCosts.BRACE_TICKS
                            ? " · Braced" : " · Crouch for 1 s before Alt + Use to save effort.";
                    rows.add(key+"\n"+displayName(key).replace('\n', ' ')+"\n"+a.needs+"\n"+tip);
                }
            }
            var hats = HatTricks.options(c,rows,ids);
            RescueLine.options(c,rows,ids);
            var loan = CounterCredit.options(c,rows,ids);
            HoardStock.options(c,rows,ids);
            GiftHorse.options(c,rows,ids);
            Moonsworn.options(c,rows,ids);
            SharedTable.options(p,c.now,rows,ids);
            if (rows.isEmpty()) Cue.no(p);
            else {
                offers.put(p,new Offer(c.now+1200,c.l.dimension(),Characters.id(p),
                        c.target==null?null:Characters.idOf(c.target),vehicleOf(p),c.ride,c.block?c.b:null,c.fluid,
                        c.h.copy(),c.o.copy(),ids,c.crouched,Stance.crouchingFor(p),c.selected().copy(),hats,loan));
                ToClient.send(p,new Choices(rows));
            }
            return;
        }
        Offer offer=offers.remove(p);
        if(offer==null || !offer.valid(c,id)) { Cue.no(p); return; }
        // Closing the picker can release the crouch key. Preserve a request to revoke.
        c.crouched = offer.crouched();
        if (id.startsWith(HatTricks.MORE)) {
            var ids = new HashSet<String>();
            var rows = new ArrayList<String>();
            var hats = HatTricks.options(c,rows,ids,Integer.parseInt(id.substring(HatTricks.MORE.length())));
            if (hats.isEmpty()) { Cue.no(p); return; }
            offers.put(p,new Offer(c.now+1200,c.l.dimension(),Characters.id(p),
                    c.target==null?null:Characters.idOf(c.target),vehicleOf(p),c.ride,c.block?c.b:null,c.fluid,
                    c.h.copy(),c.o.copy(),ids,c.crouched,Stance.crouchingFor(p),c.selected().copy(),hats,null));
            ToClient.send(p,new Choices(rows));
            return;
        }
        if (offer.hats().containsKey(id)) {
            if (!HatTricks.recall(c,id,offer.hats().get(id))) Cue.no(p);
            else p.swing(InteractionHand.MAIN_HAND,true);
            return;
        }
        if (id.startsWith(RescueLine.PREFIX)) {
            if (!RescueLine.pick(c.p,id)) Cue.no(p);
            else p.swing(InteractionHand.MAIN_HAND,true);
            return;
        }
        if (id.startsWith(CounterCredit.PREFIX)) {
            if (!CounterCredit.accept(c,offer.loan(),id)) Cue.no(p);
            else p.swing(InteractionHand.MAIN_HAND,true);
            return;
        }
        if (id.startsWith(HoardStock.LOT)) {
            if (!HoardStock.sell(c,id)) Cue.no(p);
            else p.swing(InteractionHand.MAIN_HAND,true);
            return;
        }
        if (id.startsWith(Moonsworn.ACCEPT)) {
            if (!Moonsworn.accept(c,id)) Cue.no(p);
            else p.swing(InteractionHand.MAIN_HAND,true);
            return;
        }
        if (id.equals(GiftHorse.ACCEPT)) {
            if (!GiftHorse.accept(c.p,c.mob)) Cue.no(p);
            return;
        }
        if(id.startsWith("feast.")) {
            if(!SharedTable.pick(p,id,c.now))Cue.no(p);
            return;
        }
        Action a = actions.get(id);
        if (a == null || !c.available(id) || !a.matches.test(c) || !a.run.test(c)) {
            Cue.no(p);
            return;
        }
        // Only charge for actual handwork. Rechecking a timer or a failed attempt costs nothing.
        if (recipes.contains(id) && (!ItemStack.matches(offer.main(), p.getMainHandItem())
                || !ItemStack.matches(offer.off(), p.getOffhandItem())))
            HandCosts.work(p, id, offer.bracedTicks());
        p.swing(InteractionHand.MAIN_HAND, true);
    }

    boolean crouched;
    private ItemStack selected() { return target instanceof ServerPlayer q ? q.getMainHandItem() : ItemStack.EMPTY; }
    Hitchhiking.Target ride;
    final ServerPlayer p;
    final ServerLevel l;
    final ItemStack h, o;
    final BlockPos b;
    final Direction face;
    final BlockState s;
    final Entity target;
    final LivingEntity living;
    final Mob mob;
    final boolean block;
    final long now;
    final CompoundTag data;

    PerkAction(ServerPlayer player) {
        p=player; crouched=p.isShiftKeyDown(); l=p.serverLevel(); h=p.getMainHandItem(); o=p.getOffhandItem();
        now=l.getGameTime(); data=state(p);
        Vec3 start=p.getEyePosition();
        BlockHitResult hit=(BlockHitResult)p.pick(Math.min(5,p.blockInteractionRange()),1,false);
        Vec3 end=hit.getLocation();
        var entity=ProjectileUtil.getEntityHitResult(p,start,end,new AABB(start,end).inflate(1),
                e -> e.isAlive() && !e.isSpectator() && (e.isPickable() || e instanceof ItemEntity),
                Math.min(start.distanceToSqr(end),Math.pow(p.entityInteractionRange(),2)));
        target=entity==null?null:entity.getEntity();
        living=target instanceof LivingEntity v?v:null;
        mob=target instanceof Mob m?m:null;
        block=target==null && hit.getType()==HitResult.Type.BLOCK;
        b=block?hit.getBlockPos():p.blockPosition();
        face=hit.getDirection(); s=l.getBlockState(b);
    }
    /** Bind an exposed liquid to the offer when a matching action asks for a fluid target. */
    private BlockPos fluid;
    BlockPos pool() {
        if (fluid!=null) return fluid;
        if (target!=null) return null;
        var eye = p.getEyePosition();
        var hit = l.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(Math.min(p.blockInteractionRange(),5))),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, p));
        if (hit.getType() != HitResult.Type.BLOCK || !l.hasChunkAt(hit.getBlockPos())) return null;
        var at = hit.getBlockPos();
        var state = l.getBlockState(at);
        var liquid = state.getFluidState();
        if (!state.hasBlockEntity() && !liquid.isEmpty() && state.is(liquid.createLegacyBlock().getBlock())) fluid = at;
        return fluid;
    }
    boolean edit() { return block && allowed(p,b) && !com.cybersicilian.exile_core.lockpick.Locks.keepsOut(l,b,p); }
    static boolean allowed(ServerPlayer p,BlockPos pos) {
        return p.mayBuild() && p.level().hasChunkAt(pos) && p.level().getWorldBorder().isWithinBounds(pos)
                && p.level().mayInteract(p,pos) && p.mayUseItemAt(pos,Direction.UP,p.getMainHandItem());
    }
    boolean ally() { return target instanceof ServerPlayer other && Fellows.sameParty(p,other); }
    boolean town() { return mob!=null && town(mob); }
    static boolean town(Mob m) {
        return m instanceof net.minecraft.world.entity.npc.AbstractVillager || kind(m).matches(".*(settler|townsfolk|townsperson|citizen|villager|merchant|guard|worker|folk|traveller|trader).*");
    }
    boolean hand(String pattern) { return is(h,pattern); }
    boolean off(String pattern) { return is(o,pattern); }
    boolean at(String pattern) { return block && name(s).matches(pattern); }
    static boolean is(ItemStack stack,String pattern) { return !stack.isEmpty() && name(stack).matches(pattern); }
    static String name(ItemStack stack) { return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath(); }
    static String name(BlockState s) { return BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath(); }
    static String kind(Entity e) { return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath(); }
    static boolean has(ServerPlayer p,String key) {
        if(key.startsWith("feat.")) return FeatKit.feat(p,key.substring(5));
        if(!ExileSkills.has(p,key)) return false;
        if(key.startsWith("werewolf.")) return com.cybersicilian.exile_core.forms.Werewolf.beast(p);
        if(key.startsWith("vampire.")) return com.cybersicilian.exile_core.forms.Forms.has(p,com.cybersicilian.exile_core.forms.Vampire.FORM);
        return !key.startsWith("lich.") || LichPerks.lich(p);
    }
    // A tick normally reads the same character dozens of times. Keep only the last key,
    // never the player or its mutable tag. A character switch changes the lookup immediately.
    private record StateKey(UUID owner,String name) {}
    private static volatile StateKey lastKey;
    private static String stateKey(ServerPlayer p) {
        UUID id=Characters.id(p);
        var key=lastKey;
        if(key==null||!key.owner().equals(id))lastKey=key=new StateKey(id,"exile_actions_"+id);
        return key.name();
    }
    static CompoundTag state(Entity e) {
        var root=e.getPersistentData();
        if(e instanceof ServerPlayer) {
            if(!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
            root=root.getCompound(Player.PERSISTED_NBT_TAG);
        }
        String key=e instanceof ServerPlayer p?stateKey(p):"exile_actions";
        if (!root.contains(key)) root.put(key,new CompoundTag());
        return root.getCompound(key);
    }
    static boolean active(Entity e,String k) {
        if(!(e instanceof ServerPlayer)&&!e.getPersistentData().contains("exile_actions"))return false;
        return state(e).getLong(k)>e.level().getGameTime();
    }
    static void start(Entity e,String k,long duration) { state(e).putLong(k,e.level().getGameTime()+duration); }
    static boolean ready(Entity e,String k,long duration) {
        if (active(e,k)) return false;
        start(e,k,duration); return true;
    }
    static void push(Entity e, Vec3 v) { e.setDeltaMovement(v); e.hurtMarked=true; }
    static <T extends Entity> List<T> near(Entity e, Class<T> type, double radius) {
        return e.level().getEntitiesOfClass(type,e.getBoundingBox().inflate(radius),
                t -> t!=e && t.isAlive() && !t.isSpectator() && e.distanceToSqr(t)<=radius*radius);
    }
    static void fx(LivingEntity e, Holder<MobEffect> effect,int ticks) {
        e.addEffect(new MobEffectInstance(effect,ticks,0,true,false));
    }
    static void give(ServerPlayer p,ItemStack stack) { if (!p.addItem(stack)) p.drop(stack,false); }
    static CompoundTag tag(ItemStack stack) { return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag(); }
    static void mark(ItemStack stack,String key,String value) {
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t -> t.putString("exile_"+key,value));
    }
    static String read(ItemStack stack,String key) { return tag(stack).getString("exile_"+key); }
    static boolean marked(ItemStack stack,String key) { return !read(stack,key).isEmpty(); }
    static void sign(ItemStack stack,String text) {
        stack.set(DataComponents.CUSTOM_NAME,Component.literal(text));
    }
    static ItemStack named(Item item,String title) {
        ItemStack out=new ItemStack(item); sign(out,title); return out;
    }
    static void tell(ServerPlayer p,Entity speaker,String text) { Cue.overheard(p,speaker,Component.literal(text)); }
    static String label(Entity e) { return e.getName().getString(); }
    static String label(ItemStack s) { return s.getHoverName().getString(); }
    boolean say(String text) { tell(p,target==null?p:target,text); return true; }
    boolean show(ItemStack item) { Cue.show(p,b,item); return true; }
    boolean make(ItemStack result) { if(result.isEmpty()) return false; h.shrink(1); give(p,result); return true; }
    boolean buff(String key,int ticks) { start(p,key,ticks); Cue.done(l,p.blockPosition()); return true; }
    static void line(ServerPlayer p,Vec3 from,Vec3 to) {
        int steps=Math.min(24,1+(int)(from.distanceTo(to)*2));
        for(int i=1;i<=steps;i++) {
            var v=from.lerp(to,(double)i/steps);
            p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,true,v.x,v.y,v.z,1,0,0,0,0);
        }
    }
    static void glance(ServerPlayer p,Entity at) { line(p,p.getEyePosition(),at.getEyePosition()); }
    static void sound(Entity e,SoundEvent sound,float pitch) {
        e.level().playSound(null,e.blockPosition(),sound,SoundSource.PLAYERS,1,pitch);
    }
}
