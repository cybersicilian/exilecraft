package com.cybersicilian.exile_wilderness.entity;

import com.cybersicilian.exile.rules.wild.WildVoices;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * A cricket in a jar or a cage is a thermometer (#1778): it chirps at any hour, at the rate the air where it stands
 * sets (the room's, or outdoors). Supplementaries' jars and cages hold a creature as data, not as an entity, so every
 * five seconds the ones near a player are read for a cricket, and that player hears it.
 */
public final class CagedCrickets {
    private static final Set<ResourceLocation> HOLDERS = Set.of(ResourceLocation.fromNamespaceAndPath("supplementaries", "jar"),
            ResourceLocation.fromNamespaceAndPath("supplementaries", "cage"));
    private static final int RESCAN = 100, REACH = 12;

    private record Caged(BlockPos pos, int every) {}

    private static final Map<UUID, List<Caged>> NEAR = new HashMap<>();

    private CagedCrickets() {}

    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer player)) return;
        if ((player.tickCount + player.getId()) % RESCAN == 0) scan(player);
        List<Caged> near = NEAR.get(player.getUUID());
        if (near == null) return;
        long now = player.level().getGameTime();
        for (Caged c : near) {
            if (Math.floorMod(now + c.pos.asLong(), c.every) == 0) WildChorus.play(player, c.pos, WildSounds.CRICKET.get(), 0.5F, 1.0F);
        }
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        NEAR.remove(e.getEntity().getUUID());
    }

    private static void scan(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        List<Caged> found = new ArrayList<>();
        ChunkPos at = player.chunkPosition();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(at.x + x, at.z + z);
            if (chunk == null) continue;
            for (BlockEntity be : chunk.getBlockEntities().values()) {
                if (!be.getBlockPos().closerToCenterThan(player.position(), REACH)
                        || !HOLDERS.contains(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType()))) continue;
                if (!holds(be.saveWithoutMetadata(level.registryAccess()), ExileWilderness.id("cricket").toString())) continue;
                int every = interval(level, be.getBlockPos());
                if (every > 0) found.add(new Caged(be.getBlockPos().immutable(), every));
            }
        }
        if (found.isEmpty()) NEAR.remove(player.getUUID());
        else NEAR.put(player.getUUID(), found);
    }

    /** Ticks between a caged cricket's chirps at {@code pos}: the room it stands in, or the air outdoors. */
    public static int interval(ServerLevel level, BlockPos pos) {
        return WildVoices.cricketInterval(RoomClimates.nearby(level, pos, level.canSeeSky(pos)).tempC());
    }

    /** Whether saved data holds a creature of the given id, wherever the mod keeps it. */
    static boolean holds(CompoundTag tag, String id) {
        if (id.equals(tag.getString("id"))) return true;
        for (String key : tag.getAllKeys()) {
            Tag t = tag.get(key);
            if (t instanceof CompoundTag c && holds(c, id)) return true;
            if (t instanceof ListTag l) for (Tag i : l) if (i instanceof CompoundTag c && holds(c, id)) return true;
        }
        return false;
    }
}
