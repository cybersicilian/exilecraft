package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.crime.RoadRules;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.town.Route;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_commons.world.Caravans;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityItems;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Highway Robbery's Road Agent branch and unlocks, on the roads themselves (#1501,
 * docs/progression/skills-niche-6.md § Highway Robbery). {@link HoldUp} is the hold-up; this is the rest of the trade.
 * <ul>
 *   <li><b>Lie in Wait</b> (15): crouched, you hear each laden peddler or carter within {@link #HEAR} blocks: cart
 *       chains from where it is on its road, whether or not a walker stands for it yet.</li>
 *   <li><b>Scatter the Load</b> (25): a shot that lands within {@link #SPOOK} blocks of a laden peddler, and not in
 *       it, sends a peddler running and spills up to one stack per good, once per trip. It is a theft, as a hold-up is.</li>
 *   <li><b>Toll Collector</b> (40): sneak-use a sign beside a town road with a weapon drawn and it is your toll sign
 *       (one a character). A laden peddler that passes it leaves one piece in twenty of each good there, in kind;
 *       using the sign empty-handed takes what it holds and trains the skill. Nobody was held at weapon-point, so
 *       nothing is reported.</li>
 *   <li><b>Over the Hedge</b> (65): after a hold-up someone saw, get {@link #HEDGE} blocks off that peddler's road
 *       before the witnesses reach the law and they cannot say which way you went: their reports of it are dropped.</li>
 *   <li><b>Legend of the Road</b> (90): masked, no peddler refuses you whatever its escort, and the Chronicle names
 *       the road's masked thief. The roads near that hold-up are then feared ({@link RoadRules#feared}): whoever
 *       is put on the road there walks with twice the company, and a lone peddler with one rider
 *       ({@link #escorted}).</li>
 *   <li><b>Size Them Up</b> (level 20): sneak-use a peddler to see its load, and a sword for each one who rides with
 *       it.</li>
 *   <li><b>Roadblock</b> (level 45): a log set down in a laden peddler's way, within {@link #BLOCK} blocks ahead of
 *       it, halts it there for {@link #HALT_TICKS}.</li>
 *   <li><b>Masked</b> (level 70) and <b>Gentleman Thief</b> (level 99) are read in {@link HoldUp#deliver}.</li>
 * </ul>
 * Cost: one look every five seconds over the (short) list of travelers, and only for players who crouch with Lie in
 * Wait, keep a toll sign or have a hold-up's trail still warm; nothing a tick.
 */
final class RoadAgent {
    static final String LIE_IN_WAIT = "highway_robbery.lie_in_wait", SPOOK_THE_HORSES = "highway_robbery.spook_the_horses",
            TOLL_COLLECTOR = "highway_robbery.toll_collector", OVER_THE_HEDGE = "highway_robbery.over_the_hedge",
            LEGEND_OF_THE_ROAD = "highway_robbery.legend_of_the_road";
    /** The skill's bonus: more of the cargo handed over (skills/highway_robbery.json). */
    static final String CARGO = "highway_robbery.cargo_handed_over";
    static final int SIZE_THEM_UP = 20, ROADBLOCK = 45, MASKED = 70, GENTLEMAN_THIEF = 99;
    /** A cloth over the face: the bandana, worn on the head, the face or as an accessory. */
    static final TagKey<Item> MASKS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("exile_core", "highwayman_masks"));
    static final double HEAR = 64, SPOOK = 5, HEDGE = 24, BLOCK = 12, SIGN_ROAD = 8, SIGN_REACH = 12;
    /** How long a roadblock holds a peddler (half a minute), and how long a hold-up's trail stays warm. */
    static final long HALT_TICKS = 600, TRAIL_TICKS = 1200;
    private static final int EVERY = 100;
    /** In a character's memo: where their toll sign stands, in which world, and the goods it holds. */
    private static final String SIGN = "exile_legends:toll_sign", SIGN_DIM = "exile_legends:toll_sign_dim",
            UNTIL = "exile_legends:toll_sign_until", TILL = "exile_legends:toll_sign_till";

    /** A hold-up someone saw: the peddler's road, the crime, and when. */
    private record Trail(Traveler road, UUID character, Set<UUID> reports, long at) {}
    private static final Map<ServerPlayer,List<Trail>> TRAILS = new java.util.WeakHashMap<>();

    private RoadAgent() {}

    static void init() {
        com.cybersicilian.exile_commons.world.RoadWorks.feared = (level, route) -> {
            if (RoadsData.get(level.getServer()).memory.feared.isEmpty()) return false;
            for (int i = 0; i < route.size(); i++) {
                if (feared(level, route.x(i), route.z(i))) return true;
            }
            return false;
        };
        NeoForge.EVENT_BUS.addListener(RoadAgent::onTick);
        NeoForge.EVENT_BUS.addListener(RoadAgent::onImpact);
        NeoForge.EVENT_BUS.addListener(PackTrain::flight);
        NeoForge.EVENT_BUS.addListener(RoadAgent::onUseBlock);
        NeoForge.EVENT_BUS.addListener(RoadAgent::onPlace);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> TRAILS.clear());
        com.cybersicilian.exile_core.skills.FieldSociety.roadWalker = m -> {
            if (!(m instanceof TravelerEntity walker) || !(m.level() instanceof ServerLevel l)) return false;
            return RoadsManager.find(l.getServer(),walker).filter(t -> !t.isStay() && t.status == Traveler.Status.ON_ROAD
                    && t.people <= 1 && RoadsManager.followers(t.id) == 0 && t.escorts().isEmpty()).isPresent();
        };
    }

    static int level(ServerPlayer p) {
        return Skill.byId("highway_robbery").map(s -> ExileSkills.level(p, s)).orElse(0);
    }

    /** Whether {@code p}'s face is covered: a mask on the head, over the face, or worn as an accessory. */
    static boolean masked(ServerPlayer p) {
        return com.cybersicilian.exile_core.skills.FieldSociety.roadMask(p)
                || NicheActs.wears(p, MASKS) || Vanity.worn(p, VanityItems.Place.FACE).is(MASKS)
                || Vanity.worn(p, VanityItems.Place.HEAD).is(MASKS);
    }

    /** How much of {@code units} of a good a peddler hands {@code p}: half, and the skill's bonus more of that. */
    static int share(ServerPlayer p, int units) {
        double share = 0.5 * (1 + Math.max(0, ExileSkills.bonus(p, CARGO)));
        return Math.max(0, Math.min(units, (int) Math.ceil(units * share)));
    }

    // ---- Legend of the Road: the feared road ------------------------------------------------------------------------

    private static long day(ServerLevel level) {
        return level.getGameTime() / 24000L;
    }

    /** The masked Legend was named for a hold-up at {@code at}: the roads round it are feared from today. */
    static void named(ServerLevel level, BlockPos at) {
        long today = day(level);
        var data = RoadsData.get(level.getServer());
        data.memory.feared.removeIf(n -> today - n.day() >= RoadRules.FEARED_DAYS);
        data.memory.feared.add(new RoadMemory.Named(level.dimension().location().toString(),at.getX()+.5,at.getZ()+.5,today));
        data.setDirty();
    }

    /** Whether the road at (x, z) is feared: the Legend was named near it within the week. */
    static boolean feared(ServerLevel level, double x, double z) {
        var named = RoadsData.get(level.getServer()).memory.feared;
        if (named.isEmpty()) return false;
        String dim = level.dimension().location().toString();
        long today = day(level);
        for (var n : named) {
            if (n.dimension().equals(dim) && RoadRules.feared(n.day(), today, Math.hypot(x - n.x(), z - n.z()))) return true;
        }
        return false;
    }

    /** How many walk with a traveller put on the road at (x, z), who would have had {@code others} with them. */
    static int escorted(ServerLevel level, double x, double z, int others) {
        return RoadRules.escorted(others, feared(level, x, z));
    }

    // ---- Size Them Up ------------------------------------------------------------------------------------------------

    /** Sneak-using a peddler at Highway Robbery 20 shows what it carries and who rides with it. True when shown. */
    static boolean sizeUp(ServerLevel level, TravelerEntity e, Traveler t, ServerPlayer p) {
        if (!p.isSecondaryUseActive() || level(p) < SIZE_THEM_UP) return false;
        List<ItemStack> load = new ArrayList<>();
        for (Map.Entry<String, Integer> c : t.cargo.entrySet()) {
            RoadGoods.INSTANCE.item(c.getKey()).ifPresent(item -> load.add(new ItemStack(item, Math.min(64, c.getValue()))));
        }
        int escort = RoadsManager.followers(t.id) + t.escorts().size();
        if (escort > 0) load.add(new ItemStack(Items.IRON_SWORD, Math.min(64, escort)));
        if (load.isEmpty()) {
            Cue.no(p, e, Why.EMPTY);
            return true;
        }
        Cue.showLoad(p, e.blockPosition().above(2), load);
        return true;
    }

    // ---- Over the Hedge ----------------------------------------------------------------------------------------------

    static Set<UUID> pending(ServerPlayer p) {
        Set<UUID> ids = new HashSet<>();
        if (ExileSkills.has(p,OVER_THE_HEDGE))
            for (var report : Law.pendingAgainst(p.serverLevel(),Characters.id(p))) ids.add(report.id());
        return ids;
    }

    /** A witness can be carrying a different theft of identical value. Remember only new reports. */
    static void robbed(ServerPlayer p, Traveler t, Set<UUID> prior) {
        Set<UUID> added = pending(p);
        added.removeAll(prior);
        if (!added.isEmpty()) TRAILS.computeIfAbsent(p,key -> new ArrayList<>()).add(
                new Trail(t,Characters.id(p),Set.copyOf(added),p.serverLevel().getGameTime()));
    }

    /** How far (x, z) lies from {@code t}'s road. */
    static double offRoad(Traveler t, double x, double z) {
        double[] on = Traveler.at(t.route, t.fromX, t.fromZ, t.toX, t.toZ, t.fractionAt(x, z));
        return Math.hypot(x - on[0], z - on[1]);
    }

    private static boolean cold(ServerPlayer p, Trail trail) {
        if (!Characters.is(p,trail.character()) || !ExileSkills.has(p,OVER_THE_HEDGE)
                || p.serverLevel().getGameTime() - trail.at() > TRAIL_TICKS
                || !trail.road().dimension.equals(p.level().dimension().location().toString())) return true;
        if (offRoad(trail.road(),p.getX(),p.getZ()) <= HEDGE) return false;
        if (Law.loseTrail(p.serverLevel(),trail.character(),trail.reports()) > 0)
            p.playNotifySound(SoundEvents.AZALEA_LEAVES_STEP,SoundSource.PLAYERS,.8F,.8F);
        return true;
    }

    // ---- The five-second look ----------------------------------------------------------------------------------------

    private static void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % EVERY != 37) return;
        List<ServerPlayer> waiting = new ArrayList<>(), keeping = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!NicheActs.real(p) || p.isSpectator()) continue;
            List<Trail> trails = TRAILS.get(p);
            if (trails != null) {
                trails.removeIf(t -> cold(p,t));
                if (trails.isEmpty()) TRAILS.remove(p);
            }
            if (p.isCrouching() && ExileSkills.has(p,LIE_IN_WAIT) && byRoad(p.serverLevel(),p.blockPosition()))
                waiting.add(p);
            if (NicheActs.memo(p).contains(SIGN) && ExileSkills.has(p, TOLL_COLLECTOR)) keeping.add(p);
        }
        if (server.getTickCount() % 24000 == 37) {
            var history = RoadsData.get(server);
            if (history.memory.prune(day(server.overworld()),RoadsManager.now(server),history.travelers)) history.setDirty();
        }
        if (waiting.isEmpty() && keeping.isEmpty()) return;
        RoadsData data = RoadsData.get(server);
        double now = RoadsManager.now(server);
        for (Traveler t : List.copyOf(data.travelers)) {
            if (t.status != Traveler.Status.ON_ROAD || t.role != Traveler.Role.PEDDLER || t.cargoUnits() <= 0 || t.isStay()) continue;
            double x = t.x(now), z = t.z(now);
            for (ServerPlayer p : waiting) heard(p, t, x, z);
            for (ServerPlayer p : keeping) if (tolled(p, t, x, z)) data.setDirty();
        }
    }

    /** Lie in Wait: cart chains from where the peddler is, heard by {@code p} alone. */
    private static void heard(ServerPlayer p, Traveler t, double x, double z) {
        if (!t.dimension.equals(p.level().dimension().location().toString())) return;
        double dx = x - p.getX(), dz = z - p.getZ(), d = Math.hypot(dx, dz);
        if (d > HEAR || d < 6) return;
        // Played a few blocks off toward it, so it is heard from the right side and fainter the farther it is.
        double near = Math.min(d, 12);
        float volume = (float) (1.0 - 0.7 * d / HEAR);
        p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.CHAIN_STEP),
                SoundSource.NEUTRAL, p.getX() + dx / d * near, p.getEyeY(), p.getZ() + dz / d * near, volume, 0.7F,
                p.getRandom().nextLong()));
    }

    // ---- Toll Collector ----------------------------------------------------------------------------------------------

    /** Where {@code p}'s toll sign stands in the world they are in, if they keep one there. */
    static Optional<BlockPos> sign(ServerPlayer p) {
        CompoundTag memo = NicheActs.memo(p);
        if (!memo.contains(SIGN) || !memo.getString(SIGN_DIM).equals(p.level().dimension().location().toString())) return Optional.empty();
        return Optional.of(BlockPos.of(memo.getLong(SIGN)));
    }

    /** True when a town road runs within {@link #SIGN_ROAD} blocks of {@code pos}. */
    static boolean byRoad(ServerLevel level, BlockPos pos) {
        SettlementData towns = SettlementData.get(level.getServer());
        String dim = level.dimension().location().toString();
        for (Transport.Link link : towns.links()) {
            Optional<SettlementData.Town> a = towns.town(link.a), b = towns.town(link.b);
            if (a.isEmpty() || b.isEmpty() || !a.get().dimension.equals(dim)) continue;
            Route road = link.route != null ? link.route : Route.straight(a.get().center.getX(), a.get().center.getZ(),
                    b.get().center.getX(), b.get().center.getZ());
            double[] on = road.at(road.fractionAt(pos.getX() + 0.5, pos.getZ() + 0.5));
            if (Math.hypot(pos.getX() + 0.5 - on[0], pos.getZ() + 0.5 - on[1]) <= SIGN_ROAD) return true;
        }
        return false;
    }

    /** Sets {@code pos} as {@code p}'s toll sign; false when no road passes it. */
    static boolean post(ServerLevel level, ServerPlayer p, BlockPos pos) {
        if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(BlockTags.ALL_SIGNS)
                || !level.mayInteract(p,pos) || !byRoad(level, pos)) return false;
        CompoundTag memo = NicheActs.memo(p);
        memo.putLong(SIGN, pos.asLong());
        memo.putLong(UNTIL,level.getGameTime()+24000L);
        memo.putString(SIGN_DIM, level.dimension().location().toString());
        return true;
    }

    /**
     * A laden peddler at (x, z) passes {@code p}'s toll sign: one piece in twenty of each good, at least one piece in
     * all, is left at it, once a peddler a sign. True when it paid.
     */
    static boolean tolled(ServerPlayer p, Traveler t, double x, double z) {
        Optional<BlockPos> sign = sign(p);
        if (sign.isEmpty() || !t.dimension.equals(p.level().dimension().location().toString())) return false;
        BlockPos at = sign.get();
        if (Math.hypot(x - at.getX() - 0.5, z - at.getZ() - 0.5) > SIGN_REACH) return false;
        ServerLevel level = p.serverLevel();
        CompoundTag memo = NicheActs.memo(p);
        if (memo.getLong(UNTIL) <= level.getGameTime() || !level.hasChunkAt(at)
                || !level.getBlockState(at).is(BlockTags.ALL_SIGNS)) return false;
        var data = RoadsData.get(level.getServer());
        if (data.memory.paid(t.id,at.asLong())) return false;
        CompoundTag till = memo.getCompound(TILL);
        int pieces = 0;
        String most = null;
        for (Map.Entry<String, Integer> c : List.copyOf(t.cargo.entrySet())) {
            if (RoadGoods.INSTANCE.item(c.getKey()).isEmpty()) continue;
            if (most == null || c.getValue() > t.cargo.getOrDefault(most, 0)) most = c.getKey();
            int took = t.take(c.getKey(), c.getValue() / 20);
            if (took <= 0) continue;
            till.putInt(c.getKey(), till.getInt(c.getKey()) + took);
            pieces += took;
        }
        if (pieces == 0 && most != null) {   // a small load still leaves one piece
            pieces = t.take(most, 1);
            if (pieces > 0) till.putInt(most, till.getInt(most) + pieces);
        }
        if (pieces == 0) return false;
        data.memory.pay(t,at.asLong(),RoadsManager.now(level.getServer()));
        data.setDirty();
        memo.put(TILL, till);
        if (t.caravan != null) Caravans.lost(t.caravan, pieces);
        if (level.isLoaded(at)) level.playSound(null, at, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.7F, 1.4F);
        return true;
    }

    /** Takes what {@code p}'s toll sign holds; returns the pieces taken. Trains the skill as a hold-up's goods do. */
    static int collect(ServerLevel level, ServerPlayer p, BlockPos at) {
        CompoundTag memo = NicheActs.memo(p);
        CompoundTag till = memo.getCompound(TILL);
        int pieces = 0;
        for (String good : List.copyOf(till.getAllKeys())) {
            int n = till.getInt(good);
            Optional<Item> item = RoadGoods.INSTANCE.item(good);
            if (n <= 0 || item.isEmpty()) continue;
            int limit = Math.max(1,item.get().getDefaultInstance().getMaxStackSize());
            for (int left = n; left > 0; left -= limit) {
                ItemStack stack = new ItemStack(item.get(),Math.min(limit,left));
                p.getInventory().add(stack);
                if (!stack.isEmpty()) p.drop(stack,false);
            }
            pieces += n;
            till.remove(good);
        }
        if (till.isEmpty()) memo.remove(TILL);
        if (pieces == 0) {
            Cue.no(p, at, Why.EMPTY);
            return 0;
        }
        Cue.took(level, at);
        NicheActs.credit(p, HoldUp.ROB, null, Math.min(8, Math.max(1, pieces / 4)));
        return pieces;
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)
                || !(e.getLevel() instanceof ServerLevel level) || !ExileSkills.has(p, TOLL_COLLECTOR)) return;
        BlockPos pos = e.getPos();
        if (!level.getBlockState(pos).is(BlockTags.ALL_SIGNS)) return;
        boolean mine = sign(p).filter(pos::equals).isPresent();
        if (p.isSecondaryUseActive() && HoldUp.armed(p)) {
            if (post(level, p, pos)) Cue.done(level, pos);
            else Cue.no(p, pos, Why.PLACE);
        } else if (mine && p.getMainHandItem().isEmpty()) {
            collect(level, p, pos);
        } else {
            return;
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    // ---- Scatter the Load

    private static void onImpact(ProjectileImpactEvent e) {
        Projectile shot = e.getProjectile();
        if (!(shot.level() instanceof ServerLevel level) || !(shot.getOwner() instanceof ServerPlayer p)
                || !NicheActs.real(p) || PackTrain.pass(shot,shot.position(),e.getRayTraceResult().getLocation())
                || !com.cybersicilian.exile_core.skills.FieldShots.takeWarningShot(p,shot)
                || e.getRayTraceResult().getType() != HitResult.Type.BLOCK || !ExileSkills.has(p,SPOOK_THE_HORSES)) return;
        Vec3 at = e.getRayTraceResult().getLocation();
        var walkers = level.getEntitiesOfClass(TravelerEntity.class,new AABB(at,at).inflate(SPOOK),
                w -> w.isAlive() && w.role() == Traveler.Role.PEDDLER && w.distanceToSqr(at) <= SPOOK * SPOOK);
        walkers.sort(java.util.Comparator.comparingDouble(w -> w.distanceToSqr(at)));
        for (var walker : walkers) if (spook(level,walker,p) > 0) return;
    }

    /** Debit only goods that made it into the world. Keep the existing per-good limit and legal stack sizes. */
    static int spill(LivingEntity walker, Traveler trip, String good, int request, boolean scatter) {
        var item = RoadGoods.INSTANCE.item(good).orElse(null);
        if (item == null || item == Items.AIR) return 0;
        int units = Math.min(Math.min(request,trip.cargo.getOrDefault(good,0)),RoadsManager.MAX_DROP);
        int limit = item.getDefaultInstance().getMaxStackSize();
        int dropped = 0;
        while (units > 0 && limit > 0) {
            int count = Math.min(units,limit);
            var drop = new net.minecraft.world.entity.item.ItemEntity(walker.level(),walker.getX(),walker.getY(),walker.getZ(),
                    new ItemStack(item,count));
            drop.setDefaultPickUpDelay();
            if (scatter) drop.setDeltaMovement((walker.getRandom().nextDouble()-.5)*.5,.3,(walker.getRandom().nextDouble()-.5)*.5);
            if (!walker.level().addFreshEntity(drop)) break;
            dropped += trip.take(good,count);
            if (scatter) break;
            units -= count;
        }
        return dropped;
    }

    /**
     * A shot lands by {@code walker}: it bolts and spills a quarter of each good, at most a stack, once. The spill is a theft from the
     * town it set out from, seen by whoever sees the one who shot. Returns the pieces spilled.
     */
    static int spook(ServerLevel level, TravelerEntity walker, ServerPlayer p) {
        Optional<Traveler> found = RoadsManager.find(level.getServer(), walker);
        var data = RoadsData.get(level.getServer());
        if (found.isEmpty()) return 0;
        Traveler t = found.get();
        if (t.role != Traveler.Role.PEDDLER || t.isStay() || t.status != Traveler.Status.ON_ROAD
                || t.cargoUnits() <= 0 || data.memory.scattered(t.id)) return 0;
        int pieces = 0;
        long worth = 0;
        var train = t.caravan == null ? List.<PackTrain>of() : PackTrain.crew(walker);
        int next = 0;
        for (Map.Entry<String, Integer> c : List.copyOf(t.cargo.entrySet())) {
            var source = train.isEmpty() ? walker : train.get(next++ % train.size());
            int took = spill(source,t,c.getKey(),1 + (c.getValue()-1)/4,true);
            if (took <= 0) continue;
            pieces += took;
            worth += DailyTick.goods.get(c.getKey()).map(Commodity::baseValue).orElse(1L) * took;
        }
        if (pieces == 0) return 0;
        train.forEach(PackTrain::scatter);
        data.memory.scatter(t,RoadsManager.now(level.getServer()));
        if (t.caravan != null) Caravans.lost(t.caravan,pieces);
        data.setDirty();
        Vec3 away = walker.position().subtract(p.position()).normalize().scale(10);
        walker.getNavigation().moveTo(walker.getX() + away.x, walker.getY(), walker.getZ() + away.z, 0.9);
        level.playSound(null, walker.blockPosition(), SoundEvents.HORSE_ANGRY, SoundSource.NEUTRAL, 1F, 1F);
        NicheActs.credit(p, HoldUp.ROB, null, Math.min(8, Math.max(1, pieces / 4)));
        if (com.cybersicilian.exile_core.skills.FieldSociety.roadMask(p)) return pieces;
        List<UUID> seenBy = new ArrayList<>();
        for (LivingEntity w : ExileServices.sight().witnesses(level, p, HoldUp.WITNESS_RADIUS)) if (!(w instanceof Player)) seenBy.add(w.getUUID());
        ExileServices.crimes().report(level, p.blockPosition(),
                Crime.of(CrimeKind.THEFT, Characters.id(p), t.from, Math.max(1, worth)), seenBy);
        return pieces;
    }

    // ---- Roadblock ---------------------------------------------------------------------------------------------------

    private static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !(e.getLevel() instanceof ServerLevel level)
                || !e.getPlacedBlock().is(BlockTags.LOGS) || level(p) < ROADBLOCK) return;
        blocked(level, e.getPos());
    }

    /** A log was set at {@code pos}: each laden peddler it lies ahead of, within {@link #BLOCK} blocks, halts. */
    static int blocked(ServerLevel level, BlockPos pos) {
        int halted = 0;
        for (TravelerEntity walker : level.getEntitiesOfClass(TravelerEntity.class, new AABB(pos).inflate(BLOCK),
                w -> w.isAlive() && w.role() == Traveler.Role.PEDDLER && w.travelerId().isPresent())) {
            double[] ahead = walker.ahead(BLOCK);
            double ax = ahead[0] - walker.getX(), az = ahead[1] - walker.getZ();
            double bx = pos.getX() + 0.5 - walker.getX(), bz = pos.getZ() + 0.5 - walker.getZ();
            double along = Math.hypot(ax, az);
            if (along < 0.01) continue;
            double forward = (ax * bx + az * bz) / along, aside = Math.abs(ax * bz - az * bx) / along;
            if (forward <= 0 || forward > BLOCK || aside > 2.5) continue;   // not in its way
            walker.halt(level.getGameTime() + HALT_TICKS);
            Cue.say(walker, net.minecraft.network.chat.Component.translatable("message.exile_legends.peddler.roadblock"));
            halted++;
        }
        return halted;
    }
}
