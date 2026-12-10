package com.cybersicilian.exile_tinkers.bridge.gembonus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.shadowsoffire.apotheosis.socket.gem.GemClass;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.GemBonus;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;

/** {@code exile_tinkers:worn_effect}: an effect while worn and the condition holds; the value is its amplifier. */
public final class WornEffectBonus extends HookBonus {
    public static final Codec<WornEffectBonus> CODEC = RecordCodecBuilder.create(i -> i.group(
            GemBonus.gemClass(),
            BuiltInRegistries.MOB_EFFECT.holderByNameCodec().fieldOf("effect").forGetter(WornEffectBonus::effect),
            WornCondition.CODEC.optionalFieldOf("when", WornCondition.ALWAYS).forGetter(WornEffectBonus::when),
            VALUES.forGetter(HookBonus::values)).apply(i, WornEffectBonus::new));

    private final Holder<MobEffect> effect;
    private final WornCondition when;

    public WornEffectBonus(GemClass gemClass, Holder<MobEffect> effect, WornCondition when, Map<Purity, Float> values) {
        super(gemClass, values);
        this.effect = effect;
        this.when = when;
    }

    public Holder<MobEffect> effect() {
        return effect;
    }

    public WornCondition when() {
        return when;
    }

    @Override
    protected String key() {
        return "worn_effect";
    }

    @Override
    protected Component subject() {
        return effect.value().getDisplayName();
    }

    @Override
    public Codec<? extends GemBonus> getCodec() {
        return CODEC;
    }
}
