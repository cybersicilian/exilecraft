package com.cybersicilian.exile_core.vitals;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.stamina.Stamina;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A placed crystal's aura, like Terraria's Heart Lantern: every {@link Crystals#AURA_TICKS} ticks each player within
 * {@link Crystals#AURA_RADIUS} blocks takes a little of its pool back (Life knits limbs, Stamina refills, Mana
 * refills). One crystal of a kind counts per player, however many stand near.
 */
@KeepsState.Exempt("Keeps nothing: it only gives its aura to players near it.")
public class CrystalAura extends BlockEntity {
    public CrystalAura(BlockPos pos, BlockState state) { super(Crystals.AURA.get(), pos, state); }

    static void tick(Level level, BlockPos pos, BlockState state, CrystalAura aura) {
        long now = level.getGameTime();
        if ((now + pos.asLong()) % Crystals.AURA_TICKS != 0 || !(level instanceof ServerLevel sl)) return;
        if (!(state.getBlock() instanceof PlacedCrystal crystal)) return;
        double r2 = (double) Crystals.AURA_RADIUS * Crystals.AURA_RADIUS;
        boolean gave = false;
        for (ServerPlayer p : sl.players()) {
            if (p.isSpectator() || p.distanceToSqr(pos.getCenter()) > r2 || !Crystals.pulse(p, crystal.kind, now)) continue;
            switch (crystal.kind) {
                case LIFE -> ExileBody.knit(p, Crystals.AURA_HEAL);
                case STAMINA -> Stamina.restore(p, Crystals.AURA_STAMINA);
                case MANA -> Spellcraft.body().addMana(p, Crystals.AURA_MANA);
            }
            gave = true;
        }
        if (gave) sl.sendParticles(ParticleTypes.WAX_ON, pos.getX() + .5, pos.getY() + .6, pos.getZ() + .5, 2, .2, .2, .2, 0);
    }
}
