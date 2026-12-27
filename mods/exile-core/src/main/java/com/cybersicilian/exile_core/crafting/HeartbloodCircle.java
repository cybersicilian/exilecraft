package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Action;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Cast;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Panel;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Spell;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages.State;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import com.cybersicilian.exile_core.cue.Why;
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

/** The controller persists only the filled cups. Incomplete channels return their draw to the caster’s bar. */
public final class HeartbloodCircle implements FormedBehaviour {
    static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "heartblood_circle");
    public static final String KEY = "exile_core.heartblood.";
    private record Channel(FormedMasterBlockEntity master, CraftingStumpBlockEntity tray,
                           HeartbloodLayout rules, Action action, Spell spell, int tier, long start, Draw draw) {}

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

        void refund(ServerPlayer p) {
            if (paid == 0) return;
            var body = Spellcraft.body();
            float credit = Math.min(paid, body.maxMana(p) - body.mana(p));
            paid = 0;
            if (credit > 0) body.addMana(p, credit);
        }
    }
    private static final Map<UUID, Channel> channels = new HashMap<>();

    static FormedMasterBlockEntity master(Level level, BlockPos altar) {
        if (!level.hasChunkAt(altar) || CraftingStumpBlock.kind(level.getBlockState(altar)) != StationKind.HEARTBLOOD_ALTAR
                || !(level.getBlockEntity(altar.below()) instanceof FormedMasterBlockEntity m)
                || !ID.equals(m.definition()) || m.originals().size() != 13) return null;
        for (int i=0; i<4; i++) if (!level.hasChunkAt(cupPos(m,i))) return null;
        return m;
    }

    private static BlockPos cupPos(FormedMachine m, int i) {
        int x = i%2*2-1, z = i/2*2-1;
        for (int n=0; n<m.rotation(); n++) { int old = x; x = -z; z = old; }
        return m.controllerPos().offset(x,1,z);
    }

    static int cups(FormedMachine m) {
        int mask = 0;
        if (m != null) for (int i=0; i<4; i++) if (m.data().getBoolean("cup_"+i)) mask |= 1<<i;
        return mask;
    }

    static void fill(FormedMachine m, int i, boolean filled) {
        m.data().putBoolean("cup_"+i, filled);
        m.data().putBoolean("awakened", cups(m) != 0);
        m.changed();
    }

    private static void collect(ServerPlayer sp, FormedMachine m, int i) {
        fill(m, i, true);
        Cue.burst(sp.serverLevel(), Vec3.atCenterOf(cupPos(m,i)).add(0,.25,0), SoundEvents.BOTTLE_FILL,
                .8f, .9f, ParticleTypes.CRIMSON_SPORE, 14);
        Cue.glance(sp, cupPos(m,i), Cue.Gauge.PROGRESS, Integer.bitCount(cups(m))/4.0);
    }

    @Override
    public ItemInteractionResult use(FormedMachine machine, String part, Player player, InteractionHand hand,
                                     ItemStack stack, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp) || sp.isSpectator())
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        BlockPos pos = machine.controllerPos().above();
        if (stack.isEmpty()) {
            if (master(sp.level(),pos) == null) Cue.no(sp,pos,Why.MISSING);
            else open(sp,pos);
            return ItemInteractionResult.SUCCESS;
        }
        var rules = HeartbloodLayout.rules();
        if (!part.equals("chalice") || rules == null || !rules.sacrifices().contains(stack.getItem()))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (master(sp.level(),pos) != machine || !reachable(sp,pos)) return ItemInteractionResult.FAIL;
        for (int i=0; i<4; i++) if (cupPos(machine,i).equals(hit.getBlockPos())) {
            if ((cups(machine) & (1<<i)) != 0) Cue.no(sp,hit.getBlockPos(),Why.FULL);
            else {
                stack.consume(1,sp);
                collect(sp,machine,i);
            }
            break;
        }
        return ItemInteractionResult.SUCCESS;
    }

    /** A real player's hostile kill on the dais fills at most one empty cup. No passive or player deaths. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void sacrifice(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer dead) interrupt(dead);
        if (!(event.getEntity() instanceof Mob mob) || !(mob instanceof Enemy)
                || !(event.getSource().getEntity() instanceof ServerPlayer sp) || sp instanceof FakePlayer
                || sp.isSpectator() || mob.isAlliedTo(sp) || sp.level() != mob.level()) return;
        BlockPos feet = mob.blockPosition();
        for (int dy=0; dy<=1; dy++) for (int x=-1; x<=1; x++) for (int z=-1; z<=1; z++) {
            BlockPos at = feet.offset(x,-dy,z);
            if (!sp.level().hasChunkAt(at) || !(sp.level().getBlockEntity(at.below()) instanceof FormedMasterBlockEntity)) continue;
            var m = master(sp.level(),at);
            if (m == null || !reachable(sp,at)) continue;
            int i = RitualRules.firstCup(cups(m),false);
            if (i >= 0) collect(sp,m,i);
            return;
        }
    }

    private static boolean reachable(ServerPlayer p, BlockPos pos) {
        return p.isAlive() && !p.isSpectator() && p.canInteractWithBlock(pos,0)
                && p.level().hasChunkAt(pos) && p.level().mayInteract(p,pos)
                && CraftingStumpBlock.kind(p.level().getBlockState(pos)) == StationKind.HEARTBLOOD_ALTAR;
    }

    private static State ready(ServerPlayer p, FormedMachine m, Action match, Spell spell, int paid) {
        if (m == null) return State.BUILD;
        if (match == Action.NONE) return State.PATTERN;
        if (!p.isCreative() && Acts.of(p) < spell.school().openAct()) return State.LOCKED;
        if (match == Action.FEATHERFALL && p.hasEffect(MobEffects.SLOW_FALLING)) return State.ACTIVE;
        if (cups(m) == 0) return State.EMPTY;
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
        var storm = rules.storm().spell(tier);
        var feather = rules.feather().spell(tier);
        var spell = match == Action.FEATHERFALL ? feather : storm;
        long now = p.serverLevel().getGameTime();
        var mine = channels.get(p.getUUID());
        boolean own = mine != null && mine.master == m;
        State state = own ? State.CHANNEL : mine != null || channels.values().stream().anyMatch(c -> c.master == m)
                ? State.BUSY : ready(p,m,match,spell,0);
        if (state == State.READY && match == request && tray instanceof CraftingStumpBlockEntity stump) {
            channels.put(p.getUUID(), new Channel(m,stump,rules,match,spell,tier,now,new Draw(p)));
            state = State.CHANNEL;
            stump.sound(SoundEvents.AMETHYST_BLOCK_CHIME,1f,.65f);
        }
        int mana = p.isCreative() ? spell.cost() : (int)Spellcraft.body().mana(p);
        ToClient.send(p,new Panel(pos,open,storm,feather,result == null ? state : result,match,
                tier,cups(m),mana,own ? (int)(now-mine.start) : 0,courses.pots(),courses.lower(),courses.bottom()));
    }

    static void interrupt(ServerPlayer p) {
        Channel c = channels.remove(p.getUUID());
        if (c != null) c.draw.refund(p);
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
        if (e.getEntity() instanceof ServerPlayer p && channels.containsKey(p.getUUID())) advance(p);
    }

    static void advance(ServerPlayer p) {
        Channel c = channels.get(p.getUUID());
        if (c == null) return;
        BlockPos pos = c.tray.getBlockPos();
        int age = (int)(p.serverLevel().getGameTime() - c.start);
        boolean finish = age >= c.spell.ticks();
        boolean sound = c.tray.getLevel() == p.level() && reachable(p,pos) && c.rules == HeartbloodLayout.rules()
                && master(p.level(),pos) == c.master && p.level().getBlockEntity(pos) == c.tray
                && c.rules.identify(c.tray) == c.action && age >= 0 && age <= c.spell.ticks()+1;
        if (sound && (age%5 == 0 || finish)) {
            sound = c.rules.survey(p.level(),pos,true).tier() == c.tier
                    && ready(p,c.master,c.action,c.spell,c.draw.paid) == State.READY;
        }
        if (sound) sound = c.draw.advance(p,c.spell,age);
        if (sound && !finish) {
            HeartbloodEffects.channel(p.serverLevel(),pos,c.action,age,c.spell.ticks());
            if (age%5 == 0) panel(p,pos,false,null,null);
            return;
        }
        channels.remove(p.getUUID());
        State result = sound ? release(p,c) : State.BROKEN;
        if (result != State.DONE) c.draw.refund(p);
        if (result != State.DONE) Cue.no(p,result == State.QUIET ? Why.EMPTY : Why.TURNED);
        if (c.tray.getLevel() == p.level()) panel(p,pos,false,null,result);
    }

    /** Spend one cup only after an effect lands. Never write to the shared six wells. */
    private static State release(ServerPlayer p, Channel c) {
        BlockPos pos = c.tray.getBlockPos();
        int ticks = c.spell.seconds()*20;
        int count = 0;
        if (c.action == Action.STORM_SIGHT) {
            int r = c.spell.radius();
            Vec3 at = Vec3.atCenterOf(pos);
            for (Mob target : p.serverLevel().getEntitiesOfClass(Mob.class,new AABB(pos).inflate(r),
                    m -> m instanceof Enemy && m.isAlive() && !m.isAlliedTo(p) && m.distanceToSqr(at) <= r*r)) {
                if (!target.hasEffect(MobEffects.GLOWING) && target.addEffect(new MobEffectInstance(MobEffects.GLOWING,ticks),p)) count++;
            }
            if (count == 0) return State.QUIET;
        } else if (!p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,ticks),p)) return State.BROKEN;
        fill(c.master,RitualRules.firstCup(cups(c.master),true),false);
        Spellcraft.mark(p,List.of(c.spell.school()));
        HeartbloodEffects.release(p,pos,c.action);
        Cue.glance(p,pos,Cue.Gauge.PROGRESS,1,new ItemStack(c.spell.pattern().get(0)));
        return State.DONE;
    }
}
