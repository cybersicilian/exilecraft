package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.character.Folk;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Transport;
import com.cybersicilian.exile_core.vehicle.VehicleKind;
import com.cybersicilian.exile_core.vehicle.Vehicles;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Variant;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A carter and a horse-drawn cart standing by each coach stop ({@link Coaches}), Skyrim's carriage driver and his
 * carriage (#2330). The carter is a townsperson in a herder's kerchief ({@link TownspersonEntity}, drawn by the one
 * character engine) who belongs to no town's ledger; using him stands the stop's board up, as the signpost does. The
 * cart is AstikorCarts' supply cart ({@link VehicleKind#SUPPLY_CART} through {@link Vehicles}) hitched to a horse; with
 * no vehicle mod loaded only the carter stands. All three are the town's service, like its watch: they take no harm,
 * and nobody uses, leads, rides, loots or breaks them. Each carries its stop's signpost in its persistent data, so a
 * reload finds its own and a stop never gets two; one whose stop is gone is dropped as it loads.
 *
 * <p>Every ten seconds a few stops whose ground and entities are loaded are seen to: a missing carter or rig stands
 * up (out of any player's sight), an extra one goes, a stray carter is walked back, a broken rig is replaced.
 */
public final class CoachYard {
    /** Persistent data: the stop's signpost, packed. */
    static final String STOP = "exile_commons:coach_stop";
    /** Persistent data: which of the stop's three this is ({@link Role}). */
    static final String ROLE = "exile_commons:coach_role";
    /** The look kit's role a carter wears (a drover's kerchief). */
    static final String OUTFIT = "herder";
    private static final int CHECK_TICKS = 200;
    /** Stops seen to in one check. */
    private static final int BUDGET = 8;
    /** How far from the signpost a stop's own are looked for. */
    private static final int NEAR = 16;
    /** The carter keeps this close to the signpost, and is walked back from farther than {@link #STRAY}. */
    private static final int ROAM = 2, STRAY = 4;
    /** A rig farther than this from the signpost is broken up and stood again. */
    private static final int RIG_STRAY = 8;
    /** Nothing stands up with a player this near, so none appears in view. */
    private static final double UNSEEN = 16;
    /** Ground more than this above or below the signpost (a roof, a ditch) is no place to stand. */
    private static final int LEVEL = 3;

    enum Role { CARTER, CART, HORSE }

    /** A stop: its signpost, the level it stands in and the town it serves. */
    private record Stop(ServerLevel level, BlockPos sign, SettlementData.Town town) {}

    private record Key(ResourceKey<Level> dimension, long sign) {}

    private static int cursor;

    private CoachYard() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(CoachYard::onTick);
        NeoForge.EVENT_BUS.addListener(CoachYard::onJoin);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, CoachYard::onInteract);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, CoachYard::onInteractAt);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, CoachYard::onAttack);
    }

    // ---- what is ours

    static Optional<Role> role(Entity e) {
        String r = e.getPersistentData().getString(ROLE);
        for (Role role : Role.values()) if (role.name().toLowerCase(Locale.ROOT).equals(r)) return Optional.of(role);
        return Optional.empty();
    }

    private static long stopOf(Entity e) {
        return e.getPersistentData().contains(STOP) ? e.getPersistentData().getLong(STOP) : Transport.Link.NO_SIGN;
    }

    private static void mark(Entity e, Role role, BlockPos sign) {
        e.getPersistentData().putLong(STOP, sign.asLong());
        e.getPersistentData().putString(ROLE, role.name().toLowerCase(Locale.ROOT));
        e.setInvulnerable(true);
    }

    /** Every coach stop of every town, by level and signpost. */
    private static Map<Key, Stop> stops(MinecraftServer server) {
        SettlementData data = SettlementData.get(server);
        Map<String, ServerLevel> levels = new HashMap<>();
        Map<Key, Stop> out = new LinkedHashMap<>();
        for (Transport.Link l : data.links()) {
            add(out, levels, server, data, l.a, l.signA);
            add(out, levels, server, data, l.b, l.signB);
        }
        return out;
    }

    private static void add(Map<Key, Stop> out, Map<String, ServerLevel> levels, MinecraftServer server,
                            SettlementData data, UUID town, long sign) {
        if (sign == Transport.Link.NO_SIGN) return;
        data.town(town).ifPresent(t -> {
            ServerLevel level = levels.computeIfAbsent(t.dimension, d -> {
                ResourceLocation id = ResourceLocation.tryParse(d);
                return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
            });
            if (level != null) out.putIfAbsent(new Key(level.dimension(), sign), new Stop(level, BlockPos.of(sign), t));
        });
    }

    // ---- seeing to the stops

    private static void onTick(ServerTickEvent.Post e) {
        if (e.getServer().getTickCount() % CHECK_TICKS != 0) return;
        List<Stop> all = new ArrayList<>(stops(e.getServer()).values());
        int seen = 0;
        for (int i = 0; i < all.size() && seen < BUDGET; i++) {
            Stop s = all.get(Math.floorMod(cursor + i, all.size()));
            if (!loaded(s.level(), s.sign())) continue;
            tend(s);
            seen++;
        }
        cursor = all.isEmpty() ? 0 : Math.floorMod(cursor + BUDGET, all.size());
    }

    /** Ticking, with the entities of every chunk a stop's own could be in loaded (else we'd stand a second set). */
    private static boolean loaded(ServerLevel level, BlockPos sign) {
        if (!level.isPositionEntityTicking(sign)) return false;
        for (int cx = (sign.getX() - NEAR) >> 4; cx <= (sign.getX() + NEAR) >> 4; cx++) {
            for (int cz = (sign.getZ() - NEAR) >> 4; cz <= (sign.getZ() + NEAR) >> 4; cz++) {
                if (!level.areEntitiesLoaded(ChunkPos.asLong(cx, cz))) return false;
            }
        }
        return true;
    }

    private static void tend(Stop s) {
        long at = s.sign().asLong();
        Map<Role, List<Entity>> own = new EnumMap<>(Role.class);
        for (Entity e : s.level().getEntities((Entity) null, new AABB(s.sign()).inflate(NEAR), x -> stopOf(x) == at)) {
            role(e).ifPresent(r -> own.computeIfAbsent(r, k -> new ArrayList<>()).add(e));
        }
        boolean unseen = s.level().getNearestPlayer(s.sign().getX() + 0.5, s.sign().getY(), s.sign().getZ() + 0.5,
                UNSEEN, false) == null;
        tendCarter(s, own.getOrDefault(Role.CARTER, List.of()), unseen);
        tendRig(s, own.getOrDefault(Role.CART, List.of()), own.getOrDefault(Role.HORSE, List.of()), unseen);
    }

    private static void tendCarter(Stop s, List<Entity> carters, boolean unseen) {
        TownspersonEntity keep = null;
        for (Entity e : carters) {
            if (keep == null && e.isAlive() && e instanceof TownspersonEntity t) keep = t;
            else e.discard();
        }
        if (keep != null) {
            if (keep.distanceToSqr(s.sign().getCenter()) > STRAY * STRAY) {
                Vec3 back = ground(s.level(), s.sign(), s.sign().getX() + 0.5 + ROAM, s.sign().getZ() + 0.5)
                        .orElse(s.sign().getBottomCenter());
                keep.teleportTo(back.x, back.y, back.z);
            }
            keep.restrictTo(s.sign(), ROAM);
        } else if (unseen) {
            standCarter(s);
        }
    }

    private static void tendRig(Stop s, List<Entity> carts, List<Entity> horses, boolean unseen) {
        Entity cart = carts.stream().filter(Entity::isAlive).findFirst().orElse(null);
        Entity horse = horses.stream().filter(Entity::isAlive).findFirst().orElse(null);
        double far = RIG_STRAY * RIG_STRAY;
        boolean whole = cart != null && horse != null && cart.distanceToSqr(s.sign().getCenter()) <= far
                && horse.distanceToSqr(s.sign().getCenter()) <= far
                && (Vehicles.drawing(horse).filter(v -> v == cart).isPresent() || Vehicles.hitch(cart, horse));
        for (Entity e : carts) if (!whole || e != cart) e.discard();
        for (Entity e : horses) if (!whole || e != horse) e.discard();
        if (!whole && unseen && Vehicles.available()) standRig(s);
    }

    // ---- standing them up

    private static void standCarter(Stop s) {
        TownspersonEntity c = CommonsRegistries.TOWNSPERSON.get().create(s.level());
        if (c == null) return;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            Optional<Vec3> at = ground(s.level(), s.sign(), s.sign().getX() + 0.5 + d.getStepX() * ROAM,
                    s.sign().getZ() + 0.5 + d.getStepZ() * ROAM);
            if (at.isEmpty()) continue;
            c.moveTo(at.get().x, at.get().y, at.get().z, d.getOpposite().toYRot(), 0); // facing the signpost
            if (!s.level().noCollision(c)) continue;
            c.setOutfit(OUTFIT);
            c.setVillage(s.town().village);
            c.setSpecies(Folk.next(TownFolk.mix(s.level().getServer(), s.town()), Map.of())); // the town's own kind
            c.setCustomName(Component.translatableWithFallback("exile_commons.coach.carter", "Carter"));
            mark(c, Role.CARTER, s.sign());
            c.restrictTo(s.sign(), ROAM);
            s.level().addFreshEntity(c);
            return;
        }
    }

    /** A supply cart and the horse hitched to it, beside the signpost, out from town where the ground allows. */
    private static void standRig(Stop s) {
        ServerLevel level = s.level();
        BlockPos sign = s.sign();
        double out = Math.atan2(sign.getZ() - s.town().center.getZ(), sign.getX() - s.town().center.getX());
        for (int turn : new int[] {0, 1, -1, 2, -2, 3, -3, 4}) {
            double a = out + turn * Math.PI / 4, dx = Math.cos(a), dz = Math.sin(a), fx = -dz, fz = dx;
            double cx = sign.getX() + 0.5 + dx * 3, cz = sign.getZ() + 0.5 + dz * 3;
            Optional<Vec3> cartAt = ground(level, sign, cx, cz);
            Optional<Vec3> horseAt = ground(level, sign, cx + fx * 3, cz + fz * 3);
            if (cartAt.isEmpty() || horseAt.isEmpty()) continue;
            float yaw = (float) Math.toDegrees(Math.atan2(-fx, fz)); // horse and cart face along f, cart behind
            Horse horse = EntityType.HORSE.create(level);
            if (horse == null) return;
            horse.moveTo(horseAt.get().x, horseAt.get().y, horseAt.get().z, yaw, 0);
            if (!level.noCollision(horse)) continue;
            Optional<Entity> cart = Vehicles.park(level, VehicleKind.SUPPLY_CART, TownVehicles.wood(level, BlockPos.containing(cartAt.get())), cartAt.get(), yaw);
            if (cart.isEmpty()) continue;
            horse.setVariant(Util.getRandom(Variant.values(), level.getRandom()));
            horse.setYHeadRot(yaw);
            horse.setYBodyRot(yaw);
            horse.setPersistenceRequired();
            horse.setNoAi(true); // stands in the traces; no wandering off, no shying
            mark(horse, Role.HORSE, sign);
            mark(cart.get(), Role.CART, sign);
            level.addFreshEntity(horse);
            if (!Vehicles.hitch(cart.get(), horse)) {
                cart.get().discard();
                horse.discard();
            }
            return;
        }
    }

    /** Where to stand at (x, z): open, dry, solid ground near the signpost's own level, in a loaded chunk. */
    private static Optional<Vec3> ground(ServerLevel level, BlockPos sign, double x, double z) {
        BlockPos column = BlockPos.containing(x, sign.getY(), z);
        if (!level.hasChunkAt(column)) return Optional.empty();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
        BlockPos below = new BlockPos(column.getX(), y - 1, column.getZ());
        if (Math.abs(y - sign.getY()) > LEVEL || !level.getFluidState(below).isEmpty()
                || !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) return Optional.empty();
        return Optional.of(new Vec3(column.getX() + 0.5, y, column.getZ() + 0.5));
    }

    // ---- the town's service: used for the board, never taken

    /** Using the carter stands the board up; nothing else of the stop's answers a hand (no riding, leading, loot). */
    private static void onInteract(PlayerInteractEvent.EntityInteract e) {
        Optional<Role> role = role(e.getTarget());
        if (role.isEmpty()) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (role.get() == Role.CARTER && e.getHand() == InteractionHand.MAIN_HAND && e.getEntity() instanceof ServerPlayer p
                && e.getTarget().level() instanceof ServerLevel level) {
            Coaches.offer(p, level, BlockPos.of(stopOf(e.getTarget())));
        }
    }

    private static void onInteractAt(PlayerInteractEvent.EntityInteractSpecific e) {
        if (role(e.getTarget()).isEmpty()) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static void onAttack(AttackEntityEvent e) {
        if (role(e.getTarget()).isPresent()) e.setCanceled(true);
    }

    /** One of a stop's own loaded again: gone with its stop, else kept to it (a mob's restriction isn't saved). */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (!e.loadedFromDisk() || !(e.getLevel() instanceof ServerLevel level)) return;
        Optional<Role> role = role(e.getEntity());
        if (role.isEmpty()) return;
        long sign = stopOf(e.getEntity());
        if (!stops(level.getServer()).containsKey(new Key(level.dimension(), sign))) {
            e.setCanceled(true); // its stop is gone: so is it
        } else if (e.getEntity() instanceof TownspersonEntity carter) {
            carter.restrictTo(BlockPos.of(sign), ROAM);
        }
    }
}
