package com.cybersicilian.exile_tinkers.bridge.gembonus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.shadowsoffire.apotheosis.socket.gem.GemClass;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.GemBonus;
import java.util.Map;

/** {@code exile_tinkers:storm_call}: in a thunderstorm a critical hit calls lightning on the target; the value is the chance. */
public final class StormCallBonus extends HookBonus {
    public static final Codec<StormCallBonus> CODEC = RecordCodecBuilder.create(i -> i.group(
            GemBonus.gemClass(), VALUES.forGetter(HookBonus::values)).apply(i, StormCallBonus::new));

    public StormCallBonus(GemClass gemClass, Map<Purity, Float> values) {
        super(gemClass, values);
    }

    @Override
    protected String key() {
        return "storm_call";
    }

    @Override
    public Codec<? extends GemBonus> getCodec() {
        return CODEC;
    }
}
