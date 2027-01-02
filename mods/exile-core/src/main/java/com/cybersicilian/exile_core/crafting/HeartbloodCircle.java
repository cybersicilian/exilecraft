package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.multiblock.form.ProcessWork;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Action;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Cast;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Panel;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Spell;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.State;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import com.cybersicilian.exile_core.multiblock.service.ServiceWork;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The controller saves blood, soul and rod charges. Incomplete channels return their draw to the caster’s bar. */
public final class HeartbloodCircle implements FormedBehaviour, MachinePanelSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "heartblood_circle");
    public static final String KEY = "exile_core.heartblood.";
    private record Channel(FormedMasterBlockEntity master, CraftingStumpBlockEntity tray,
                           HeartbloodLayout rules, Action action, Spell spell, int tier, int links, int reduction, long start, Draw draw,
                           PlinthRites.Binding binding) {}

    /** One outstanding draw per player. Limit returns to the real bar so a cancel cannot farm overflow. */
    private static final class Draw {
        private int paid;
        private final boolean free;
        Draw(ServerPlayer p) { free = p.isCreative(); }

        boolean advance(ServerPlayer p, Spell spell, int age) {
            if (free != p.isCreative()) return false;
            if (free) return true;
            int due = RitualRules.drawn(spell.cost(), spell.ticks(), age) - paid;
            if (due <= 0) return true;
            var body = Spellcraft.body();
            if (!(body.mana(p) >= due)) return false;
            body.addMana(p, -due);
            paid += due;
            return true;
        }

        float refund(ServerPlayer p) {
            if (paid == 0) return 0;
            var body = Spellcraft.body();
            float was = body.mana(p);
            float credit = Math.min(paid, body.maxMana(p) - was);
            paid = 0;
            if (!(credit > 0)) return 0;
            body.addMana(p, credit);
            return Math.clamp(body.mana(p) - was, 0f, credit);
        }
    }
    private static final Map<UUID, Channel> channels = new HashMap<>();

    public static FormedMasterBlockEntity master(Level level, BlockPos altar) {
        if (!level.hasChunkAt(altar) || CraftingStumpBlock.kind(level.getBlockState(altar)) != StationKind.HEARTBLOOD_ALTAR
                || !(level.getBlockEntity(altar.below()) instanceof FormedMasterBlockEntity m)
                || !ID.equals(m.definition()) || m.originals().size() != 13) return null;
        for (int i=0; i<4; i++) if (!level.hasChunkAt(cupPos(m,i))) return null;
        return m;
    }

    public static BlockPos cupPos(FormedMachine m, int i) {
        int x = i%2*2-1, z = i/2*2-1;
        for (int n=0; n<m.rotation(); n++) { int old = x; x = -z; z = old; }
        return m.controllerPos().offset(x,1,z);
    }

    public static float partialCup(FormedMachine m) {
        return ChaliceInlet.partial(m)/(float)RitualRules.CUP_MB;
    }

    static int cups(FormedMachine m) {
        int mask = 0;
        if (m != null) for (int i=0; i<4; i++) if (m.data().getBoolean("cup_"+i)) mask |= 1<<i;
        return mask;
    }

    static void fill(FormedMachine m, int i, boolean filled) {
        int was = ChaliceInlet.amount(m);
        if (filled && (cups(m) & 1<<i)==0)
            HeartbloodEffects.poured(m,1<<i,RitualRules.firstCup(cups(m),false),partialCup(m));
        m.data().putBoolean("cup_"+i, filled);
        m.data().putBoolean("awakened", cups(m) != 0);
        RitualWork.transfer(m, i, ChaliceInlet.amount(m) - was);
        m.changed();
    }

    @Override public void unforming(FormedMachine m) { CairnSpawns.remove(m); StarAura.release(m); }

    @Override public boolean ticks() { return true; }

    @Override public void serverTick(FormedMachine m) {
        if (!CairnWatch.due(m)) return;
        var rules = HeartbloodLayout.rules();
        if (rules == null || master(m.level(),m.controllerPos().above()) != m) {
            CairnSpawns.remove(m);
            return;
        }
        boolean free = channels.values().stream().noneMatch(c -> c.master == m);
        RitualWork.restore(m, free);
        CairnWatch.pulse(m,rules,free);
        CairnSpawns.refresh(m);
        CairnConfluence.tick(m,rules,free);
    }

    @Override public Tell tell(FormedMachine m, String part) {
        return CairnWatch.reading(m,part);
    }

    private static void collect(ServerPlayer sp, FormedMachine m, int i) {
        fill(m, i, true);
        Cue.glance(sp, cupPos(m,i), Cue.Gauge.PROGRESS, Integer.bitCount(cups(m))/4.0);
    }

    @Override
    public ItemInteractionResult use(FormedMachine machine, String part, Player player, InteractionHand hand,
                                     ItemStack stack, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp) || sp.isSpectator())
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        BlockPos pos = machine.controllerPos().above();
        if (master(sp.level(),pos) != machine || !reachable(sp,pos)) return ItemInteractionResult.FAIL;
        if (!part.equals("chalice")) {
            var layout = HeartbloodLayout.rules();
            if (layout != null && StarAura.install(sp,machine,stack)) return ItemInteractionResult.SUCCESS;
            if (stack.is(Items.AMETHYST_SHARD)) {
                var rules=HeartbloodLayout.rules();
                if (rules!=null) CairnWatch.guide(sp,machine,rules,hit.getBlockPos());
                return ItemInteractionResult.SUCCESS;
            }
            if (!stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            open(sp,pos);
            return ItemInteractionResult.SUCCESS;
        }
        for (int i=0; i<4; i++) if (cupPos(machine,i).equals(hit.getBlockPos())) {
            vessel(sp,machine,i,stack);
            break;
        }
        return ItemInteractionResult.SUCCESS;
    }

    /** Chalices only store blood. A glass bottle trades places with exactly one sealed vessel. */
    private static void vessel(ServerPlayer p, FormedMachine m, int i, ItemStack held) {
        var pos = cupPos(m,i);
        boolean full = (cups(m) & 1<<i) != 0;
        boolean draw = held.is(Items.GLASS_BOTTLE);
        if (!draw && !held.is(CraftingRegistry.BLOOD_VESSEL.get())) {
            Cue.glance(p,pos,Cue.Gauge.PROGRESS,full ? 1 : 0,
                    new ItemStack(full ? CraftingRegistry.BLOOD_VESSEL.get() : Items.GLASS_BOTTLE));
            return;
        }
        if (!draw && ChaliceInlet.available(m)<0) { Cue.no(p,pos,Why.FULL); return; }
        if (draw != full) { Cue.no(p,pos,full ? Why.FULL : Why.EMPTY); return; }
        if (draw && channels.values().stream().anyMatch(c -> c.master == m)) { Cue.no(p,pos,Why.BUSY); return; }
        if (!ItemStack.isSameItemSameComponents(held,new ItemStack(held.getItem()))) {
            Cue.no(p,pos,Why.WRONG_TOOL); return;
        }
        var output = new ItemStack(draw ? CraftingRegistry.BLOOD_VESSEL.get() : Items.GLASS_BOTTLE);
        // No drops or lost bottles if the other slots are full.
        if (held.getCount() == 1) p.setItemInHand(InteractionHand.MAIN_HAND,output);
        else {
            if (!p.getInventory().add(output)) { Cue.no(p,pos,Why.FULL); return; }
            held.shrink(1);
        }
        if (!draw) collect(p,m,i);
        else {
            fill(m,i,false);
            Cue.burst(p.serverLevel(),Vec3.atCenterOf(pos),SoundEvents.BOTTLE_FILL,.6f,1.3f,ParticleTypes.CRIMSON_SPORE,6);
        }
    }

    static void basin(ServerPlayer p, BlockPos pos, ItemStack held) {
        if (!reachable(p,pos)) return;
        var rules = HeartbloodLayout.rules();
        var m = master(p.level(),pos);
        if (m != null && rules != null && StarAura.install(p,m,held)) return;
        if (m != null && rules != null && held.is(Items.AMETHYST_SHARD)) {
            var existing = channels.get(p.getUUID());
            if (existing != null && existing.master == m) {
                interrupt(p);
                Cue.no(p,pos,Why.TURNED);
                return;
            }
            Action pattern = rules.identify(p.level().getBlockEntity(pos));
            if (pattern != Action.NONE) {
                panel(p,pos,false,pattern,null);
                if (!channeling(p) || channels.get(p.getUUID()).master != m) open(p,pos);
                return;
            }
        }
        if (m == null || rules == null || !rules.sacrifices().contains(held.getItem())) { open(p,pos); return; }
        int i = ChaliceInlet.available(m);
        if (i < 0) { Cue.no(p,pos,Why.FULL); return; }
        if (!ItemStack.isSameItemSameComponents(held,new ItemStack(held.getItem()))) {
            Cue.no(p,pos,Why.WRONG_TOOL); return;
        }
        held.consume(1,p);
        collect(p,m,i);
    }

    /** A temporary ally accepts combat orders only. No breeding, leashing or equipping pet gear. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void preventPetGear(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        if (PlinthRites.called(event.getTarget())) event.setCanceled(true);
    }

    /** A real player's hostile kill on the dais fills at most one empty cup. No passive or player deaths. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void sacrifice(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer dead) interrupt(dead);
        if (!(event.getEntity() instanceof Mob mob) || !(mob instanceof Enemy)
                || !(event.getSource().getEntity() instanceof ServerPlayer sp) || sp instanceof FakePlayer
                || sp.isSpectator() || CairnFriends.allied(mob) || mob.isAlliedTo(sp) || sp.level() != mob.level() || !PlinthRites.eligible(mob)) return;
        PlinthRites.mend(sp,mob);
        BlockPos feet = mob.blockPosition();
        for (int dy=0; dy<=1; dy++) for (int x=-1; x<=1; x++) for (int z=-1; z<=1; z++) {
            BlockPos at = feet.offset(x,-dy,z);
            if (!sp.level().hasChunkAt(at) || !(sp.level().getBlockEntity(at.below()) instanceof FormedMasterBlockEntity)) continue;
            var m = master(sp.level(),at);
            if (m == null || !reachable(sp,at)) continue;
            if (channels.values().stream().noneMatch(c -> c.master == m && c.action == Action.SOUL_STITCH))
                PlinthRites.remember(m,sp,mob);
            int i = ChaliceInlet.available(m);
            if (i >= 0) collect(sp,m,i);
            return;
        }
    }

    private static boolean reachable(ServerPlayer p, BlockPos pos) {
        return p.isAlive() && !p.isSpectator() && p.canInteractWithBlock(pos,0)
                && p.level().hasChunkAt(pos) && p.level().mayInteract(p,pos)
                && CraftingStumpBlock.kind(p.level().getBlockState(pos)) == StationKind.HEARTBLOOD_ALTAR;
    }

    private static State ready(ServerPlayer p, FormedMachine m, Action match, Spell spell, int tier, int paid) {
        if (m == null) return State.BUILD;
        if (match == Action.NONE) return State.PATTERN;
        if (!p.isCreative() && Acts.of(p) < spell.school().openAct()) return State.LOCKED;
        if (tier < spell.tier()) return State.TIER;
        if (match.spawns() && CairnSpawns.full(m,match)) return State.ACTIVE;
        if (match.star()) {
            if (!StarAura.charged(m)) return State.STAR;
            if (StarAura.bound(m,match)) return State.ACTIVE;
        } else if (match.ward()) {
            if (CairnWatch.rod(m) == null) return State.ROD;
            if (CairnWatch.ward(m) != Action.NONE) return State.PRIMED;
        } else if (match.worldly()) {
            var check=PlinthRites.ready(p,m,match);
            if (check!=State.READY) return check;
        } else if (spell.radius() == 0 && p.hasEffect(effect(match))) return State.ACTIVE;
        if (RitualRules.remaining(cups(m),spell.blood()) < 0) return State.EMPTY;
        if (spell.count() > 0 && (p.getOffhandItem().getCount() < spell.count() ||
                !ItemStack.isSameItemSameComponents(p.getOffhandItem(),new ItemStack(spell.offering())))) return State.OFFERING;
        if (!p.isCreative() && !(Spellcraft.body().mana(p) >= spell.cost() - paid)) return State.LOW;
        return State.READY;
    }

    static void open(ServerPlayer p, BlockPos pos) { panel(p,pos,true,null,null); }

    static void cast(ServerPlayer p, Cast request) {
        if (!reachable(p,request.pos())) return;
        if (request.action() == Action.CANCEL) {
            Channel c = channels.get(p.getUUID());
            if (c != null && c.tray.getLevel() == p.level() && c.tray.getBlockPos().equals(request.pos()))
                interrupt(p);
        }
        panel(p,request.pos(),false,request.action(),null);
    }

    private static void panel(ServerPlayer p, BlockPos pos, boolean open, Action request, State result) {
        if (!reachable(p,pos)) return;
        var rules = HeartbloodLayout.rules();
        if (rules == null) { Cue.no(p,pos,Why.MISSING); return; }
        var m = master(p.level(),pos);
        var courses = rules.survey(p.level(),pos,m != null);
        int tier = m == null ? 1 : courses.tier();
        var tray = p.level().getBlockEntity(pos);
        Action match = rules.identify(tray);
        int links = m==null ? 0 : CairnConfluence.scan(p.level(),pos,false);
        var active = m == null ? null : channels.values().stream().filter(c -> c.master == m).findFirst().orElse(null);
        int reduction = active == null ? ServiceWork.channelReduction(ServiceWork.ritualCapacity(m)) : active.reduction;
        var rites = rules.rites().stream().map(r -> active != null && active.action == r.action()
                ? active.spell : r.spell(tier,links,reduction)).toList();
        var spell = rites.stream().filter(r -> r.action()==match).findFirst().orElse(null);
        long now = p.serverLevel().getGameTime();
        var mine = channels.get(p.getUUID());
        boolean own = mine != null && mine.master == m;
        State state = own ? State.CHANNEL : mine != null || channels.values().stream().anyMatch(c -> c.master == m)
                ? State.BUSY : ready(p,m,match,spell,tier,0);
        if (state == State.READY && match == request && tray instanceof CraftingStumpBlockEntity stump) {
            channels.put(p.getUUID(), new Channel(m,stump,rules,match,spell,tier,links,reduction,now,new Draw(p),
                    match==Action.SOUL_STITCH ? PlinthRites.Binding.start(m,p) : null));
            m.data().putLong("cairn_start",now);
            m.data().putInt("cairn_duration",spell.ticks());
            m.data().putString("cairn_cast",match.key());
            RitualWork.begin(m, spell, tier, p.isCreative(), now);
            m.changed();
            state = State.CHANNEL;
            if (match==Action.TEMPEST) HeartbloodEffects.channel(p.serverLevel(),pos,match,0,spell.ticks());
            else stump.sound(SoundEvents.AMETHYST_BLOCK_CHIME,1f,.65f);
        }
        int mana = p.isCreative() ? 1000 : (int)Spellcraft.body().mana(p);
        ToClient.send(p,new Panel(pos,open,rites,p.isCreative() ? 10 : Acts.of(p),result == null ? state : result,match,
                tier,cups(m),mana,own ? (int)(now-mine.start) : 0,courses.pots(),courses.rows(),
                m!=null && CairnWatch.rod(m)!=null,m!=null && CairnWatch.tap(m)!=null,CairnWatch.ward(m),CairnWatch.shots(m),
                PlinthRites.soul(m,p),com.cybersicilian.exile_core.world.weather.Sky.source(p.level()).local(),
                StarAura.charged(m),StarAura.primary(m),StarAura.bound(m,Action.STAR_RENEWAL)));
    }

    public static Action casting(FormedMachine m, long now) {
        int duration=m.data().getInt("cairn_duration");
        long age=now-m.data().getLong("cairn_start");
        if (duration>0 && age>=0 && age<duration) {
            String key=m.data().getString("cairn_cast");
            for (Action a : HeartbloodMessages.RITES) if (a.key().equals(key)) return a;
        }
        return Action.NONE;
    }

    /** The client interpolates one synchronized start instead of receiving per-frame updates. */
    public static float channelPhase(FormedMachine m, long now, float partial) {
        int duration=m.data().getInt("cairn_duration");
        if (duration<=0) return 0;
        long age=now-m.data().getLong("cairn_start");
        return age>=0 && age<duration ? (age+partial)/duration : 0;
    }

    private static void stopMotion(Channel c) {
        c.master.data().remove("cairn_duration");
        c.master.data().remove("cairn_start");
        c.master.data().remove("cairn_cast");
    }

    static boolean channeling(ServerPlayer p) { return channels.containsKey(p.getUUID()); }

    static void interrupt(ServerPlayer p) {
        Channel c = channels.remove(p.getUUID());
        if (c == null) return;
        stopMotion(c);
        int paid = c.draw.paid;
        RitualWork.abort(c.master, "interrupted", paid, c.draw.refund(p));
    }

    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) interrupt(p);
    }
    @SubscribeEvent public void changedDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) interrupt(p);
    }
    @SubscribeEvent public void stopping(net.neoforged.neoforge.event.server.ServerStoppingEvent e) {
        e.getServer().getPlayerList().getPlayers().forEach(HeartbloodCircle::interrupt);
    }
    @SubscribeEvent public void stop(ServerStoppedEvent e) { channels.clear(); }
    @SubscribeEvent public void tick(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p && channeling(p)) advance(p);
    }

    static void advance(ServerPlayer p) {
        Channel c = channels.get(p.getUUID());
        if (c == null) return;
        BlockPos pos = c.tray.getBlockPos();
        int age = (int)(p.serverLevel().getGameTime() - c.start);
        boolean finish = age >= c.spell.ticks();
        boolean sound = c.tray.getLevel() == p.level() && reachable(p,pos) && c.rules == HeartbloodLayout.rules()
                && master(p.level(),pos) == c.master && p.level().getBlockEntity(pos) == c.tray
                && (c.binding==null || c.binding.unchanged(c.master,p))
                && c.rules.identify(c.tray) == c.action && age >= 0 && age <= c.spell.ticks()+1;
        if (sound && (age%5 == 0 || finish)) {
            sound = c.rules.tier(p.level(),pos) == c.tier
                    && (CairnConfluence.scan(p.level(),pos,false) & c.links)==c.links
                    && ready(p,c.master,c.action,c.spell,c.tier,c.draw.paid) == State.READY;
        }
        if (sound) sound = c.draw.advance(p,c.spell,age);
        if (sound && !finish) {
            if (age>0) HeartbloodEffects.channel(p.serverLevel(),pos,c.action,age,c.spell.ticks());
            if (age%5 == 0) {
                RitualWork.progress(c.master, c.draw.paid);
                panel(p,pos,false,null,null);
            }
            return;
        }
        channels.remove(p.getUUID());
        stopMotion(c);
        State result = sound ? release(p,c) : State.BROKEN;
        if (result != State.DONE) {
            int paid = c.draw.paid;
            RitualWork.abort(c.master, result.name().toLowerCase(java.util.Locale.ROOT), paid, c.draw.refund(p));
            Cue.no(p,result == State.QUIET ? Why.EMPTY : Why.TURNED);
        }
        if (c.tray.getLevel() == p.level()) panel(p,pos,false,null,result);
    }

    private static net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect(Action rite) {
        return switch (rite) {
            case OWL_EYE -> MobEffects.NIGHT_VISION;
            case DEEP_PICK -> MobEffects.DIG_SPEED;
            case HOLLOW_BELL -> MobEffects.WEAKNESS;
            case STORM_SIGHT -> MobEffects.GLOWING;
            case FEATHERFALL -> MobEffects.SLOW_FALLING;
            case WINDSTEP -> MobEffects.MOVEMENT_SPEED;
            case RIME_BIND -> MobEffects.MOVEMENT_SLOWDOWN;
            case TIDE_LUNG -> MobEffects.WATER_BREATHING;
            case BLOOM -> MobEffects.REGENERATION;
            case CINDER_SKIN -> MobEffects.FIRE_RESISTANCE;
            case NIGHT_VEIL -> MobEffects.INVISIBILITY;
            case HEART_WARD -> MobEffects.ABSORPTION;
            default -> throw new IllegalArgumentException("No rite for " + rite);
        };
    }

    /** Commit blood and the caster’s offering only after a successful effect. Never write to shared wells. */
    private static State release(ServerPlayer p, Channel c) {
        BlockPos pos = c.tray.getBlockPos();
        int ticks = ServiceWork.ritualDuration(c.master, c.spell.seconds()*20);
        int count = 0;

        int amplifier = c.action == Action.HEART_WARD || c.action == Action.RIME_BIND ? 1 : 0;
        int before = cups(c.master);
        int after = RitualRules.remaining(before,c.spell.blood());
        if (after < 0) return State.BROKEN;
        if (c.action.star()) {
            if (!StarAura.bind(c.master,c.action)) return State.BROKEN;
        } else if (c.action.ward()) {
            CairnWatch.prime(c.master,c.spell);
        } else if (c.action.aid()) {
            if (!CairnWatch.aid(p.serverLevel(),pos,c.spell)) return State.QUIET;
        } else if (c.action.spawns()) {
            CairnSpawns.cast(c.master,c.spell);
        } else if (c.action.worldly()) {
            State result=PlinthRites.release(p,c.master,c.spell,c.binding);
            if (result!=State.DONE) return result;
        } else if (c.spell.radius() > 0) {
            var effect=effect(c.action);
            int r = c.spell.radius();
            Vec3 at = Vec3.atCenterOf(pos);
            for (Mob target : p.serverLevel().getEntitiesOfClass(Mob.class,new AABB(pos).inflate(r),
                    m -> m instanceof Enemy && !CairnFriends.allied(m) && m.isAlive() && !m.isAlliedTo(p) && m.distanceToSqr(at) <= r*r)) {
                if (!target.hasEffect(effect) && target.addEffect(new MobEffectInstance(effect,ticks,amplifier),p)) count++;
            }
            if (count == 0) return State.QUIET;
        } else if (!p.addEffect(new MobEffectInstance(effect(c.action),ticks,amplifier),p)) return State.BROKEN;
        int paid = 0;
        if (c.spell.count()>0) {
            var held=p.getOffhandItem();
            var offered=held.copy();
            held.consume(c.spell.count(),p);
            paid=offered.getCount()-held.getCount();
            if (paid>0) ProcessWork.commit(c.master,30,new ProcessWork.Batch().add(offered,paid),
                    new ProcessWork.Batch(),ProcessWork.Destination.EFFECT);
        }
        for (int i=0; i<4; i++) if (((before ^ after) & 1<<i)!=0) c.master.data().putBoolean("cup_"+i,false);
        c.master.data().putBoolean("awakened",after!=0);
        if (c.action==Action.TEMPEST)
            c.master.data().putLong("tempest_until",p.serverLevel().getGameTime()+CairnMotion.FLASH_TICKS);
        RitualWork.paid(c.master, before, after, c.draw.paid, paid);
        c.master.changed();
        if (c.action.star()) StarAura.pulse(p.serverLevel(),c.master,c.tier);
        Spellcraft.mark(p,List.of(c.spell.school()));
        HeartbloodEffects.release(p,pos,c.action);
        com.cybersicilian.exile_core.progress.OperatorCredit.award(p, ID.toString());
        Cue.glance(p,pos,Cue.Gauge.PROGRESS,1,new ItemStack(c.spell.pattern().get(0)));
        return State.DONE;
    }

    @Override
    public List<MachineSettings.Def> settings() { return List.of(MachineSettings.TRANSFER); }

    @Override public List<MachinePanel.Gauge> gauges(FormedMachine m) {
        return List.of(PanelReadings.gauge(Cue.Gauge.FILL, Items.GLASS_BOTTLE, ChaliceInlet.amount(m),
                        4L * RitualRules.CUP_MB, "mb", "blood"),
                PanelReadings.count(Items.FLOWER_POT, Integer.bitCount(cups(m)), 4, "cups"));
    }

    @Override public MachinePanel.State state(FormedMachine m) {
        if (channels.values().stream().anyMatch(c -> c.master == m))
            return PanelReadings.state(MachinePanel.Kind.WORKING, "channel");
        if (cups(m) == 0) return PanelReadings.need(m, "chalice", Items.AIR, "pour");
        return PanelReadings.state(MachinePanel.Kind.IDLE, "ritual").pointing(m.controllerPos().above(), ItemStack.EMPTY);
    }
}
