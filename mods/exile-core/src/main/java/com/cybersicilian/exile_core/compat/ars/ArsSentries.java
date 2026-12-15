package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile_core.spellcraft.deck.Sentries;
import com.hollingsworth.arsnouveau.api.util.SourceUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Ars half of {@link Sentries} (#3398): a sentry (Ars' spell turret) pays for its deck's casts in Source from the
 * jars in reach, 1 Source a Resonance, as the turret's own cast draws on them; and the sentry caster's Ars pool is
 * mirrored to its bar around each cast, since a fake player gets no tick ({@link ArsSpellcraft#mirror}). The turret's
 * pulse reaches the deck through {@code mixin/compat/ars/SentryDeckMixin}.
 */
final class ArsSentries implements Sentries.Bank {
    /** How far a sentry looks for jars, in blocks: the turret's own reach in Ars. */
    static final int JAR_REACH = 10;

    @Override
    public boolean pay(ServerLevel level, BlockPos at, int amount) {
        return amount <= 0 || SourceUtil.takeSourceMultipleWithParticles(at, level, JAR_REACH, amount) != null;
    }

    @Override
    public void settle(ServerPlayer caster) {
        ArsSpellcraft.mirror(caster);
    }
}
