package com.cybersicilian.exile_tinkers.bridge.gembonus;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;

/** When a worn gem's effect holds. */
public enum WornCondition implements StringRepresentable {
    ALWAYS("always"), SUNLIT("sunlit"), NIGHT("night"), STORM("storm");

    public static final Codec<WornCondition> CODEC = StringRepresentable.fromEnum(WornCondition::values);
    private final String name;

    WornCondition(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public boolean holds(LivingEntity who) {
        var level = who.level();
        return switch (this) {
            case ALWAYS -> true;
            case SUNLIT -> level.isDay() && !level.isRaining() && level.canSeeSky(who.blockPosition());
            case NIGHT -> level.isNight();
            case STORM -> level.isThundering();
        };
    }
}
