package com.cybersicilian.exile_tinkers.bridge.gembonus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.shadowsoffire.apotheosis.socket.gem.GemClass;
import dev.shadowsoffire.apotheosis.socket.gem.GemInstance;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.GemBonus;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;

/**
 * {@code exile_tinkers:aura}: an effect on allies or tamed animals within {@code radius} of the wearer, when they are
 * hurt or all the time; the value is the effect's amplifier.
 */
public final class AuraBonus extends HookBonus {
    /** Who the aura reaches. */
    public enum Targets implements StringRepresentable {
        ALLIES, TAMED;

        public static final Codec<Targets> CODEC = StringRepresentable.fromEnum(Targets::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        boolean includes(LivingEntity wearer, LivingEntity e) {
            boolean owned = e instanceof OwnableEntity o && wearer.getUUID().equals(o.getOwnerUUID());
            return e != wearer && (this == TAMED ? owned : owned || e instanceof Player || e.isAlliedTo(wearer));
        }
    }

    /** The effect lasts this long after each pulse; the always-on aura pulses every second. */
    public static final int DURATION = 120;

    public static final Codec<AuraBonus> CODEC = RecordCodecBuilder.create(i -> i.group(
            GemBonus.gemClass(),
            BuiltInRegistries.MOB_EFFECT.holderByNameCodec().fieldOf("effect").forGetter(AuraBonus::effect),
            Targets.CODEC.fieldOf("targets").forGetter(AuraBonus::targets),
            Codec.BOOL.optionalFieldOf("on_hurt", false).forGetter(AuraBonus::onHurt),
            Codec.FLOAT.optionalFieldOf("radius", 12F).forGetter(AuraBonus::radius),
            VALUES.forGetter(HookBonus::values)).apply(i, AuraBonus::new));

    private final Holder<MobEffect> effect;
    private final Targets targets;
    private final boolean onHurt;
    private final float radius;

    public AuraBonus(GemClass gemClass, Holder<MobEffect> effect, Targets targets, boolean onHurt, float radius,
            Map<Purity, Float> values) {
        super(gemClass, values);
        this.effect = effect;
        this.targets = targets;
        this.onHurt = onHurt;
        this.radius = radius;
    }

    public Holder<MobEffect> effect() {
        return effect;
    }

    public Targets targets() {
        return targets;
    }

    public boolean onHurt() {
        return onHurt;
    }

    public float radius() {
        return radius;
    }

    /** Gives the effect to everyone the aura reaches around {@code wearer}. */
    public void pulse(LivingEntity wearer, Purity purity) {
        var box = wearer.getBoundingBox().inflate(radius);
        for (LivingEntity e : wearer.level().getEntitiesOfClass(LivingEntity.class, box,
                t -> t.isAlive() && targets.includes(wearer, t))) {
            e.addEffect(new MobEffectInstance(effect, DURATION, (int) value(purity), true, false), wearer);
        }
    }

    @Override
    public void doPostHurt(GemInstance gem, LivingEntity wearer, DamageSource source) {
        if (onHurt) {
            pulse(wearer, gem.purity());
        }
    }

    @Override
    protected String key() {
        return onHurt ? "aura_hurt" : "aura";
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
