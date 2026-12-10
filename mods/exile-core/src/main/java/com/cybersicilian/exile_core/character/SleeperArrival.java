package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.Roster;
import com.cybersicilian.exile_core.ExileCore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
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
 * <p>Characters deleted from the lists since the last join come with the answer and are retired here, before anyone
 * arrives: a sleeper's files go, and a deleted awake character's body is dropped as an unfinished one's is, its place
 * taken by the one chosen (a plain join brings the sleeper awake most lately, or a new character).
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
    /** Characters deleted from the lists, by account, likewise. */
    private static final Map<UUID, Set<UUID>> RETIRING = new ConcurrentHashMap<>();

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
    static void answered(UUID account, Choice choice, List<UUID> retire) {
        if (retire.isEmpty()) RETIRING.remove(account);
        else RETIRING.put(account, Set.copyOf(retire));
        if (choice.kind() == Kind.KEEP || (choice.kind() == Kind.WAKE && choice.sleeper() == null)) PENDING.remove(account);
        else PENDING.put(account, choice);
    }

    /**
     * {@code PlayerList#load} for an account that chose someone other than whoever was awake: the awake body goes to
     * its sleeper file and the chosen one is loaded instead. Null leaves the vanilla load to run (no choice, the
     * one awake, or a choice the register no longer allows: a full roster, an unmade or retired sleeper). Deleted
     * sleepers are retired first, whatever the choice.
     */
    public static @Nullable Optional<CompoundTag> load(MinecraftServer server, PlayerDataStorage io, ServerPlayer player) {
        UUID account = player.getUUID();
        Choice choice = PENDING.remove(account);
        Set<UUID> gone = Objects.requireNonNullElse(RETIRING.remove(account), Set.of());
        if (choice == null && gone.isEmpty()) return null;
        if (choice == null) choice = Choice.KEEP;
        Roster roster = SleeperRegister.get(server).find(account);
        if (roster == null) return null;   // a first login makes its character anyway
        CompoundTag awake = awakeBody(server, player);
        UUID current = awake == null ? roster.awake() : idIn(awake, account);   // the body is the truth, as at login (Sleepers#onLogin)
        retireAsleep(server, account, roster, gone, current);
        if (awake == null) return null;
        Optional<Roster.Sleeper> line = roster.find(current);
        if (line.isEmpty()) return null;
        boolean unmade = !line.get().created(), deleted = gone.contains(current);
        boolean leaving = unmade || deleted;   // the awake body leaves no sleeper behind
        if (deleted && choice.kind() == Kind.KEEP) choice = successor(roster, current);
        UUID target;
        Optional<CompoundTag> stored = Optional.empty();
        if (choice.kind() == Kind.WAKE && choice.sleeper() != null && !choice.sleeper().equals(current)
                && roster.find(choice.sleeper()).map(Roster.Sleeper::created).orElse(false)) {
            target = choice.sleeper();
            stored = SleeperStore.readBody(server, account, target);
            if (stored.isEmpty()) return null;
        } else if (choice.kind() == Kind.NEW && deleted) {
            target = UUID.randomUUID();   // the deleted one's slot is free
        } else if (choice.kind() == Kind.NEW && !unmade && roster.canAdd(Sleepers.slots())) {
            target = UUID.randomUUID();   // an unmade awake body is already the new character: it finishes its sheet
        } else {
            return null;
        }
        try {
            if (leaving) {
                SleeperStore.delete(server, account, current);   // a sheet never finished, or a deleted character, leaves no sleeper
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
        stampId(body, target, choice.kind() == Kind.NEW);
        player.getAdvancements().reload(server.getAdvancements());
        player.load(body);
        EventHooks.firePlayerLoadingEvent(player, io, account.toString());
        if (choice.kind() == Kind.WAKE) {
            roster.wake(target);
        } else if (leaving) {   // the newborn's line now, so the one leaving isn't awake; otherwise it joins at login (Sleepers)
            roster.put(Characters.summary(player, System.currentTimeMillis()));
            roster.wake(target);
        }
        if (leaving) roster.retire(current);   // after the wake: the one awake can't be retired
        SleeperRegister.get(server).setDirty();
        ExileCore.LOGGER.info("{} arrives as sleeper {} ({})", player.getGameProfile().getName(), target, choice.kind());
        return Optional.of(body);
    }

    /** Retires the sleepers deleted from the lists, all but the one awake (it leaves as its body is replaced, above). */
    private static void retireAsleep(MinecraftServer server, UUID account, Roster roster, Set<UUID> gone, @Nullable UUID current) {
        boolean changed = false;
        for (UUID id : gone) {
            if (id.equals(current) || !roster.retire(id)) continue;
            SleeperStore.delete(server, account, id);
            ExileCore.LOGGER.info("Sleeper {} of {} deleted from the lists", id, account);
            changed = true;
        }
        if (changed) SleeperRegister.get(server).setDirty();
    }

    /** Who a plain join brings when the one awake was deleted: the sleeper awake most lately, or a new character. */
    private static Choice successor(Roster roster, UUID leaving) {
        return roster.sleepers().stream().filter(s -> s.created() && !s.id().equals(leaving))
                .max(Comparator.comparingLong(Roster.Sleeper::lastAwake))
                .map(s -> new Choice(Kind.WAKE, s.id())).orElse(new Choice(Kind.NEW, null));
    }

    /**
     * Writes the character id into the body before it is read: a body saved before ids existed (or a newborn's,
     * {@code always}) takes the register's. Done on the tag because the player has no connection yet: creating the
     * synced attachment with {@code getData} would send it, and the null connection refused the join ("Invalid player
     * data", 2026-12-09).
     */
    private static void stampId(CompoundTag body, UUID target, boolean always) {
        String key = String.valueOf(NeoForgeRegistries.ATTACHMENT_TYPES.getKey(Characters.DATA.get()));
        CompoundTag all = body.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY);
        CompoundTag data = all.getCompound(key);
        if (always || !data.hasUUID("id")) data.putUUID("id", target);
        all.put(key, data);
        body.put(AttachmentHolder.ATTACHMENTS_NBT_KEY, all);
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
