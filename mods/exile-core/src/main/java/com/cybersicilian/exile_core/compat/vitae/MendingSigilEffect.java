package com.cybersicilian.exile_core.compat.vitae;

import com.breakinblocks.neovitae.api.sigil.SigilEffect;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The Sigil of Mending's held toggle (Animus' Reparare, borrowed, #874): while it is switched on, every {@code every}
 * ticks it takes {@code points} of wear off the most worn thing its holder has in hand or on their body. Tinkers tools
 * read the same damage value (their item overrides it), so a broken tool comes back too. Each mend shows as a puff at
 * the holder. The upkeep is the sigil type's {@code lp_cost_active}, paid from Iron's bar ({@link SigilBodyBar}); the
 * station repair with material stays Tinkers' (DESIGN-CALLS, "Held sigils from Animus").
 */
public record MendingSigilEffect(int every, int points) implements SigilEffect {
    public static final MapCodec<MendingSigilEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(1, 1200).optionalFieldOf("every", 40).forGetter(MendingSigilEffect::every),
            Codec.intRange(1, 100).optionalFieldOf("points", 1).forGetter(MendingSigilEffect::points)
    ).apply(i, MendingSigilEffect::new));

    @Override
    public MapCodec<? extends SigilEffect> codec() { return CODEC; }

    @Override
    public boolean isToggleable() { return true; }

    @Override
    public void activeTick(Level level, Player player, ItemStack stack, int slot, boolean selected) {
        if (player.tickCount % every == 0 && mend(player, points) && level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.WAX_OFF, player.getX(), player.getY(0.6), player.getZ(), 4, 0.3, 0.3, 0.3, 0.0);
        }
    }

    /** Takes {@code points} of wear off {@code e}'s most worn gear (by share of its durability); false when nothing is worn. */
    public static boolean mend(LivingEntity e, int points) {
        ItemStack worst = ItemStack.EMPTY;
        float most = 0;
        for (EquipmentSlot s : EquipmentSlot.values()) {
            ItemStack st = e.getItemBySlot(s);
            if (!st.isDamageableItem() || !st.isDamaged()) continue;
            float share = st.getDamageValue() / (float) st.getMaxDamage();
            if (share > most) { most = share; worst = st; }
        }
        if (worst.isEmpty()) return false;
        worst.setDamageValue(Math.max(0, worst.getDamageValue() - points));
        return true;
    }
}
