package com.cybersicilian.exile_core.character.client;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.yggdrasil.ProfileResult;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtAccounter;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ServerRosterCacheTest {
    private final UUID alice = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final UUID bob = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final String SERVER = "example.invalid:25565";

    private CompoundTag roster(UUID id, String name) {
        CompoundTag line = new CompoundTag();
        line.putUUID("id", id);
        line.putString("name", name);
        ListTag list = new ListTag();
        list.add(line);
        CompoundTag roster = new CompoundTag();
        roster.put("sleepers", list);
        roster.putInt("slots", 3);
        roster.putUUID("awake", id);
        return roster;
    }

    @Test void legacyAccountUpgradeAndIndependentRefresh() {
        CompoundTag root = new CompoundTag(), legacy = new CompoundTag();
        legacy.putUUID("account", alice);
        legacy.put("roster", roster(alice, "Alice"));
        root.put(SERVER, legacy);
        assertNotNull(ServerRosterCache.find(root, SERVER, alice));
        assertNull(ServerRosterCache.find(root, SERVER, bob));
        ServerRosterCache.put(root, SERVER, bob, roster(bob, "Bob"));
        assertEquals("Alice", name(ServerRosterCache.find(root, SERVER, alice)));
        assertEquals("Bob", name(ServerRosterCache.find(root, SERVER, bob)));
        assertNull(ServerRosterCache.find(root, "other.invalid", alice));
        CompoundTag update = roster(alice, "Alice updated");
        ServerRosterCache.put(root, SERVER, alice, update);
        update.putInt("slots", 99);
        assertEquals("Alice updated", name(ServerRosterCache.find(root, SERVER, alice)));
        assertEquals("Bob", name(ServerRosterCache.find(root, SERVER, bob)));
    }

    @Test void malformedAndMismatchedEntriesAreUnknown() {
        CompoundTag root = new CompoundTag();
        CompoundTag broken = roster(alice, "Alice");
        broken.putInt("slots", Integer.MAX_VALUE);
        ServerRosterCache.put(root, SERVER, alice, broken);
        assertNull(ServerRosterCache.find(root, SERVER, alice));
        broken = roster(alice, "Alice");
        broken.getList("sleepers", 10).getCompound(0).remove("id");
        ServerRosterCache.put(root, SERVER, alice, broken);
        assertNull(ServerRosterCache.find(root, SERVER, alice));
        broken = roster(alice, "Alice");
        ListTag wrong = new ListTag(); wrong.add(StringTag.valueOf("not a character"));
        broken.put("sleepers", wrong);
        ServerRosterCache.put(root, SERVER, alice, broken);
        assertNull(ServerRosterCache.find(root, SERVER, alice));
        ServerRosterCache.put(root, SERVER, alice, roster(alice, "Alice"));
        root.getCompound(SERVER).getCompound(alice.toString()).putUUID("account", bob);
        assertNull(ServerRosterCache.find(root, SERVER, alice));
    }

    @Test void cacheSurvivesDiskRoundTrip() throws Exception {
        CompoundTag root = new CompoundTag();
        ServerRosterCache.put(root, SERVER, alice, roster(alice, "Alice"));
        var bytes = new java.io.ByteArrayOutputStream();
        NbtIo.writeCompressed(root, bytes);
        CompoundTag restored = NbtIo.readCompressed(new java.io.ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.create(1024 * 1024));
        assertEquals("Alice", name(ServerRosterCache.find(restored, SERVER, alice)));
        assertNull(ServerRosterCache.find(restored, SERVER, bob));
        assertThrows(java.io.IOException.class, () -> NbtIo.readCompressed(
                new java.io.ByteArrayInputStream(new byte[] {1, 2, 3}), NbtAccounter.create(1024)));
    }

    @Test void avatarProfileIsNonBlockingAndBelongsToTheAccount() {
        var pending = new CompletableFuture<ProfileResult>();
        assertNull(AccountProfile.ready(pending, alice));
        var profile = new GameProfile(alice, "Alice");
        pending.complete(new ProfileResult(profile));
        assertSame(profile, AccountProfile.ready(pending, alice));
        assertNull(AccountProfile.ready(pending, bob));
        var failed = new CompletableFuture<ProfileResult>();
        failed.completeExceptionally(new IllegalStateException("offline"));
        assertNull(AccountProfile.ready(failed, alice));
        var cancelled = new CompletableFuture<ProfileResult>();
        cancelled.cancel(false);
        assertNull(AccountProfile.ready(cancelled, alice));
    }

    private static String name(CompoundTag roster) { return roster.getList("sleepers", 10).getCompound(0).getString("name"); }
}
