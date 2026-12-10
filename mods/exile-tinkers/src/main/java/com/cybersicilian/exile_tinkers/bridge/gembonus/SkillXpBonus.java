package com.cybersicilian.exile_tinkers.bridge.gembonus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.shadowsoffire.apotheosis.socket.gem.GemClass;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.GemBonus;
import java.util.Map;

/** {@code exile_tinkers:skill_xp}: Exile Core skills train faster; the value is the extra share of skill XP. */
public final class SkillXpBonus extends HookBonus {
    public static final Codec<SkillXpBonus> CODEC = RecordCodecBuilder.create(i -> i.group(
            GemBonus.gemClass(), VALUES.forGetter(HookBonus::values)).apply(i, SkillXpBonus::new));

    public SkillXpBonus(GemClass gemClass, Map<Purity, Float> values) {
        super(gemClass, values);
    }

    @Override
    protected String key() {
        return "skill_xp";
    }

    @Override
    public Codec<? extends GemBonus> getCodec() {
        return CODEC;
    }
}
