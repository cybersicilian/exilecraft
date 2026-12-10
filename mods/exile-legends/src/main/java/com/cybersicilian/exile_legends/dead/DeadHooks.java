package com.cybersicilian.exile_legends.dead;

import com.cybersicilian.exile_commons.world.TownClock;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.Risen;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.family.FamilyData;
import com.cybersicilian.exile_legends.family.FamilyRules;
import com.cybersicilian.exile_legends.folk.Folk;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.FolkHooks;
import com.cybersicilian.exile_legends.folk.FolkRules;
import com.cybersicilian.exile_legends.folk.Occasions;
import com.cybersicilian.exile_legends.folk.Towns;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The dead glue (Living world, idea 4). A townsperson's death drops a coffin holding their name, grieves their
 * ties and goes in the Chronicle. A coffin set down in town with a headstone beside it buries them; carving the stone
 * eases grief. One a zombie killed rises instead ({@link Risen}): the coffin waits until they fall, and a cure brings
 * them home. Left unburied past the grace days, a shade walks the town at night and the town feels less safe.
 */
public final class DeadHooks implements TownEvents.Listener, Risen.Listener {
    public static final DeadHooks INSTANCE = new DeadHooks();
    /** Shades are looked for every this many ticks (30 seconds), not every tick. */
    static final int SHADE_CHECK_TICKS = 600;

    private DeadHooks() {}

    /** Commons' mood hook: a shade in the streets weighs on everyone's sense of safety. */
    public static double moodOffset(Settlement s, Townsperson p) {
        return Towns.server().map(server -> DeadRules.shadePenalty(DeadData.get(server).dead.values(), s.id,
                Towns.day(server))).orElse(0.0);
    }

    @Override
    public void died(Settlement s, Townsperson p, String how) {
        Optional<MinecraftServer> maybe = Towns.server();
        if (maybe.isEmpty()) return;
        MinecraftServer server = maybe.get();
        long day = Towns.day(server);
        String name = FolkData.get(server).name(p.id);
        DeadData data = DeadData.get(server);
        Departed departed = new Departed(p.id, s.id, name, day, how);
        departed.specialist = p.specialist == null ? "" : p.specialist;
        departed.trade = p.profession == null ? "" : p.profession;
        departed.species = p.species == null ? "" : p.species;
        departed.risen = Risen.rising(p.id);
        data.dead.put(p.id, departed);
        data.setDirty();
        FolkData folk = FolkData.get(server);
        FolkRules.grieve(p.id, name, folk.ofTown(s.id), day);
        folk.setDirty();
        Optional<SettlementData.Town> town = Towns.town(server, s);
        if (town.isEmpty()) return;
        Towns.chronicle(server, town.get(), "townsperson_died", Map.of("who", name, "town", s.name, "how", how),
                List.of(p.id), true);
        if (departed.risen) return;
        ServerLevel level = Towns.level(server, town.get());
        BlockPos at = FolkHooks.deathPos != null ? FolkHooks.deathPos : town.get().center.above();
        dropCoffin(level, at, p.id, name);
    }

    private static void dropCoffin(ServerLevel level, BlockPos at, UUID id, String name) {
        ItemEntity coffin = new ItemEntity(level, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5,
                CoffinBlock.stackFor(id, name));
        coffin.setUnlimitedLifetime();
        coffin.setInvulnerable(true);
        level.addFreshEntity(coffin);
    }

    @Override
    public void fell(ServerLevel level, BlockPos at, UUID id) {
        DeadData data = DeadData.get(level.getServer());
        Departed d = data.dead.get(id);
        if (d == null || !d.risen) return;
        d.risen = false;
        d.fellDay = Towns.day(level.getServer());
        data.setDirty();
        dropCoffin(level, at, id, d.name);
    }

    @Override
    public void cured(ServerLevel level, Settlement s, Townsperson p) {
        MinecraftServer server = level.getServer();
        DeadData data = DeadData.get(server);
        Departed d = data.dead.remove(p.id);
        data.setDirty();
        FamilyData family = FamilyData.get(server);
        family.tree.get(p.id).ifPresent(m -> m.died = -1);
        family.setDirty();
        Folk f = FolkHooks.ensure(server, s, p);
        if (d != null && !d.name.equals(f.name)) {
            f.name = d.name;
            f.family = "";   // a fresh record's family was drawn for another name; the old one's isn't known (#2516)
        }
        FolkData.get(server).setDirty();
        Towns.town(server, s).ifPresent(t -> Towns.chronicle(server, t, "townsperson_cured",
                Map.of("who", f.name, "town", s.name), List.of(p.id), true));
    }

