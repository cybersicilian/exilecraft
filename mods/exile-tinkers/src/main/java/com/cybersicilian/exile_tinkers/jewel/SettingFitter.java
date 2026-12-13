package com.cybersicilian.exile_tinkers.jewel;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_tinkers.bridge.GemSetting;
import com.cybersicilian.exile_tinkers.vise.ItemFitter;
import dev.shadowsoffire.apotheosis.Apoth;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * Sets or pries a single cut Apotheosis gem in a clamped {@link Jewelry#SETTING} part at the gunsmith's vise (#684;
 * docs/gemcutting-and-jewelry.md). The set setting is then laid on the assembly bench with a band or chain to build a
 * ring, pendant, or circlet carrying that gem in its socket.
 */
public final class SettingFitter implements ItemFitter {
    public static final SettingFitter INSTANCE = new SettingFitter();

    private SettingFitter() {}

    @Override
    public boolean handles(ItemStack held) {
        return held.is(Jewelry.SETTING.get());
    }

    @Override
    public boolean fits(ItemStack held, ItemStack fitting) {
        if (!handles(held) || !GemSetting.cut(fitting)) {   // a rough stone is cut on the wheel first (#683)
            return false;
        }
        ItemStack existing = held.get(Jewelry.SET_GEM.get());
        return existing == null || existing.isEmpty();
    }

    @Override
    public boolean seat(ItemStack held, ItemStack fitting, ServerPlayer smith) {
        if (!fits(held, fitting)) {
            return false;
        }
        held.set(Jewelry.SET_GEM.get(), fitting.copyWithCount(1));
        return true;
    }

    @Override
    public ItemStack unseat(ItemStack held, ServerPlayer smith) {
        if (!handles(held)) {
            return ItemStack.EMPTY;
        }
        ItemStack existing = held.get(Jewelry.SET_GEM.get());
        if (existing == null || existing.isEmpty()) {
            return ItemStack.EMPTY;
        }
        held.remove(Jewelry.SET_GEM.get());
        ExileXp.award(smith, Skill.GEMCUTTING, 3.0);
        if (ExileSkills.level(smith, Skill.GEMCUTTING) >= GemSetting.WHOLE_PRY_LEVEL) {
            return existing.copy();
        }
        smith.level().playSound(null, smith.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS,
                0.8F, 1.3F);
        return new ItemStack(Apoth.Items.GEM_DUST);
    }

    @Override
    public Skill skill() {
        return Skill.GEMCUTTING;
    }
}
