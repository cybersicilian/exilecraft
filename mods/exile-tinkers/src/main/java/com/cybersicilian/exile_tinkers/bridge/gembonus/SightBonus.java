package com.cybersicilian.exile_tinkers.bridge.gembonus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.shadowsoffire.apotheosis.socket.gem.GemClass;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.GemBonus;
import java.util.Map;

/** {@code exile_tinkers:sight}: mobs see the wearer from less far, through the stealth senses (Sight, #1429); the value is the share cut. */
public final class SightBonus extends HookBonus {
    public static final Codec<SightBonus> CODEC = RecordCodecBuilder.create(i -> i.group(
            GemBonus.gemClass(), VALUES.forGetter(HookBonus::values)).apply(i, SightBonus::new));

    public SightBonus(GemClass gemClass, Map<Purity, Float> values) {
        super(gemClass, values);
    }

    @Override
    protected String key() {
        return "sight";
    }

    @Override
    public Codec<? extends GemBonus> getCodec() {
        return CODEC;
    }
}
