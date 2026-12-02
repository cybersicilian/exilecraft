package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile_core.ExileCore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Sleeping bodies on disk (docs/characters.md): {@code <world>/exile_sleepers/<account>/<character>.dat} holds the
 * player as it was saved when that character fell asleep (inventory, ender chest, effects, position, every mod's
 * attachments), and {@code <character>.advancements.json} its advancements. The awake character lives in the vanilla
 * player file as always.
 */
final class SleeperStore {
    private static final LevelResource ROOT = new LevelResource("exile_sleepers");

    private SleeperStore() {}

    private static Path dir(MinecraftServer server, UUID account) {
        return server.getWorldPath(ROOT).resolve(account.toString());
    }

    static Path body(MinecraftServer server, UUID account, UUID character) {
        return dir(server, account).resolve(character + ".dat");
    }

    static Path advancements(MinecraftServer server, UUID account, UUID character) {
        return dir(server, account).resolve(character + ".advancements.json");
    }

    /** The vanilla advancements file of the account: whoever is awake. */
    static Path liveAdvancements(MinecraftServer server, UUID account) {
        return server.getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR).resolve(account + ".json");
    }

    static void writeBody(MinecraftServer server, UUID account, UUID character, CompoundTag tag) throws IOException {
        Path file = body(server, account, character);
        Files.createDirectories(file.getParent());
        Path tmp = file.resolveSibling(character + ".dat.tmp");
        NbtIo.writeCompressed(tag, tmp);
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    static Optional<CompoundTag> readBody(MinecraftServer server, UUID account, UUID character) {
        Path file = body(server, account, character);
        if (!Files.isRegularFile(file)) return Optional.empty();
        try {
            return Optional.of(NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()));
        } catch (IOException e) {
            ExileCore.LOGGER.error("Sleeper {} of {} could not be read: {}", character, account, e.getMessage());
            return Optional.empty();
        }
    }

    /** Copies the live advancements file aside for this character (nothing when there is none yet). */
    static void stashAdvancements(MinecraftServer server, UUID account, UUID character) throws IOException {
        Path live = liveAdvancements(server, account);
        Path kept = advancements(server, account, character);
        Files.createDirectories(kept.getParent());
        if (Files.isRegularFile(live)) Files.copy(live, kept, StandardCopyOption.REPLACE_EXISTING);
        else Files.deleteIfExists(kept);
    }

    /** Puts this character's advancements in the live file (none for a character who has never been awake). */
    static void restoreAdvancements(MinecraftServer server, UUID account, UUID character) throws IOException {
        Path live = liveAdvancements(server, account);
        Path kept = advancements(server, account, character);
        Files.createDirectories(live.getParent());
        if (Files.isRegularFile(kept)) Files.copy(kept, live, StandardCopyOption.REPLACE_EXISTING);
        else Files.deleteIfExists(live);
    }

    /** Forgets a retired character's body and advancements. */
    static void delete(MinecraftServer server, UUID account, UUID character) {
        try {
            Files.deleteIfExists(body(server, account, character));
            Files.deleteIfExists(advancements(server, account, character));
        } catch (IOException e) {
            ExileCore.LOGGER.error("Retired sleeper {} of {} left files behind: {}", character, account, e.getMessage());
        }
    }
}