    @Override
    public void dayStepped(Settlement s, Settlement.DayReport report) {
        Optional<MinecraftServer> maybe = Towns.server();
        if (maybe.isEmpty()) return;
        MinecraftServer server = maybe.get();
        long day = Towns.day(server);
        DeadData data = DeadData.get(server);
        for (Departed d : data.ofTown(s.id)) {
            if (!DeadRules.restless(d, day)) continue;
            FolkRules.dread(FolkData.get(server).ofTown(s.id), d.name, day);
            FolkData.get(server).setDirty();
            if (!d.shadeRecorded) {
                d.shadeRecorded = true;
                data.setDirty();
                Towns.town(server, s).ifPresent(t -> Towns.chronicle(server, t, "shade_walks",
                        Map.of("who", d.name, "town", s.name), List.of(d.id), false));
            }
        }
    }

    // --- burial ---

    /** Looks around a newly set coffin or headstone for a grave: a coffin with someone in it, and a headstone by it. */
    public static void tryBury(ServerLevel level, BlockPos near, @Nullable Player by) {
        int r = DeadRules.GRAVE_REACH;
        for (BlockPos pos : BlockPos.betweenClosed(near.offset(-r, -1, -r), near.offset(r, 1, r))) {
            if (level.getBlockEntity(pos) instanceof CoffinBlockEntity coffin && coffin.departed() != null
                    && headstoneNear(level, pos.immutable()) != null) {
                bury(level, pos.immutable(), coffin.departed(), by);
            }
        }
    }

    @Nullable
    static HeadstoneBlockEntity headstoneNear(ServerLevel level, BlockPos coffin) {
        int r = DeadRules.GRAVE_REACH;
        for (BlockPos pos : BlockPos.betweenClosed(coffin.offset(-r, -1, -r), coffin.offset(r, 1, r))) {
            if (level.getBlockEntity(pos) instanceof HeadstoneBlockEntity stone) return stone;
        }
        return null;
    }

    @Nullable
    static CoffinBlockEntity coffinNear(ServerLevel level, BlockPos stone) {
        int r = DeadRules.GRAVE_REACH;
        for (BlockPos pos : BlockPos.betweenClosed(stone.offset(-r, -1, -r), stone.offset(r, 1, r))) {
            if (level.getBlockEntity(pos) instanceof CoffinBlockEntity coffin && coffin.departed() != null) return coffin;
        }
        return null;
    }

    private static void bury(ServerLevel level, BlockPos at, UUID id, @Nullable Player by) {
        MinecraftServer server = level.getServer();
        DeadData data = DeadData.get(server);
        Departed d = data.dead.get(id);
        if (d == null || d.buried()) return;
        Optional<SettlementData.Town> town = SettlementData.get(server).townAt(level, at);
        if (town.isEmpty()) {
            if (by instanceof ServerPlayer sp) Cue.no(sp, at, Why.PLACE);   // only a town's ground takes its dead
            return;
        }
        long day = Towns.day(server);
        boolean onTime = DeadRules.onTime(d, day);
        d.buriedDay = day;
        data.setDirty();
        FolkData folk = FolkData.get(server);
        // Mourners are read before the burial eases their grief; they stand at the grave for an hour (#1902).
        Set<UUID> mourners = FamilyRules.mourners(d.id, folk.ofTown(d.town), FamilyData.get(server).tree, day);
        FolkRules.buried(d.id, d.name, folk.ofTown(d.town), day, onTime);
        folk.setDirty();
        Towns.town(server, d.town).ifPresent(t -> Occasions.funeral(level, t, at, mourners));   // their own town comes
        layShade(server, d);
        Towns.town(server, d.town).ifPresent(t -> Towns.chronicle(server, t,
                onTime ? "townsperson_buried" : "townsperson_buried_late",
                Map.of("who", d.name, "town", t.settlement.name, "days", Long.toString(day - d.diedDay)),
                List.of(d.id), false));
        // laid to rest: a slow bell, heard by everyone near
        level.playSound(null, at, net.minecraft.sounds.SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, 0.5F);
    }

