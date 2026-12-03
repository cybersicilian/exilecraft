package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.Roster;
import com.cybersicilian.exile_core.ExileCore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.PlayerDataStorage;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.network.configuration.ICustomConfigurationTask;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Choosing a character at the door (docs/characters.md § The door): the world and server lists show an account's
 * sleepers, and the one clicked is the one that arrives. While the client connects, the server asks it who
 * ({@link CharacterNet.Door}, a configuration task) and keeps the answer; when the player's file is read
 * ({@code PlayerListArrivalMixin} on {@code PlayerList#load}), the body that was awake is put to sleep on disk and the
 * chosen sleeper's file (or a newborn's body) is read in its place. Nothing has entered the world yet, so no respawn
 * is needed: the player simply arrives as that character, where it lay down.
 *
 * <p>Inside the world, sleepers still hand over only at the Wake Hall's pods ({@link Sleepers}); this is the choice
 * of who comes through the door, made while no one of the account is awake.
 */
public final class SleeperArrival {
    /** Whom an arriving account asked to be: whoever was awake, a kept sleeper, or a new character. */
    public enum Kind { KEEP, WAKE, NEW }

    /** The answer to the door: {@code sleeper} is the one to wake ({@link Kind#WAKE} only). */
    public record Choice(Kind kind, @Nullable UUID sleeper) {
        public static final Choice KEEP = new Choice(Kind.KEEP, null);
    }

    /** Choices made at the door, by account, until the player's file is read. */
    private static final Map<UUID, Choice> PENDING = new ConcurrentHashMap<>();

    private SleeperArrival() {}

    /** The configuration task that asks the client who arrives; finished by the answer ({@link #answered}). */
    record Task() implements ICustomConfigurationTask {
        static final ConfigurationTask.Type TYPE =
                new ConfigurationTask.Type(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "arrival"));

        @Override
        public void run(Consumer<CustomPacketPayload> sender) { sender.accept(new CharacterNet.Door()); }

        @Override
        public ConfigurationTask.Type type() { return TYPE; }
    }

    /** Keeps an account's answer for the moment its file is read. */
    static void answered(UUID account, Choice choice) {
        if (choice.kind() == Kind.KEEP || (choice.kind() == Kind.WAKE && choice.sleeper() == null)) PENDING.remove(account);
        else PENDING.put(account, choice);
    }

    /**
     * {@code PlayerList#load} for an account that chose someone other than whoever was awake: the awake body goes to
     * its sleeper file and the chosen one is loaded instead. Null leaves the vanilla load to run (no choice, the
     * one awake, or a choice the register no longer allows: a full roster, an unmade or retired sleeper).
     */
    public static @Nullable Optional<CompoundTag> load(MinecraftServer server, PlayerDataStorage io, ServerPlayer player) {
        UUID account = player.getUUID();
        Choice choice = PENDING.remove(account);
        if (choice == null) return null;
        Roster roster = SleeperRegister.get(server).find(account);
        if (roster == null) return null;   // a first login makes its character anyway
        CompoundTag awake = awakeBody(server, player);
        if (awake == null) return null;
        UUID current = idIn(awake, account);   // the body is the truth, as at login (Sleepers#onLogin)
        Optional<Roster.Sleeper> line = roster.find(current);
        if (line.isEmpty()) return null;
        boolean unmade = !line.get().created();
        UUID target;
        Optional<CompoundTag> stored = Optional.empty();
        if (choice.kind() == Kind.WAKE && choice.sleeper() != null && !choice.sleeper().equals(current)
                && roster.find(choice.sleeper()).map(Roster.Sleeper::created).orElse(false)) {
            target = choice.sleeper();
            stored = SleeperStore.readBody(server, account, target);
            if (stored.isEmpty()) return null;
        } else if (choice.kind() == Kind.NEW && !unmade && roster.canAdd(Sleepers.slots(server))) {
            target = UUID.randomUUID();   // an unmade awake body is already the new character: it finishes its sheet
        } else {
            return null;
        }
        try {
            if (unmade) {
                SleeperStore.delete(server, account, current);   // a sheet never finished leaves no sleeper behind
            } else {
                SleeperStore.stashAdvancements(server, account, current);
                SleeperStore.writeBody(server, account, current, awake);
            }
            SleeperStore.restoreAdvancements(server, account, target);
        } catch (IOException e) {
            ExileCore.LOGGER.error("Could not put {}'s awake character to sleep at the door: {}", player.getGameProfile().getName(), e.getMessage());
            return null;
        }
        CompoundTag body = stored.map(CompoundTag::copy).orElseGet(() -> player.saveWithoutId(new CompoundTag()));
        carryAccount(awake, body);
        player.getAdvancements().reload(server.getAdvancements());
        player.load(body);
        EventHooks.firePlayerLoadingEvent(player, io, account.toString());
        CharacterData d = player.getData(Characters.DATA);
        if (d.id == null || choice.kind() == Kind.NEW) d.id = target;   // a body saved before ids existed takes the register's
        if (choice.kind() == Kind.WAKE) roster.wake(target);           // a newborn joins the roster at login (Sleepers)
        if (unmade) roster.retire(current);                              // after the wake: the one awake can't be retired
        SleeperRegister.get(server).setDirty();
        ExileCore.LOGGER.info("{} arrives as sleeper {} ({})", player.getGameProfile().getName(), target, choice.kind());
        return Optional.of(body);
    }

    /** The character id kept in a saved body, or the account's for a body from before ids (the first character's). */
    private static UUID idIn(CompoundTag body, UUID account) {
        ResourceLocation key = NeoForgeRegistries.ATTACHMENT_TYPES.getKey(Characters.DATA.get());
        CompoundTag data = body.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY).getCompound(String.valueOf(key));
        return data.hasUUID("id") ? data.getUUID("id") : account;
    }

    /** The awake character's saved body, as the vanilla load would read it; null when the account has none. */
    private static @Nullable CompoundTag awakeBody(MinecraftServer server, ServerPlayer player) {
        CompoundTag host = server.getWorldData().getLoadedPlayerTag();
        if (server.isSingleplayerOwner(player.getGameProfile()) && host != null) return host.copy();
        Path file = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(player.getStringUUID() + ".dat");
        if (!Files.isRegularFile(file)) return null;
        try {
            CompoundTag raw = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            return DataFixTypes.PLAYER.updateToCurrentVersion(server.getFixerUpper(), raw, NbtUtils.getDataVersion(raw, -1));
        } catch (IOException e) {
            ExileCore.LOGGER.error("Could not read {}'s player file at the door: {}", player.getGameProfile().getName(), e.getMessage());
            return null;
        }
    }

    /**
     * What stays with the account whoever arrives (as in a swap at a pod, {@link SleeperSwap}): the attachments kept
     * with the account, and the game mode (an operator's creative mode is the account's, not a character's).
     */
    private static void carryAccount(CompoundTag from, CompoundTag to) {
        for (String key : new String[]{"playerGameType", "previousPlayerGameType"}) {
            if (from.contains(key)) to.put(key, from.get(key).copy());
            else to.remove(key);
        }
        CompoundTag had = from.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY);
        CompoundTag has = to.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY);
        for (ResourceLocation id : SleeperSwap.accountWide()) {
            String key = id.toString();
            if (had.contains(key)) has.put(key, had.get(key).copy());
            else has.remove(key);
        }
        if (!has.isEmpty()) to.put(AttachmentHolder.ATTACHMENTS_NBT_KEY, has);
    }
}
