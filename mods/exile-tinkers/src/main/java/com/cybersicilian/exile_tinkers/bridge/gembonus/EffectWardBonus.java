package com.cybersicilian.exile_tinkers.bridge.gembonus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.shadowsoffire.apotheosis.socket.gem.GemClass;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.GemBonus;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;

/** {@code exile_tinkers:effect_ward}: the listed effects can't be applied to the wearer; the value is the chance. */
public final class EffectWardBonus extends HookBonus {
    public static final Codec<EffectWardBonus> CODEC = RecordCodecBuilder.create(i -> i.group(
            GemBonus.gemClass(),
            net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.holderByNameCodec().listOf().fieldOf("effects")
                    .forGetter(EffectWardBonus::effects),
            VALUES.forGetter(HookBonus::values)).apply(i, EffectWardBonus::new));

    private final List<Holder<MobEffect>> effects;

    public EffectWardBonus(GemClass gemClass, List<Holder<MobEffect>> effects, Map<Purity, Float> values) {
        super(gemClass, values);
        this.effects = effects;
    }

    public List<Holder<MobEffect>> effects() {
        return effects;
    }

    public boolean guards(Holder<MobEffect> effect) {
        return effects.contains(effect);
    }

    @Override
    protected String key() {
        return "effect_ward";
    }

    @Override
    protected Component subject() {
        var names = Component.empty();
        for (int n = 0; n < effects.size(); n++) {
            names.append(n == 0 ? "" : ", ").append(effects.get(n).value().getDisplayName());
        }
        return names;
    }

    @Override
    public Codec<? extends GemBonus> getCodec() {
        return CODEC;
    }
}
