package com.cybersicilian.exile_tinkers.bridge.gembonus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.shadowsoffire.apotheosis.socket.gem.GemClass;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.GemBonus;
import java.util.Map;

/** {@code exile_tinkers:mount_ward}: the wearer's mount takes less harm and never throws them; the value is the share of harm cut. */
public final class MountWardBonus extends HookBonus {
    public static final Codec<MountWardBonus> CODEC = RecordCodecBuilder.create(i -> i.group(
            GemBonus.gemClass(), VALUES.forGetter(HookBonus::values)).apply(i, MountWardBonus::new));

    public MountWardBonus(GemClass gemClass, Map<Purity, Float> values) {
        super(gemClass, values);
    }

    @Override
    protected String key() {
        return "mount_ward";
    }

    @Override
    public Codec<? extends GemBonus> getCodec() {
        return CODEC;
    }
}
