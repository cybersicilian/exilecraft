package com.cybersicilian.exile_legends.calendar;

import com.cybersicilian.exile_commons.town.Festivals;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.Gatherings;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownClock;
import com.cybersicilian.exile_core.calendar.CalendarEvents;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.folk.Towns;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Harvest Home, the 7th of Leaffall (docs/calendar.md), and the festival a meeting bell calls (#1181). A town that can
 * hold one ({@link Festivals#canHold}: fed, with a tavern or a feast hall) gathers at its square from the market hour
 * to nightfall ({@link Gatherings}, so {@code Occasions} remembers who came), its Community rises once, a merchant on a
 * road to it detours there ({@link #festive}, read by the merchants' next stop), and a present (Supplementaries') is a
 * gift any of its folk take gladly ({@link #giftable}). Harvest Home comes to every town that can hold it; the bell,
 * rung by day by a player in a town, calls one at most once a week ({@link Festivals#BELL_REST_DAYS}).
 */
public final class HarvestHome {
    static final String FEAST = "harvest_home";
    /** Gifts every townsperson takes at a festival, whatever they like otherwise. */
    public static final TagKey<Item> PRESENTS =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "festival/presents"));
    /** The festival's hours in the town's day: from the market hour to nightfall (DayPlan's SLEEP starts at 12500). */
    static final long FROM = 9000, UNTIL = 12500;

    private HarvestHome() {}

    static void init() {
        CalendarEvents.register(HarvestHome::dayTurned);
        NeoForge.EVENT_BUS.addListener(HarvestHome::onBell);
    }

    /** On Harvest Home, every town that can holds its festival. */
    static void dayTurned(MinecraftServer server, long day) {
        if (WorldCalendar.reckoning().feastOn(day).filter(f -> f.id().equals(FEAST)).isEmpty()) return;
        List<SettlementData.Town> towns = new java.util.ArrayList<>();
        SettlementData.get(server).towns().forEach(towns::add);
        for (SettlementData.Town town : towns) {
            if (Festivals.canHold(town.settlement, DailyTick.goods)) hold(server, town, FEAST);
        }
    }

    /** A player rings a bell by day in a town that can feast, and whose bell has rested: the town is called to one. */
    static void onBell(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || !(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = e.getPos();
        if (!level.getBlockState(pos).is(Blocks.BELL) || LocalSky.isNightAt(level, pos)) return;   // a night bell is a toll
        Optional<SettlementData.Town> town = SettlementData.get(level.getServer()).townAt(level, pos);
        if (town.isEmpty() || !Festivals.canHold(town.get().settlement, DailyTick.goods)) return;
        if (!Festivals.bellReady(town.get().lastDay.get(Festivals.LAST), Towns.day(level.getServer()))) return;
        hold(level.getServer(), town.get(), "festival");
        player.displayClientMessage(Component.translatable("exile_legends.festival.called", town.get().settlement.name), true);
    }

    /**
     * Holds a festival in {@code town}: the gathering at its square for today's hours (or tomorrow's, past nightfall),
     * the lift to Community, the day kept, and a Chronicle line of {@code kind} ({@code harvest_home}, {@code festival}).
     */
    public static void hold(MinecraftServer server, SettlementData.Town town, String kind) {
        ServerLevel level = Towns.level(server, town);
        if (level == null) return;
        long[] hours = hours(level, town);
        BlockPos at = level.hasChunkAt(town.square())
                ? level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, town.square()) : town.square();
        Gatherings.call(new Gatherings.Gathering(UUID.randomUUID(), kind, town.settlement.id, at, null, hours[0], hours[1],
                Gatherings.CROWD_ROAM, Set.of(), Set.of()));
        Festivals.lift(town.settlement);
        town.lastDay.put(Festivals.LAST, Towns.day(server));
        SettlementData.get(server).setDirty();
        Towns.chronicle(server, town, kind, Map.of("town", town.settlement.name), List.of(), false);
    }

    /** Today's festival hours as game times {@code [from, until)}: from now if the market hour has begun, tomorrow's past nightfall. */
    static long[] hours(ServerLevel level, SettlementData.Town town) {
        long dayTime = Math.floorMod(TownClock.dayTime(level, town), 24000L);
        long now = level.getGameTime();
        if (dayTime >= UNTIL) return new long[] {now + (24000L - dayTime) + FROM, now + (24000L - dayTime) + UNTIL};
        return new long[] {now + Math.max(0, FROM - dayTime), now + (UNTIL - dayTime)};
    }

    /** Whether the town with this id holds a festival today or held one yesterday: merchants on its roads detour there. */
    public static boolean festive(MinecraftServer server, UUID town) {
        return Towns.town(server, town).map(t -> Festivals.festive(t.lastDay.get(Festivals.LAST), Towns.day(server))).orElse(false);
    }

    /** Whether {@code stack} is a present and the town is festive: then any of its folk takes it as a liked gift. */
    public static boolean giftable(MinecraftServer server, SettlementData.Town town, ItemStack stack) {
        return stack.is(PRESENTS) && Festivals.festive(town.lastDay.get(Festivals.LAST), Towns.day(server));
    }
}
