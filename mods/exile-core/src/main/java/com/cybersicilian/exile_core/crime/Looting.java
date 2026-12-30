package com.cybersicilian.exile_core.crime;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import com.cybersicilian.exile_core.event.CrimeActs;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.gear.AmmoSlots;
import com.cybersicilian.exile_core.pickpocket.Pickpocket;
import com.cybersicilian.exile_core.skills.PrizeRoll;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.SkillPassives;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Team;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Looting (#1501, docs/progression/skills-niche-6.md): sneak and hold use, empty-handed, over the spot where a foe your
 * side felled lies ({@code #exile_core:niche/searchable}), within 30 seconds. A search takes a moment and rolls the
 * foe's pockets table, the one Pickpocketing fills its pockets from ({@code <ns>:pickpocket/<path>}), else its own
 * drops once more.
 * <ul>
 *   <li>Bonuses: {@value #POCKET_ROLLS} is the chance of one more roll; {@value #SEARCH_TIME} cuts the search.</li>
 *   <li>20 Turn Out Their Pockets: a search also takes what its pockets still held (what no pickpocket lifted, coin
 *       and all).</li>
 *   <li>45 Strip the Fallen: a searched body can be searched once more for its weapon or one worn piece, at its wear
 *       (never a cut item).</li>
 *   <li>70 Battlefield: a raider that fell within 32 blocks of you (vanilla raids, Legends' bands) can be searched
 *       for five minutes, whoever felled it.</li>
 *   <li>99 Boss Pockets: a boss your side felled can be searched once, for its one pocket: one more roll of its drops
 *       (none if a Master Thief already lifted it).</li>
 *   <li>Perks: Quick Hands halves the search; Keys and Notes, a fallen captain carries a map to a hostile camp; Ammo
 *       Belt, found ammunition tops up the quiver or pouch slots holding it; Share the Spoils, each groupmate within 8
 *       blocks gets a roll of their own; Vulture, the first body after a fight gives the most valuable eligible roll.</li>
 * </ul>
 * Bodies are kept in one short list, pruned on each fall and search; a hold is the client repeating its use every
 * four ticks, so nothing ticks.
 */
public final class Looting {
    public static final String QUICK_HANDS = "looting.quick_hands", KEYS_AND_NOTES = "looting.keys_and_notes",
            AMMO_BELT = "looting.ammo_belt", SHARE_THE_SPOILS = "looting.share_the_spoils", VULTURE = "looting.vulture";
    public static final String POCKET_ROLLS = "looting.pocket_rolls", SEARCH_TIME = "looting.search_time";
    public static final int TURN_OUT = 20, STRIP = 45, BATTLEFIELD = 70, BOSS_POCKETS = 99;
    public static final ResourceKey<LootTable> CAPTAINS_MAP = ResourceKey.create(Registries.LOOT_TABLE,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "gameplay/looting/captains_map"));
    static final long BODY_TICKS = 600, BATTLEFIELD_TICKS = 6000, FIGHT_GAP = 120, LET_GO = 12;
    static final int SEARCH_TICKS = 30, MAX_BODIES = 64;
    static final double SEARCH_REACH = 2.5, BATTLEFIELD_REACH = 32, SHARE_REACH = 8;
    private static final EquipmentSlot[] STRIP_ORDER = {EquipmentSlot.MAINHAND, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.HEAD, EquipmentSlot.FEET, EquipmentSlot.OFFHAND};

    /** A fallen foe that can still be searched. */
    static final class Body {
        final ResourceKey<Level> dim;
        final Vec3 at;
        final long tick;
        final LivingEntity dead;
        final DamageSource source;
        final @Nullable UUID killer;
        final @Nullable String team;
        final boolean raid, captain, boss, booted;
        /** Players within {@link #BATTLEFIELD_REACH} when a raider fell. */
        final Set<UUID> near;
        /** What its pockets held when it fell (Turn Out Their Pockets; a boss's one pocket). */
        final List<ItemStack> carried;
        /** Its weapon and worn pieces (Strip the Fallen), less what dropped, once its drops are settled. */
        List<ItemStack> gear = List.of();
        boolean searched;

        Body(ServerLevel level, LivingEntity dead, DamageSource source, @Nullable ServerPlayer killer, boolean raid,
             Set<UUID> near, List<ItemStack> carried) {
            this.dim = level.dimension();
            this.at = dead.position();
            this.tick = level.getGameTime();
            this.dead = dead;
            this.source = source;
            this.killer = killer == null ? null : Characters.id(killer);
            this.booted = !dead.getItemBySlot(EquipmentSlot.FEET).isEmpty();
            Team t = killer == null ? null : killer.getTeam();
            this.team = t == null ? null : t.getName();
            this.raid = raid;
            this.captain = captain(dead);
            this.boss = dead.getType().is(Tags.EntityTypes.BOSSES);
            this.near = near;
            this.carried = carried;
            this.gear = boss ? List.of() : gear(dead);
        }
    }

    /** A search in progress: the body, when the hold began, and the last repeat seen. */
    record Hold(Body body, long start, long last) {}

    private static final Deque<Body> BODIES = new ArrayDeque<>();
    private static final Map<UUID, Hold> HOLDS = new HashMap<>();
    /** A combat burst belongs to the character. Searches never create or refresh it. */
    static final class Fight {
        long first, last;
        boolean used;

        Fight(long now) { first=last=now; }

        void hit(long now) {
            if (now<last || now-last>FIGHT_GAP) {
                first=now;
                used=false;
            }
            last=now;
        }

        boolean claim(long fell) {
            if (used || fell<first || fell>last) return false;
            used=true;
            return true;
        }
    }

    private static final Map<UUID,Fight> FIGHTS=new HashMap<>();

    @SubscribeEvent
    public void onHit(LivingDamageEvent.Post event) {
        if (event.getNewDamage()<=0 || event.getEntity().level().isClientSide()) return;
        var attacker=event.getSource().getEntity();
        var target=event.getEntity();
        if (attacker instanceof ServerPlayer p && (target instanceof Enemy || raider(target))) fighting(p);
        if (target instanceof ServerPlayer p && attacker instanceof LivingEntity other
                && (other instanceof Enemy || raider(other))) fighting(p);
    }

    private static void fighting(ServerPlayer p) {
        if (!NicheActs.real(p) || !ExileSkills.has(p,VULTURE)) return;
        long now=p.level().getGameTime();
        FIGHTS.computeIfAbsent(Characters.id(p),id->new Fight(now)).hit(now);
    }
    private static volatile Predicate<Entity> raider = e -> false;

    public Looting() {}

    private static volatile Predicate<Entity> leader=e->false;
    private static volatile java.util.function.BiFunction<ServerLevel,BlockPos,java.util.Optional<BlockPos>> camp=
            (level,pos)->java.util.Optional.empty();

    public static void provideCaptains(Predicate<Entity> leaders,
            java.util.function.BiFunction<ServerLevel,BlockPos,java.util.Optional<BlockPos>> camps) {
        leader=leaders;
        camp=camps;
    }

    public static void provideRaiders(Predicate<Entity> raiders) { raider = raiders; }

    static int level(ServerPlayer p) { return CrimeActs.level(p, "looting"); }

    static boolean raider(LivingEntity e) {
        return e instanceof Raider r && r.getCurrentRaid() != null || raider.test(e);
    }

    /** A patrol's or raid's captain, or a registered raid leader. */
    static boolean captain(LivingEntity e) {
        return e instanceof PatrollingMonster pm && pm.isPatrolLeader() || e instanceof Raider r && r.isCaptain()
                || leader.test(e);
    }

    // ---- falling -----------------------------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onKill(LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (e.isCanceled() || !(dead.level() instanceof ServerLevel level)) return;
        ServerPlayer killer = NicheActs.real(e.getSource().getEntity()) ? (ServerPlayer) e.getSource().getEntity() : null;
        boolean boss = dead.getType().is(Tags.EntityTypes.BOSSES);
        if (!boss && !dead.getType().is(CrimeActs.SEARCHABLE) && !captain(dead)) return;
        if (killer == null && (boss || !raider(dead))) return;
        fell(level, dead, e.getSource(), killer);
    }

    /** Keeps a fallen foe to be searched, with what its pockets held. A raider needs no player killer. */
    public static void fell(ServerLevel level, LivingEntity dead, DamageSource source, @Nullable ServerPlayer killer) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        prune(level.getGameTime());
        if (BODIES.size() >= MAX_BODIES) BODIES.pollFirst();
        boolean raid = raider(dead);
        Set<UUID> near = !raid ? Set.of() : level.getEntitiesOfClass(ServerPlayer.class,
                dead.getBoundingBox().inflate(BATTLEFIELD_REACH)).stream().map(Characters::id).collect(Collectors.toSet());
        List<ItemStack> carried = killer == null ? List.of() : Pickpocket.turnOut(level, dead, killer);
        var body=new Body(level, dead, source, killer, raid, near, carried);
        BODIES.addLast(body);
        if (killer!=null && (dead instanceof Enemy || raid)) fighting(killer);
        for (UUID id:near) {
            var fight=FIGHTS.get(id);
            if (fight!=null && body.tick-fight.last<=FIGHT_GAP) fight.hit(body.tick);
        }
    }

    /** Last, once its drops are settled: whatever weapon and worn pieces stayed on it are there to strip. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDrops(LivingDropsEvent e) {
        for (Iterator<Body> it = BODIES.descendingIterator(); it.hasNext(); ) {
            Body b = it.next();
            if (b.dead != e.getEntity()) continue;
            if (!b.boss) b.gear = gear(b.dead);
            return;
        }
    }

    static List<ItemStack> gear(LivingEntity dead) {
        List<ItemStack> out = new ArrayList<>();
        for (EquipmentSlot slot : STRIP_ORDER) {
            ItemStack s = dead.getItemBySlot(slot);
            if (!s.isEmpty() && !s.is(Tags.Items.HIDDEN_FROM_RECIPE_VIEWERS)) out.add(s.copy());
        }
        return out;
    }

    private static void prune(long now) {
        FIGHTS.values().removeIf(f -> now-f.last>BATTLEFIELD_TICKS);
        BODIES.removeIf(b -> now - b.tick > (b.raid ? BATTLEFIELD_TICKS : BODY_TICKS));
    }

    // ---- searching ---------------------------------------------------------------------------------------------

    /** Sneak-use, empty-handed, by a body: a step of the search (and no lick, no lift). */
    @SubscribeEvent
    public void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level) || !NicheActs.real(e.getEntity())) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        if (e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || !e.getItemStack().isEmpty()) return;
        if (search(p, level, e.getPos())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /**
     * One step of holding a search over the body nearest {@code at}: the first step begins it, and the step that
     * comes {@link #searchTicks} after finishes it. Letting go for more than {@value #LET_GO} ticks starts over.
     * True while there is a body here this player may search.
     */
    public static boolean search(ServerPlayer p, ServerLevel level, BlockPos at) {
        long now = level.getGameTime();
        prune(now);
        Body b = bodyAt(p, level, Vec3.atCenterOf(at), now);
        if (b == null) {
            HOLDS.remove(p.getUUID());
            return false;
        }
        Hold h = HOLDS.get(p.getUUID());
        if (h == null || h.body() != b || now - h.last() > LET_GO) {
            if (ExileSkills.has(p, "looting.turn_out_pockets")) {
                var view = new ArrayList<ItemStack>(b.carried);
                view.addAll(b.gear);
                if (!view.isEmpty()) com.cybersicilian.exile_core.cue.Cue.showLoad(p, at, view);
            }
            if (ExileSkills.has(p, "lich.speak_with_the_dead"))
                com.cybersicilian.exile_core.cue.Cue.overheard(p, p, b.source.getLocalizedDeathMessage(b.dead));
            h = new Hold(b, now, now);
            level.playSound(null, at, SoundEvents.BUNDLE_INSERT, SoundSource.PLAYERS, 0.6F, 0.8F);
        } else {
            h = new Hold(b, h.start(), now);
        }
        if (now - h.start() < searchTicks(p)) {
            HOLDS.put(p.getUUID(), h);
            return true;
        }
        HOLDS.remove(p.getUUID());
        finish(p, level, b, at);
        return true;
    }

    /** How long a search takes this player: {@value #SEARCH_TICKS} ticks, less the bonus, halved by Quick Hands. */
    public static int searchTicks(ServerPlayer p) {
        double t = SEARCH_TICKS * (1 - Mth.clamp(ExileSkills.bonus(p, SEARCH_TIME), 0, 0.9));
        return (int) Math.round(ExileSkills.has(p, QUICK_HANDS) ? t / 2 : t);
    }

    private static @Nullable Body bodyAt(ServerPlayer p, ServerLevel level, Vec3 spot, long now) {
        for (Iterator<Body> it = BODIES.descendingIterator(); it.hasNext(); ) {
            Body b = it.next();
            if (b.dim.equals(level.dimension()) && b.at.distanceTo(spot) <= SEARCH_REACH && opensTo(p, b, now)) return b;
        }
        return null;
    }

    static boolean opensTo(ServerPlayer p, Body b, long now) {
        int lv = level(p);
        boolean battlefield = b.raid && lv >= BATTLEFIELD;
        if (now - b.tick > (battlefield ? BATTLEFIELD_TICKS : BODY_TICKS)) return false;
        if (!ourSide(p, b) && !(battlefield && b.near.contains(Characters.id(p)))) return false;
        if (b.boss) return lv >= BOSS_POCKETS && !b.searched;
        return !b.searched || lv >= STRIP && !b.gear.isEmpty();
    }

    private static boolean ourSide(Player p, Body b) {
        Team mine = p.getTeam();
        return Characters.is(p,b.killer) || b.team != null && mine != null && b.team.equals(mine.getName());
    }

    private static void finish(ServerPlayer p, ServerLevel level, Body b, BlockPos at) {
        if (b.searched) {
            BODIES.remove(b);
            give(p, List.of(b.gear.get(0)), false);
            level.playSound(null, at, SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 0.8F, 0.9F);
            return;
        }
        List<ItemStack> found = new ArrayList<>();
        if (b.boss) {
            found.addAll(b.carried);
        } else {
            var fight=FIGHTS.get(Characters.id(p));
            boolean firstAfterFight = fight!=null && fight.claim(b.tick);
            found.addAll(firstAfterFight && ExileSkills.has(p, VULTURE) ? best(level, b, p) : roll(level, b, p));
            if (SkillPassives.chance(p, POCKET_ROLLS)) found.addAll(roll(level, b, p));
            if (level(p) >= TURN_OUT) found.addAll(b.carried);
            // A hidden roll in the lining. The boots themselves still follow drop and stripping rules.
            if (b.booted && ExileSkills.has(p,"looting.boot_check")) {
                var lining=roll(level,b,p).stream().filter(s->s.isStackable() && s.getMaxStackSize()>1)
                        .findFirst().map(s->s.copyWithCount(1)).orElseGet(()->new ItemStack(net.minecraft.world.item.Items.STRING));
                found.add(lining);
                com.cybersicilian.exile_core.cue.Cue.showLoad(p,at,List.of(lining));
            }
        }
        if (b.captain && ExileSkills.has(p, KEYS_AND_NOTES)) found.add(captainsMap(level, b.at));
        b.searched = true;
        if (b.boss || level(p) < STRIP || b.gear.isEmpty()) BODIES.remove(b);
        give(p, found, ExileSkills.has(p, AMMO_BELT));
        if (!b.boss && ExileSkills.has(p, SHARE_THE_SPOILS)) shareOut(p, level, b);
        level.playSound(null, at, SoundEvents.BUNDLE_REMOVE_ONE, SoundSource.PLAYERS, 0.8F, 0.9F);
        NicheActs.credit(p, CrimeActs.LOOT_BODY, BuiltInRegistries.ENTITY_TYPE.getKey(b.dead.getType()), 0);
    }

    /** Share the Spoils: a roll of its pockets for each groupmate within reach, each to its own player. */
    private static void shareOut(ServerPlayer p, ServerLevel level, Body b) {
        for (ServerPlayer mate : level.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(SHARE_REACH),
                m -> m!=p && m.isAlive() && !m.isSpectator() && m.distanceToSqr(p)<=SHARE_REACH*SHARE_REACH
                        && (p.getTeam()!=null && m.isAlliedTo(p) || Fellows.sameParty(p,m)))) {
            give(mate, roll(level, b, mate), ExileSkills.has(mate, AMMO_BELT));
        }
    }

    /** One roll of the body's pockets table (Pickpocketing's for its kind, else its own drops). */
    static List<ItemStack> roll(ServerLevel level, Body b, ServerPlayer by) {
        return roll(level,b,by,false);
    }

    private static List<ItemStack> roll(ServerLevel level,Body b,ServerPlayer by,boolean prize) {
        var tables = level.getServer().reloadableRegistries();
        LootTable table = tables.getLootTable(Pickpocket.pocketTable(b.dead));
        if (table == LootTable.EMPTY) table = tables.getLootTable(b.dead.getLootTable());
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, b.dead)
                .withParameter(LootContextParams.ORIGIN, b.at)
                .withParameter(LootContextParams.DAMAGE_SOURCE, b.source)
                .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, b.source.getEntity())
                .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, b.source.getDirectEntity())
                .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, by)
                .withLuck(by.getLuck())
                .create(LootContextParamSets.ENTITY);
        var target=table;
        List<ItemStack> out = new ArrayList<>();
        if (prize) {
            var context=new net.minecraft.world.level.storage.loot.LootContext.Builder(params).create(java.util.Optional.empty());
            PrizeRoll.draw(by,context,()->{ target.getRandomItems(context,out::add); return null; });
        } else out.addAll(target.getRandomItems(params));
        out.removeIf(ItemStack::isEmpty);
        return out;
    }

    static List<ItemStack> best(ServerLevel level, Body b, ServerPlayer by) {
        return roll(level,b,by,true);
    }

    /** Prefer a real built camp. For worlds without one, use the pack’s hostile structure tag. */
    static ItemStack captainsMap(ServerLevel level, Vec3 at) {
        var lair=camp.apply(level,BlockPos.containing(at));
        if (lair.isPresent()) {
            var target=lair.get();
            var map=net.minecraft.world.item.MapItem.create(level,target.getX(),target.getZ(),(byte)2,true,true);
            net.minecraft.world.level.saveddata.maps.MapItemSavedData.addTargetDecoration(map,target,
                    "captain",net.minecraft.world.level.saveddata.maps.MapDecorationTypes.TARGET_X);
            map.set(net.minecraft.core.component.DataComponents.ITEM_NAME,
                    net.minecraft.network.chat.Component.translatable("filled_map.exile_core.captains_map"));
            return map;
        }
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, at)
                .create(LootContextParamSets.CHEST);
        List<ItemStack> map = level.getServer().reloadableRegistries().getLootTable(CAPTAINS_MAP).getRandomItems(params);
        return map.isEmpty() ? ItemStack.EMPTY : map.get(0);
    }

    /** Into the inventory (ammunition first into the slots holding it, with Ammo Belt), the rest dropped at the feet. */
    static void give(ServerPlayer p, List<ItemStack> items, boolean belt) {
        for (ItemStack s : items) {
            if (s.isEmpty()) continue;
            ItemStack left = s.copy();
            if (belt) AmmoSlots.topUp(p, left);
            if (!left.isEmpty() && !p.getInventory().add(left)) p.drop(left, false);
        }
    }

    // ---- housekeeping -------------------------------------------------------------------------------------------

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        HOLDS.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public void onStopped(ServerStoppedEvent e) {
        BODIES.clear();
        HOLDS.clear();
        FIGHTS.clear();
    }
}
