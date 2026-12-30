package com.cybersicilian.exile_core.pickpocket;

import static com.cybersicilian.exile.rules.pickpocket.PickpocketRules.*;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.pickpocket.PickpocketRules;
import com.cybersicilian.exile.rules.pickpocket.PickpocketRules.Mark;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.shop.ShopValues;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Pickpocketing (#1430, docs/realms.md § R10): sneak-use with an empty hand from behind on a townsperson
 * ({@code #exile_core:pickpocket/townsfolk}) opens their pocket view ({@link PocketNet.View}); Pocket a Mob opens a
 * hostile's, Master Thief a boss's. Players are never marks. A lift (or, with Plant, a plant) takes
 * {@link PickpocketRules#liftTicks}; the thief must keep sneaking within reach, behind unless they have Bump. When it
 * ends the mark and every bystander {@link com.cybersicilian.exile_core.api.Sight Sight} says sees the thief may catch
 * it ({@link Caught}). Uncaught, the item moves, carrying the owner's mark ({@link LiftedMark}) unless Clean Hands, and
 * the act trains Pickpocketing ({@code exile_core:pickpocket} and {@code exile_core:plant} in {@code act_xp/niche.json}).
 * The odds and timing are {@link PickpocketRules}. The look-at panel shows a lift's odds ({@link #liftChance}), the
 * Diary hints the first steps ({@link ThiefHints}), and docs/crime/thief.md walks it as a player meets it.
 */
public final class Pickpocket {
    private Pickpocket() {}

    public static final ResourceLocation LIFT = id("pickpocket"), PLANT_ACT = id("plant");
    public static final TagKey<EntityType<?>> TOWNSFOLK = TagKey.create(Registries.ENTITY_TYPE, id("pickpocket/townsfolk"));
    /** What Reverse Pickpocket plants lit. */
    public static final TagKey<Item> BOMBS = TagKey.create(Registries.ITEM, id("pickpocket/bombs"));
    static final int FUSE = 60;

    /** A mark's grudge against a thief it caught; Exile Commons adds the townsfolk's ({@link #addGrudge}). */
    @FunctionalInterface
    public interface Grudge {
        /** {@code weight} is 1 for a full grudge, less with the skill's {@code grudge_caught} bonus. */
        void hold(ServerLevel level, LivingEntity mark, ServerPlayer thief, double weight);
    }

    /** Adds a grudge every catch by the mark itself hears. */
    public static void addGrudge(Grudge g) {
        Caught.GRUDGES.add(java.util.Objects.requireNonNull(g));
    }

    /** An open pocket view, and the lift under way in it ({@code endsAt} below 0: none yet). */
    record Session(LivingEntity victim, Mark mark, int slot, int hotbar, long endsAt) {
        Session lifting(int slot, int hotbar, long endsAt) { return new Session(victim, mark, slot, hotbar, endsAt); }

        int entity() { return victim.getId(); }

        boolean busy() { return endsAt >= 0; }
    }

    static final Map<UUID, Session> SESSIONS = new HashMap<>();
    /** Ticks each thief with an open pocket has been out of position in a row ({@link PickpocketRules#SLIP_TICKS}). */
    private static final Map<UUID, Integer> SLIPS = new HashMap<>();
    /** The dice; GameTests swap them to force a catch or a clean lift. */
    static DoubleSupplier rolls = () -> ThreadLocalRandom.current().nextDouble();

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    public static void init(IEventBus modBus) {
        LiftedMark.init(modBus);
        PocketNet.init(modBus);
        // Before Legends' talk box (HIGH), which takes the same sneak-use: from behind it is a lift, face on a talk.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Pickpocket::interact);
        NeoForge.EVENT_BUS.addListener(Pickpocket::tick);
        Shadowing.init();
        ThiefHints.init();
    }

    /** Who {@code e} is to a thief. */
    public static Mark mark(Entity e) {
        if (e instanceof Player) return Mark.PLAYER;
        if (!(e instanceof LivingEntity)) return Mark.OTHER;
        if (e.getType().is(Tags.EntityTypes.BOSSES)) return Mark.BOSS;
        if (e.getType().is(TOWNSFOLK)) return Mark.TOWNSFOLK;
        if (e instanceof Enemy) return Mark.HOSTILE;
        return Mark.OTHER;
    }

    /**
     * Turns out a fallen mark's pockets for {@code by} (Looting, #1501): whatever no pickpocket lifted, filled first
     * when due, its coin included. Townsfolk, hostiles and bosses (a boss's one pocket, once); nothing for anyone else.
     */
    public static List<ItemStack> turnOut(ServerLevel level, LivingEntity fallen, ServerPlayer by) {
        Mark kind = mark(fallen);
        if (kind != Mark.TOWNSFOLK && kind != Mark.HOSTILE && kind != Mark.BOSS) return List.of();
        return Pockets.empty(level, fallen, kind, by);
    }

    /** The loot table a mark's pockets fill from, {@code <namespace>:pickpocket/<path>} (empty when the pack has none). */
    public static net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> pocketTable(LivingEntity mark) {
        return Pockets.table(mark);
    }

    public static int level(ServerPlayer p) {
        return Skill.byId(SKILL).map(s -> ExileSkills.level(p, s)).orElse(0);
    }

    private static void interact(PlayerInteractEvent.EntityInteract e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)) return;
        if (!p.isShiftKeyDown() || !p.getMainHandItem().isEmpty()) return;
        if (open(p, e.getTarget())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Opens {@code target}'s pocket to {@code p} if it is a mark they can reach for now; false otherwise. */
    public static boolean open(ServerPlayer p, Entity target) {
        Mark mark = mark(target);
        if (!(target instanceof LivingEntity v) || !v.isAlive()) return false;
        if (PickpocketRules.refusal(mark, level(p), ExileSkills.has(p, POCKET_A_MOB)).isPresent()) return false;
        if (!inReach(p, v, mark)) return false;
        if(v instanceof ServerPlayer owner)com.cybersicilian.exile_core.skills.FeatTools.awaken(owner);
        SESSIONS.put(p.getUUID(), new Session(v, mark, -1, -1, -1));
        show(p, v, mark);
        return true;
    }

    /**
     * The chance a lift from {@code target} right now goes uncaught by everyone, the figure on the look-at panel; empty
     * when {@code p} can't reach into its pockets from where they stand (not sneaking, not behind, a player, a gate).
     */
    public static OptionalDouble liftChance(ServerPlayer p, Entity target) {
        Mark mark = mark(target);
        if (!(target instanceof LivingEntity v) || !v.isAlive()) return OptionalDouble.empty();
        if (PickpocketRules.refusal(mark, level(p), ExileSkills.has(p, POCKET_A_MOB)).isPresent()) return OptionalDouble.empty();
        if (!inReach(p, v, mark)) return OptionalDouble.empty();
        return OptionalDouble.of(Caught.clean(p.serverLevel(), p, v, level(p)));
    }

    /** Sends the pocket view as the thief sees it. */
    static void show(ServerPlayer p, LivingEntity v, Mark mark) {
        int level = level(p);
        List<ItemStack> items = Pockets.view(p.serverLevel(), v, mark, p);
        int full = 0;
        if (!PickpocketRules.seesContents(level)) {
            boolean shapes=ExileSkills.has(p,"pickpocketing.window_shop");
            for (int i = 0; i < items.size(); i++) {
                if (!items.get(i).isEmpty()) {
                    full |= 1 << i;
                    if (shapes) full=PocketShape.of(items.get(i)).put(full,i);
                }
                items.set(i, ItemStack.EMPTY);
            }
        }
        ToClient.send(p, new PocketNet.View(v.getId(), v.getName(), items, full, Pockets.hands(mark),
                PickpocketRules.canPlant(level), liftTicks(level, touching(p, v))));
    }

    /** The client's lift, plant or leave. */
    static void act(ServerPlayer p, PocketNet.Act a) {
        Session s = SESSIONS.get(p.getUUID());
        if (s == null || s.entity() != a.entity()) return;
        if (a.slot() < 0 && a.hotbar() < 0) { SESSIONS.remove(p.getUUID()); SLIPS.remove(p.getUUID()); return; }
        if (s.busy()) return;
        LivingEntity v = victim(p, s);
        if (v == null || !valid(p, v, s.mark(), a.slot(), a.hotbar())) { close(p, s); return; }
        if (!inReach(p, v, s.mark(), true)) return; // slipped out of position: settle back in first
        boolean bump = a.hotbar() < 0 && touching(p, v);
        if (bump) com.cybersicilian.exile_core.cue.Cue.say(p,
                net.minecraft.network.chat.Component.translatableWithFallback("exile_core.pickpocket.bump", "Excuse me!"));
        long ends = p.serverLevel().getGameTime() + liftTicks(level(p), bump);
        SESSIONS.put(p.getUUID(), s.lifting(a.hotbar() >= 0 ? -1 : a.slot(), a.hotbar(), ends));
    }

    private static boolean touching(ServerPlayer p, LivingEntity v) {
        // Vanilla collision separates bodies before the interaction packet arrives.
        return p.getBoundingBox().inflate(.125).intersects(v.getBoundingBox())
                && p.hasLineOfSight(v) && ExileSkills.has(p, BUMP);
    }

    private static boolean valid(ServerPlayer p, LivingEntity v, Mark mark, int slot, int hotbar) {
        if (hotbar >= 0) {
            if (hotbar > 8 || !PickpocketRules.canPlant(level(p))) return false;
            ItemStack planted = p.getInventory().getItem(hotbar);
            if (planted.isEmpty() || !Pockets.roomFor(p.serverLevel(), v)) return false;
            return !planted.is(BOMBS) || canPlantBomb(mark, ExileSkills.has(p, REVERSE_PICKPOCKET));
        }
        return slot >= 0 && slot < POCKETS + Pockets.hands(mark);
    }

    /** The session's mark while it is still alive and in the thief's level. */
    @Nullable
    private static LivingEntity victim(ServerPlayer p, Session s) {
        LivingEntity v = s.victim();
        return v.isAlive() && !v.isRemoved() && v.level() == p.level() ? v : null;
    }

    /** Within reach, sneaking, and behind the mark unless Bump (or a boss mid-fight) excuses it. */
    static boolean inReach(ServerPlayer p, LivingEntity v, Mark mark) {
        return inReach(p, v, mark, false);
    }

    /**
     * {@link #inReach(ServerPlayer, LivingEntity, Mark)}, or with {@code staying} for a thief already in the pocket:
     * then the mark may turn its shoulder ({@link PickpocketRules#stillBehind}) as long as the thief stays out of its
     * view.
     */
    static boolean inReach(ServerPlayer p, LivingEntity v, Mark mark, boolean staying) {
        if(v instanceof ServerPlayer owner && com.cybersicilian.exile_core.character.Characters.has(owner,"deep_pockets"))return false;
        if (!p.isShiftKeyDown() || p.isSpectator() || p.distanceToSqr(v) > REACH * REACH) return false;
        if (!needsBehind(mark, touching(p, v))) return true;
        double dx = p.getX() - v.getX(), dz = p.getZ() - v.getZ();
        return staying ? stillBehind(v.yBodyRot, dx, dz) : behind(v.yBodyRot, dx, dz);
    }

    private static void tick(ServerTickEvent.Post e) {
        if (SESSIONS.isEmpty()) return;
        for (UUID id : List.copyOf(SESSIONS.keySet())) {
            ServerPlayer p = e.getServer().getPlayerList().getPlayer(id);
            Session s = SESSIONS.get(id);
            if (p == null) { SESSIONS.remove(id); SLIPS.remove(id); continue; }
            LivingEntity v = victim(p, s);
            if (v == null) { close(p, s); continue; }
            if (!inReach(p, v, s.mark(), true)) {
                // A moment out of position (a missed packet, a step back, the mark shifting) is forgiven; the lift
                // waits for the thief to settle back in, and only a real slip shuts the pocket (#3330).
                int slipped = SLIPS.merge(id, 1, Integer::sum);
                if (slipped > SLIP_TICKS) close(p, s);
                continue;
            }
            SLIPS.remove(id);
            if (s.busy() && p.serverLevel().getGameTime() >= s.endsAt()) finish(p, v, s);
        }
    }

    /** Ends the session and shuts the view. */
    static void close(ServerPlayer p, Session s) {
        SESSIONS.remove(p.getUUID());
        SLIPS.remove(p.getUUID());
        ToClient.send(p, new PocketNet.Close(s.entity()));
    }

    /** The lift's end now, whatever the clock says (GameTests). False when no lift was under way. */
    static boolean finishNow(ServerPlayer p) {
        Session s = SESSIONS.get(p.getUUID());
        LivingEntity v = s == null ? null : victim(p, s);
        if (v == null || !s.busy()) return false;
        finish(p, v, s);
        return true;
    }

    /** The lift ends: who caught it, then what moves and what follows. */
    private static void finish(ServerPlayer p, LivingEntity v, Session s) {
        ServerLevel level = p.serverLevel();
        boolean plant = s.hotbar() >= 0;
        // The selected hotbar item may have changed during the lift.
        if (!valid(p, v, s.mark(), s.slot(), s.hotbar())) { close(p, s); return; }
        ItemStack aimed = plant ? p.getInventory().getItem(s.hotbar()) : Pockets.view(level, v, s.mark(), p).get(s.slot());
        Caught caught = Caught.judge(level, p, v, level(p));
        if (!caught.byMark()) {
            if (plant) plant(level, p, v, s);
            else lift(level, p, v, s);
        }
        long value = plant ? 0 : ShopValues.appraise(p, aimed);
        caught.follow(level, p, v, plant, value);
        if (caught.byMark()) close(p, s);
        else {
            SESSIONS.put(p.getUUID(), new Session(s.victim(), s.mark(), -1, -1, -1));
            show(p, v, s.mark());
        }
    }

    private static void lift(ServerLevel level, ServerPlayer p, LivingEntity v, Session s) {
        ItemStack got = Pockets.take(level, v, s.mark(), s.slot());
        if (got.isEmpty()) return; // an empty pocket: nothing to show for it, nothing learned
        if (ExileSkills.has(p, CLEAN_HANDS)) got.remove(LiftedMark.TYPE.get());
        else LiftedMark.mark(got, Characters.idOf(v), (v instanceof Player vp ? Characters.name(vp) : v.getName().getString()));
        if (ExileSkills.has(p, "pickpocketing.cutpurse") && BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).getPath().endsWith("knife")) {
            v.spawnAtLocation(got);
        } else if (!p.getInventory().add(got)) p.drop(got, false);
        NicheActs.credit(p, LIFT, BuiltInRegistries.ENTITY_TYPE.getKey(v.getType()), 0);
    }

    private static void plant(ServerLevel level, ServerPlayer p, LivingEntity v, Session s) {
        ItemStack held = p.getInventory().getItem(s.hotbar());
        if (held.isEmpty()) return;
        ItemStack one = held.split(1);
        if (one.is(BOMBS)) {
            PrimedTnt bomb = new PrimedTnt(level, v.getX(), v.getY(), v.getZ(), p);
            bomb.setFuse(FUSE);
            if (!level.addFreshEntity(bomb) || !bomb.startRiding(v, true)) {
                bomb.discard();
                held.grow(1);
                return;
            }
        } else if (!Pockets.put(level, v, one)) {
            held.grow(1);
            return;
        }
        NicheActs.credit(p, PLANT_ACT, BuiltInRegistries.ENTITY_TYPE.getKey(v.getType()), 0);
    }
}
