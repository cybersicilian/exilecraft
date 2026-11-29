package com.cybersicilian.exile_wilderness.world.landmark;

import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Walking into a landmark (ours, or another mod's structure on the adopted list) for the first time shows its
 * name, and records it on the player
 * (persistent data "exile_wilderness:landmarks": origin -> {name, kind, x, y, z}), which is what the map and the
 * Ledger read to mark discovered places.
 */
public final class LandmarkDiscovery {
    public static final String KEY = "exile_wilderness:landmarks";

    private LandmarkDiscovery() {
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 40 != 0) {
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockPos pos = player.blockPosition();
        Registry<Structure> registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Map<ResourceLocation, AdoptedLandmarks.Entry> adopted = AdoptedLandmarks.get(level.getServer());
        for (Structure structure : level.structureManager().getAllStructuresAt(pos).keySet()) {
            ResourceLocation id = registry.getKey(structure);
            AdoptedLandmarks.Entry entry = id == null ? null : adopted.get(id);
            if (!(structure instanceof LandmarkStructure) && entry == null) {
                continue;
            }
            StructureStart start = level.structureManager().getStructureWithPieceAt(pos, structure);
            if (!start.isValid()) {
                continue;
            }
            if (entry != null) {
                discoverAdopted(player, id, entry, start);
                return;
            }
            for (StructurePiece piece : start.getPieces()) {
                if (piece instanceof LandmarkPiece lp) {
                    discover(player, lp);
                    return;
                }
            }
        }
    }

    /** Another mod's structure: named from its start and the world seed, so every player sees the same name. */
    static void discoverAdopted(ServerPlayer player, ResourceLocation id, AdoptedLandmarks.Entry entry, StructureStart start) {
        BlockPos at = start.getBoundingBox().getCenter();
        String key = id + "@" + start.getChunkPos().toLong();
        CompoundTag all = player.getPersistentData().getCompound(KEY);
        if (all.contains(key)) {
            return;
        }
        RandomSource rnd = RandomSource.create(player.serverLevel().getSeed() ^ start.getChunkPos().toLong() * 0x9E3779B97F4A7C15L ^ id.hashCode());
        String name = String.format(entry.titles().get(rnd.nextInt(entry.titles().size())), LandmarkNames.name(entry.culture(), rnd));
        record(player, all, key, name, id.toString(), at);
        announce(player, name, Component.translatableWithFallback("landmark." + id.getNamespace() + "." + id.getPath(), entry.label()));
    }

    static void discover(ServerPlayer player, LandmarkPiece lp) {
        CompoundTag all = player.getPersistentData().getCompound(KEY);
        String id = Long.toString(lp.origin().asLong());
        if (all.contains(id)) {
            return;
        }
        record(player, all, id, lp.name(), lp.kind().id(), lp.origin());
        announce(player, lp.name(), Component.translatable("landmark.exile_wilderness." + lp.kind().id()));
    }

    private static void record(ServerPlayer player, CompoundTag all, String key, String name, String kind, BlockPos at) {
        CompoundTag entry = new CompoundTag();
        entry.putString("name", name);
        entry.putString("kind", kind);
        entry.putInt("x", at.getX());
        entry.putInt("y", at.getY());
        entry.putInt("z", at.getZ());
        entry.putLong("day", player.level().getDayTime() / 24000L);
        all.put(key, entry);
        player.getPersistentData().put(KEY, all);
    }

    private static void announce(ServerPlayer player, String name, Component kind) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 25));
        player.connection.send(new ClientboundSetSubtitleTextPacket(kind.copy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.literal(name).withStyle(ChatFormatting.GOLD)));
    }
}
