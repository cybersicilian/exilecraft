package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.crime.LawEnds;
import com.cybersicilian.exile.rules.crime.Standing;
import com.cybersicilian.exile_commons.law.Courts;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.law.watch.Watch;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomsAt;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.Comparator;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The Adherents' powers past confession (#3335; legends/core_factions/adherents.json):
 * <ul>
 *   <li><b>{@link #SANCTUARY}</b> (Almoner): inside a chapel, prayer hall or shrine room of a town (any room type that
 *   {@link RoomType#is} a {@link RoomType#SHRINE}), the town's watch leaves the character be: it looks away while they
 *   stand there and a little after ({@link Watch#lookAway}, the Back Room's mechanism), so no arrest there. The heat
 *   stays; stepping out ends it.</li>
 *   <li><b>{@link #ABSOLVE}</b> (Confessor): the tithe paid at a cleric wins a pardon for another character wanted in
 *   that town, standing by ({@link AdherentConfession}).</li>
 *   <li><b>{@link #LENS_KEEPER}</b> (Keeper of the Lens): a pardon they win reaches every town under the same courts,
 *   the realm's ({@link #reach}); and inside Grand Aester ({@link #GRAND_AESTER}) the whole city is sanctuary to them:
 *   the gate never turns them away.</li>
 * </ul>
 */
public final class AdherentPowers {
    public static final String SANCTUARY = "sanctuary", ABSOLVE = "absolve", LENS_KEEPER = "lens_keeper";
    /** Grand Aester, the Adherents' capital (Exile Wilderness, docs/capitals.md). */
    public static final ResourceKey<Structure> GRAND_AESTER = ResourceKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath("exile_wilderness", "capital_adherent"));
    /** How long the watch looks away past each check: a check every second, so a step outside ends it soon. */
    static final long HOLD_TICKS = 40;
    private static final int EVERY = 20;
    private static final String KEY = "exile_legends.core_faction.adherents.";
    /** Who stood in sanctuary at the last check, so the line is said once on the way in. */
    private static final Set<UUID> SHELTERED = ConcurrentHashMap.newKeySet();

    private AdherentPowers() {}

    static void register(IEventBus game) {
        game.addListener(AdherentPowers::onTick);
    }

    static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % EVERY != 0) return;
        SettlementData towns = SettlementData.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean was = SHELTERED.contains(player.getUUID()), now = false;
            if (CoreFactionHooks.has(player, SANCTUARY)) {
                ServerLevel level = player.serverLevel();
                BlockPos pos = player.blockPosition();
                Optional<SettlementData.Town> town = towns.townAt(level, pos);
                if (town.isPresent() && !Law.standing(level, town.get().settlement.id, Characters.id(player)).clean()) {
                    boolean city = CoreFactionHooks.has(player, LENS_KEEPER) && inGrandAester(level, pos);
                    now = shelter(level, player, town.get(), city ? Optional.empty() : RoomsAt.typeAt(level, pos), city);
                }
            }
            if (now && !was) Cue.overheard(player, player, Component.translatable(KEY + "sanctuary"));   // heard by them alone
            if (now) SHELTERED.add(player.getUUID());
            else SHELTERED.remove(player.getUUID());
        }
    }

    /**
     * Whether {@code player} is in sanctuary in {@code town}, standing in {@code room} (or in Grand Aester's
     * {@code city}); if so the town's watch looks away from them for {@link #HOLD_TICKS}. Public for the GameTest.
     */
    public static boolean shelter(ServerLevel level, ServerPlayer player, SettlementData.Town town,
                                  Optional<RoomType> room, boolean city) {
        boolean chapel = room.filter(r -> r.is(RoomType.SHRINE)).isPresent() && CoreFactionHooks.has(player, SANCTUARY);
        boolean lens = city && CoreFactionHooks.has(player, LENS_KEEPER);
        if (!chapel && !lens) return false;
        Watch.lookAway(level, town.settlement.id, Characters.id(player), level.getGameTime() + HOLD_TICKS);
        return true;
    }

    /** Whether {@code pos} is inside Grand Aester, when the capital is registered in this world. */
    static boolean inGrandAester(ServerLevel level, BlockPos pos) {
        return level.registryAccess().registryOrThrow(Registries.STRUCTURE).containsKey(GRAND_AESTER)
                && level.structureManager().getStructureWithPieceAt(pos, h -> h.is(GRAND_AESTER)).isValid();
    }

    /** The other character wanted in {@code town} standing nearest the cleric, within reach, for a Confessor to absolve. */
    static Optional<ServerPlayer> penitentNear(ServerLevel level, Entity cleric, UUID town, ServerPlayer confessor,
                                               double reach) {
        return level.getEntitiesOfClass(ServerPlayer.class, cleric.getBoundingBox().inflate(reach),
                        p -> p != confessor && p.isAlive() && !Law.standing(level, town, Characters.id(p)).clean())
                .stream().min(Comparator.comparingDouble(p -> p.distanceToSqr(cleric)));
    }

    /**
     * Keeper of the Lens: a pardon won in {@code town} for {@code pardoned} reaches every other town under one of the
     * same courts. Returns how many more towns pardoned them (0 without the power, or with no realm over the town).
     */
    public static int reach(ServerLevel level, UUID town, UUID pardoned, ServerPlayer keeper) {
        if (!CoreFactionHooks.has(keeper, LENS_KEEPER)) return 0;
        Set<UUID> courts = Law.courts(level, town).stream().map(Courts.Court::id).collect(Collectors.toSet());
        if (courts.isEmpty()) return 0;
        int more = 0;
        for (Standing s : Law.standings(level, pardoned)) {
            if (s.town().equals(town)) continue;
            if (Law.courts(level, s.town()).stream().noneMatch(c -> courts.contains(c.id()))) continue;
            Law.clear(level, s.town(), pardoned, LawEnds.Clearance.PARDONED);
            more++;
        }
        return more;
    }
}
