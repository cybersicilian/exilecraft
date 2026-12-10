package com.cybersicilian.exile_tinkers.bridge.gembonus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.shadowsoffire.apotheosis.socket.gem.GemClass;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.GemBonus;
import java.util.Map;

/** {@code exile_tinkers:calm}: neutral mobs near the wearer don't turn on them when they fight; the value is unused beyond purity support. */
public final class CalmBonus extends HookBonus {
    public static final Codec<CalmBonus> CODEC = RecordCodecBuilder.create(i -> i.group(
            GemBonus.gemClass(), VALUES.forGetter(HookBonus::values)).apply(i, CalmBonus::new));

    public CalmBonus(GemClass gemClass, Map<Purity, Float> values) {
        super(gemClass, values);
    }

    @Override
    protected String key() {
        return "calm";
    }

    @Override
    public Codec<? extends GemBonus> getCodec() {
        return CODEC;
    }
}