    /** Lays a shade to rest (removes it if it walks). */
    private static void layShade(MinecraftServer server, Departed d) {
        if (d.shade == null) return;
        for (ServerLevel level : server.getAllLevels()) {
            Entity e = level.getEntity(d.shade);
            if (e != null) e.discard();
        }
        d.shade = null;
    }

    /** Right-click on a headstone: read it, or carve the name of the one buried beside it. */
    public static void carve(ServerLevel level, BlockPos pos, Player player) {
        if (!(level.getBlockEntity(pos) instanceof HeadstoneBlockEntity stone)) return;
        if (stone.carved()) {
            return;   // the name is carved on its face
        }
        CoffinBlockEntity coffin = coffinNear(level, pos);
        if (coffin == null) {
            if (player instanceof ServerPlayer sp) Cue.want(sp, pos, new net.minecraft.world.item.ItemStack(DeadInit.COFFIN_ITEM.get()));
            return;
        }
        MinecraftServer server = level.getServer();
        stone.set(coffin.departed(), coffin.name());
        tryBury(level, coffin.getBlockPos(), player);
        DeadData data = DeadData.get(server);
        Departed d = data.dead.get(coffin.departed());
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.STONE_HIT, net.minecraft.sounds.SoundSource.BLOCKS, 0.7F, 0.9F);
        if (d == null || d.carved) return;
        d.carved = true;
        data.setDirty();
        long day = Towns.day(server);
        FolkData folk = FolkData.get(server);
        FolkRules.headstone(d.id, d.name, folk.ofTown(d.town), day);
        folk.setDirty();
        Towns.town(server, d.town).ifPresent(t -> Towns.chronicle(server, t, "headstone_carved",
                Map.of("carver", Characters.name(player), "who", d.name, "town", t.settlement.name),
                List.of(d.id, player.getUUID()), false));
    }

    // --- shades ---

    /**
     * Every {@link #SHADE_CHECK_TICKS}: for each restless dead, if it is night, no shade of theirs walks, and a player
     * stands in their town, a shade rises near that player on loaded ground in town. Looks only at the dead list and
     * the players, never at blocks.
     */
    public static void onServerTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % SHADE_CHECK_TICKS != 0) return;
        DeadData data = DeadData.get(server);
        if (data.dead.isEmpty()) return;
        long day = Towns.day(server);
        for (Departed d : data.dead.values()) {
            if (!DeadRules.restless(d, day)) continue;
            Optional<SettlementData.Town> town = Towns.town(server, d.town);
            if (town.isEmpty()) continue;
            ServerLevel level = Towns.level(server, town.get());
            boolean alive = d.shade != null && level.getEntity(d.shade) != null;
            ServerPlayer near = null;
            for (ServerPlayer p : level.players()) {
                if (!p.isSpectator() && town.get().contains(level, p.blockPosition())) {
                    near = p;
                    break;
                }
            }
            if (!DeadRules.maySpawnShade(d, day, TownClock.night(level, town.get()), alive, near != null)) continue;
            BlockPos at = shadeSpot(level, town.get(), near.blockPosition(), level.getRandom());
            if (at == null) continue;
            ShadeEntity shade = DeadInit.SHADE.get().create(level);
            if (shade == null) continue;
            shade.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360F, 0F);
            shade.setDeparted(d);
            level.addFreshEntity(shade);
            d.shade = shade.getUUID();
            data.setDirty();
        }
    }

    @Nullable
    private static BlockPos shadeSpot(ServerLevel level, SettlementData.Town town, BlockPos player, RandomSource r) {
        for (int i = 0; i < 6; i++) {
            int dx = (r.nextBoolean() ? 1 : -1) * (8 + r.nextInt(12));
            int dz = (r.nextBoolean() ? 1 : -1) * (8 + r.nextInt(12));
            BlockPos column = player.offset(dx, 0, dz);
            if (!level.hasChunkAt(column)) continue;
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (town.contains(level, top)) return top;
        }
        return null;
    }
}
