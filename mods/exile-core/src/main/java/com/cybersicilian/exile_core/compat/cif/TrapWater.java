package com.cybersicilian.exile_core.compat.cif;

import com.cybersicilian.exile.rules.FishingRules;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.neoforged.neoforge.attachment.AttachmentType;

/**
 * One chunk's water as the Fish Traps node sees it (#1062): the nets anglers with the node set there and have not yet
 * put on a contraption (position to setter), and the fish left for traps ({@code stock}, as it stood at game time
 * {@code at}; {@link FishingRules#trapStock} refills it).
 */
public record TrapWater(Map<Long, UUID> nets, int stock, long at) {
    static final TrapWater FRESH = new TrapWater(Map.of(), FishingRules.TRAP_STOCK, 0);

    static final Codec<TrapWater> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING.xmap(Long::valueOf, String::valueOf), UUIDUtil.CODEC)
                    .fieldOf("nets").forGetter(TrapWater::nets),
            Codec.INT.fieldOf("stock").forGetter(TrapWater::stock),
            Codec.LONG.fieldOf("at").forGetter(TrapWater::at)
    ).apply(i, TrapWater::new));

    /** The chunk attachment; saved only when it holds a net or a thinned stock. */
    public static AttachmentType<TrapWater> type() {
        return AttachmentType.builder(() -> FRESH).serialize(CODEC, w -> !w.equals(FRESH)).build();
    }

    TrapWater withNet(long pos, UUID setter) {
        Map<Long, UUID> m = new HashMap<>(nets);
        m.put(pos, setter);
        return new TrapWater(Map.copyOf(m), stock, at);
    }

    TrapWater withoutNet(long pos) {
        Map<Long, UUID> m = new HashMap<>(nets);
        m.remove(pos);
        return new TrapWater(Map.copyOf(m), stock, at);
    }

    /** The stock at game time {@code now}. */
    int stockAt(long now) {
        return FishingRules.trapStock(stock, now - at);
    }
}
