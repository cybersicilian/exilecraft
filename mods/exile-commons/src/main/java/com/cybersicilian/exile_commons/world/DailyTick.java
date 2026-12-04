package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import com.cybersicilian.exile_commons.keeping.ChunkKeeping;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.town.Migration;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import com.cybersicilian.exile_commons.town.Settlement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Runs each settlement's daily step and the chunk-keeping upkeep once per in-game day. Settlements simulate
 * from their ledgers, so they need no loaded chunks; a server that was off catches up at most a week.
 */
public final class DailyTick {
    public static final int MAX_CATCH_UP_DAYS = 7;
    // Bootstrap values until the server reloads the datapack tables.
    public static CommodityRegistry goods = CommodityRegistry.defaults();
    public static Map<String, Profession> professions = Profession.defaults();
    public static int serverCap = ChunkKeeping.DEFAULT_SERVER_CAP;
    private static BiPredicate<ServerLevel, String> arrivalFlag = (level, flag) -> false;

    /** Allows a content mod to supply its own progression flags without Commons depending on it. */
    public static void setArrivalFlagPredicate(BiPredicate<ServerLevel, String> predicate) {
        arrivalFlag = java.util.Objects.requireNonNull(predicate);
    }

    private DailyTick() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 0) {
            return;
        }
        SettlementData data = SettlementData.get(server);
        for (SettlementData.Town town : data.towns()) {
            level(server, town.dimension).ifPresent(l -> spawnPending(l, data, town));
        }
        long day = server.overworld().getDayTime() / 24000L;
        if (data.lastDay() < 0) {
            data.setLastDay(day);
            return;
        }
        long days = Math.min(MAX_CATCH_UP_DAYS, day - data.lastDay());
        if (days <= 0) {
            return;
        }
        for (long i = 0; i < days; i++) {
            runDay(server, data, data.lastDay() + i + 1);
        }
        data.setLastDay(day);
    }

    public static void runDay(MinecraftServer server, SettlementData data, long day) {
        for (SettlementData.Town town : data.towns()) {
            Optional<ServerLevel> world = level(server, town.dimension);
            Settlement.DayReport report = town.settlement.step(goods, professions, UUID::randomUUID,
                    () -> world.flatMap(l -> specialistArrival(l, town)));
            world.ifPresent(l -> {
                spawnPending(l, data, town);
                report.migrant().ifPresent(id -> migrate(l, data, town, id));
                dress(l, town);
            });
            if (report.tierChanged()) {
                ExileCommons.LOG.info("{} is now a {}", town.settlement.name, report.tier());
            }
            ensureTownClaim(server, data, town, day);
        }
        upkeep(server, data);
        data.setDirty();
    }

    private static Optional<String> specialistArrival(ServerLevel level, SettlementData.Town town) {
        if (!level.hasChunkAt(town.center)) return Optional.empty();
        for (var entry : ResidentDefinitions.inArrivalOrder()) {
            String id = entry.getKey().toString();
            ResidentDefinition def = entry.getValue();
            if (town.settlement.people.stream().anyMatch(p -> id.equals(p.specialist))
                    || town.specialistReturnDay.getOrDefault(id, 0L) > town.settlement.day
                    || !arrivalCondition(level, town, def.arrival()) || !hasWorkBlock(level, town.center, def)
                    || !hasRoom(town, def)) continue;
            return Optional.of(id);
        }
        return Optional.empty();
    }

    private static boolean hasRoom(SettlementData.Town town, ResidentDefinition def) {
        if (def.room().equals("bedroom")) return true;
        var room = com.cybersicilian.exile_commons.room.RoomType.byId(def.room());
        return room != null && town.settlement.rooms.getOrDefault(room, 0) > 0;
    }

    private static boolean arrivalCondition(ServerLevel level, SettlementData.Town town, ResidentDefinition.Arrival arrival) {
        return switch (arrival.type()) {
            case "always" -> true;
            case "flag" -> arrival.flag().map(flag -> arrivalFlag.test(level, flag)).orElse(false);
            case "player_has_item", "holding" -> level.getServer().getPlayerList().getPlayers().stream().anyMatch(player ->
                    player.serverLevel() == level && town.contains(level, player.blockPosition())
                            && player.getInventory().hasAnyMatching(stack -> arrival.items().contains(
                            BuiltInRegistries.ITEM.getKey(stack.getItem()))));
            default -> false;
        };
    }

    // The current ledger stores a count of bedrooms, not their positions. Check only loaded nearby blocks.
    private static boolean hasWorkBlock(ServerLevel level, BlockPos center, ResidentDefinition def) {
        if (def.workBlock().isEmpty()) return true;
        ResourceLocation wanted = def.workBlock().get();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-8, -4, -8), center.offset(8, 4, 8))) {
            if (level.hasChunkAt(pos) && BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).equals(wanted)) {
                return true;
            }
        }
        return false;
    }

    private static void spawnPending(ServerLevel level, SettlementData data, SettlementData.Town town) {
        if (!level.hasChunkAt(town.center)) return;
        for (Townsperson person : town.settlement.people) {
            if (!person.spawnPending) continue;
            // If a save happened between entity creation and marking the ledger, do not duplicate it.
            if (level.getEntity(person.id) != null) {
                person.spawnPending = false;
                data.setDirty();
                continue;
            }
            TownspersonEntity entity = CommonsRegistries.TOWNSPERSON.get().create(level);
            if (entity == null) continue;
            if (person.specialist != null) {
                ResourceLocation id = ResourceLocation.tryParse(person.specialist);
                ResidentDefinition def = id == null ? null : ResidentDefinitions.get(id);
                if (def == null) continue;
                entity.become(id, def, town.center);
                person.profession = def.profession().orElse(null);
            } else {
                entity.setHome(town.center);
                entity.setOutfit(person.profession);
            }
            entity.setUUID(person.id);
            entity.moveTo(town.center.getX() + 0.5, town.center.getY(), town.center.getZ() + 0.5, 0, 0);
            if (level.addFreshEntity(entity)) {
                person.spawnPending = false;
                data.setDirty();
            }
        }
    }

    /** Loaded townspeople wear the trade the ledger gave them today (specialists keep their own skins). */
    private static void dress(ServerLevel level, SettlementData.Town town) {
        for (Townsperson person : town.settlement.people) {
            if (person.isSpecialist()) continue;
            if (level.getEntity(person.id) instanceof TownspersonEntity entity) entity.setOutfit(person.profession);
        }
    }

    private static void migrate(ServerLevel level, SettlementData data, SettlementData.Town from, UUID id) {
        if (!(level.getEntity(id) instanceof TownspersonEntity entity)) return;
        List<Migration.Place> places = new ArrayList<>();
        for (SettlementData.Town town : data.towns()) {
            if (town.dimension.equals(from.dimension)) places.add(place(town));
        }
        Migration.destination(place(from), places, Set.of()).flatMap(p -> data.town(p.id())).ifPresent(to -> {
            from.settlement.remove(id).ifPresent(person -> {
                to.settlement.people.add(person);
                to.settlement.freeBedrooms--;
                entity.setHome(to.center);
                data.setDirty();
            });
        });
    }

    private static Migration.Place place(SettlementData.Town town) {
        return new Migration.Place(town.settlement.id, town.center.getX(), town.center.getZ(),
                town.settlement.averageMood(), town.settlement.freeBedrooms);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof TownspersonEntity entity) || entity.isBound()
                || !(entity.level() instanceof ServerLevel level)) return;
        SettlementData data = SettlementData.get(level.getServer());
        for (SettlementData.Town town : data.towns()) {
            Optional<Townsperson> removed = town.settlement.remove(entity.getUUID());
            if (removed.isPresent()) {
                Townsperson person = removed.get();
                if (person.specialist != null) town.specialistReturnDay.put(person.specialist, town.settlement.day + 3);
                data.setDirty();
                return;
            }
        }
    }

    /** A town keeps its own ground by tier; this keeps its claim in step with its tier. */
    private static void ensureTownClaim(MinecraftServer server, SettlementData data, SettlementData.Town town, long day) {
        Settlement s = town.settlement;
        ChunkKeeping.Claim own = null;
        for (ChunkKeeping.Claim c : data.claims()) {
            if (!c.outpost && c.town.equals(s.id)) {
                own = c;
            }
        }
        int radius = s.tier.townKeepSide() == 0 ? -1 : s.tier.townKeepRadius;
        if (radius < 0) {
            if (own != null) {
                ChunkKeeping.Claim gone = own;
                level(server, data.claimDimension(gone)).ifPresent(l -> Keeping.apply(l, gone, false));
                data.removeClaim(gone);
            }
            return;
        }
        if (own == null) {
            own = new ChunkKeeping.Claim(UUID.randomUUID(), s.id, s.id, false,
                    SectionPos.blockToSectionCoord(town.center.getX()), SectionPos.blockToSectionCoord(town.center.getZ()),
                    radius, day);
            data.addClaim(own, town.dimension);
        }
        own.radius = radius;
    }

    private static void upkeep(MinecraftServer server, SettlementData data) {
        List<ChunkKeeping.Claim> claims = new ArrayList<>(data.claims());
        // Release everything first, so a claim that shrank or lapsed leaves no stray tickets; re-force the kept.
        for (ChunkKeeping.Claim c : claims) {
            level(server, data.claimDimension(c)).ifPresent(l -> Keeping.apply(l, c, false));
        }
        for (ChunkKeeping.Outcome o : ChunkKeeping.upkeep(claims, data::pay, serverCap)) {
            ChunkKeeping.Claim c = o.claim();
            boolean keep = o.status() == ChunkKeeping.Status.KEPT || o.status() == ChunkKeeping.Status.WARNED;
            level(server, data.claimDimension(c)).ifPresent(l -> Keeping.apply(l, c, keep));
            if (o.paid() > 0) {
                data.town(c.town).ifPresent(t -> t.settlement.market.addTreasury(o.paid() - o.sunk()));
            }
            if (c.outpost && o.status() != ChunkKeeping.Status.KEPT) {
                ServerPlayer payer = server.getPlayerList().getPlayer(c.payer);
                if (payer != null) {
                    com.cybersicilian.exile_core.cue.Words.letter(payer, "Outpost upkeep", "The keeper",
                            Component.translatable("message.exile_commons.outpost." + o.status().name().toLowerCase(),
                            c.chunkX, c.chunkZ, Coins.format(c.dailyFee())));
                }
            }
        }
    }

    private static java.util.Optional<ServerLevel> level(MinecraftServer server, String dimension) {
        if (dimension == null) {
            return java.util.Optional.of(server.overworld());
        }
        ResourceKey<net.minecraft.world.level.Level> key =
                ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(dimension));
        return java.util.Optional.ofNullable(server.getLevel(key));
    }
}
