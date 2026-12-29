package com.cybersicilian.exile_core.company;

import static org.junit.jupiter.api.Assertions.*;

import com.cybersicilian.exile.rules.company.Company.Banner;
import com.cybersicilian.exile_core.company.HouseFeed.Row;
import io.netty.buffer.Unpooled;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

class HouseFeedTest {
    @Test void baselineRenameBannerChangeLeaveAndReconnect() {
        var id = UUID.randomUUID();
        var initial = new HashMap<UUID, Row>();
        for (int i = 0; i < 32; i++) initial.put(UUID.randomUUID(), new Row("Home " + i, Optional.empty()));
        initial.put(id, new Row("Mill", Optional.of(new Banner("red", List.of()))));
        var full = HouseFeed.packet(Map.of(), initial, true);
        assertEquals(initial, receive(full, Map.of()));
        assertNull(HouseFeed.packet(initial, initial, false));
        var next = new HashMap<>(initial);
        next.put(id, new Row("Hill", Optional.empty()));
        var delta = HouseFeed.packet(initial, next, false);
        assertEquals(1, delta.data().getList("houses", Tag.TAG_COMPOUND).size());
        assertEquals(next, receive(delta, initial));
        var left = new HashMap<>(next);
        left.remove(id);
        assertEquals(left, receive(HouseFeed.packet(next, left, false), next));
        assertEquals(Map.of(), receive(HouseFeed.packet(Map.of(), Map.of(), true), left));
        assertEquals(initial, receive(HouseFeed.packet(initial, initial, true), Map.of()));
    }

    private static Map<UUID, Row> receive(CompanyNet.Houses message, Map<UUID, Row> previous) {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            CompanyNet.Houses.CODEC.encode(buf, message);
            var packet = CompanyNet.Houses.CODEC.decode(buf);
            assertFalse(buf.isReadable());
            return packet.apply(previous, t -> new Row(t.getString("name"),
                    t.contains("banner") ? Optional.of(CompanyRegister.banner(t.getCompound("banner"))) : Optional.empty()));
        } finally {
            buf.release();
        }
    }
}
