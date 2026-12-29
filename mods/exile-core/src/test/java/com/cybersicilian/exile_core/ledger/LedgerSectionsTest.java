package com.cybersicilian.exile_core.ledger;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

class LedgerSectionsTest {
    @Test void changedSectionsReplaceNestedValuesAndLeaveUnchangedPagesOut() {
        var server = new LedgerSections();
        var client = new LedgerSections();
        var first = new CompoundTag();
        var skills = new ListTag();
        for (int i = 0; i < 163; i++) {
            var skill = new CompoundTag();
            skill.putInt("id", i);
            skills.add(skill);
        }
        first.put("skills", skills);
        var house = new CompoundTag();
        house.putBoolean("old", true);
        first.put("home", house);
        server.apply(0, 1, first);
        client.apply(0, 1, first);
        assertTrue(server.changes(first).isEmpty());
        var next = first.copy();
        next.put("home", new CompoundTag());
        assertTrue(server.canPatch(1, next));
        var changed = server.changes(next);
        assertEquals(java.util.Set.of("home"), changed.getAllKeys());
        assertEquals(next, client.apply(1, 2, changed));
        skills.clear();
        assertTrue(server.changes(first).contains("skills"));
    }

    @Test void pollAndPageCodecsKeepTheRestOfTheBook() {
        var data = new CompoundTag();
        data.putString("character", "A");
        data.put("research", new CompoundTag());
        var server = new LedgerSections();
        var client = new LedgerSections();
        server.apply(0, 1, data);
        client.apply(0, 1, data);
        var research = new CompoundTag();
        research.putInt("units", 7);
        var poll = new CompoundTag();
        poll.put("research", research);
        var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            var request = new Ledger.Open(1, true);
            Ledger.Open.CODEC.encode(buf, request);
            assertEquals(request, Ledger.Open.CODEC.decode(buf));
            var reply = new Ledger.Pages(1, 2, server.changes(poll));
            Ledger.Pages.CODEC.encode(buf, reply);
            var decoded = Ledger.Pages.CODEC.decode(buf);
            assertEquals(reply, decoded);
            assertFalse(buf.isReadable());
            var result = client.apply(decoded.base(), decoded.revision(), decoded.data());
            assertEquals("A", result.getString("character"));
            assertEquals(7, result.getCompound("research").getInt("units"));
            server.apply(1, 2, reply.data());
            assertTrue(server.changes(poll).isEmpty());
        } finally {
            buf.release();
        }
    }

    @Test void mismatchAndRemovalRequireFullRefresh() {
        var cache = new LedgerSections();
        var old = new CompoundTag();
        old.putString("sleeper", "A");
        cache.apply(0, 11, old);
        assertFalse(cache.canPatch(0, old));
        assertFalse(cache.canPatch(12, old));
        assertNull(cache.apply(9, 10, old));
        assertEquals(11, cache.revision());
        var cleared = new CompoundTag();
        assertFalse(cache.canPatch(11, cleared));
        assertEquals(cleared, cache.apply(0, 12, cleared));
        assertNull(new LedgerSections().apply(12, 13, old));
    }
}
