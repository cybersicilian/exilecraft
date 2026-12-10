package com.cybersicilian.exile_tinkers.bridge.gembonus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.shadowsoffire.apotheosis.socket.gem.GemClass;
import dev.shadowsoffire.apotheosis.socket.gem.GemView;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.GemBonus;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.util.AttributeTooltipContext;

/**
 * A gem bonus whose effect is a hook the Exile Tinkers events run (docs/progression/gems.json, {@code bonus: hook}).
 * It carries one number per purity, {@link #values()}; what the number means is the subtype's ({@link #key()} names it
 * in the tooltip, {@code bonus.exile_tinkers.<key>.desc}).
 */
public abstract class HookBonus extends GemBonus {
    /** The per-purity field every hook bonus shares. */
    static final MapCodec<Map<Purity, Float>> VALUES = Purity.mapCodec(Codec.FLOAT).fieldOf("values");

    private final Map<Purity, Float> values;

    protected HookBonus(GemClass gemClass, Map<Purity, Float> values) {
        super(gemClass);
        this.values = values;
    }

    public Map<Purity, Float> values() {
        return values;
    }

    public float value(Purity purity) {
        return values.getOrDefault(purity, 0F);
    }

    @Override
    public boolean supports(Purity purity) {
        return values.containsKey(purity);
    }

    /** The lang key's middle part: the bonus type's path. */
    protected abstract String key();

    /** What the tooltip names besides the value (an effect, a condition); empty by default. */
    protected Component subject() {
        return Component.empty();
    }

    @Override
    public Component getSocketBonusTooltip(GemView gem, AttributeTooltipContext ctx) {
        float v = value(gem.purity());
        String shown = v == Math.rint(v) ? Integer.toString((int) v) : String.format("%.0f%%", v * 100);
        return Component.translatable("bonus.exile_tinkers." + key() + ".desc", subject(), shown)
                .withStyle(ChatFormatting.YELLOW);
    }
}
