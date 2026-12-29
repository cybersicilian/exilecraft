package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.progress.WorkEvidence;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.keeping.ChunkKeeping;
import com.cybersicilian.exile_commons.town.Settlement;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * Binds the chunk it's used in to the nearest town that trusts you. The town keeps it loaded while you pay
 * the daily upkeep from your account there (and, once townspeople walk the world, while its keeper stays).
 */
public class OutpostDeedItem extends Item {
    /** How far from a town an outpost may be. */
    public static final double MAX_DISTANCE = 2048;

    public OutpostDeedItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || !(ctx.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
        }
        SettlementData data = SettlementData.get(level.getServer());
        Optional<SettlementData.Town> found = data.nearest(level, ctx.getClickedPos(), MAX_DISTANCE);
        if (found.isEmpty()) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) Cue.no(sp, ctx.getClickedPos(), Why.PLACE);
            return InteractionResult.FAIL;
        }
        Settlement s = found.get().settlement;
        boolean scribe = s.people.stream().anyMatch(p -> "scribe".equals(p.profession));
        if (!ChunkKeeping.canBindDeed(s.tier, s.standing(Characters.id(player)), scribe)) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) Cue.no(sp, ctx.getClickedPos(), Why.TURNED);   // the town won't seal it for you yet
            return InteractionResult.FAIL;
        }
        ChunkKeeping.Claim claim = new ChunkKeeping.Claim(UUID.randomUUID(), s.id, Characters.id(player), true,
                SectionPos.blockToSectionCoord(ctx.getClickedPos().getX()),
                SectionPos.blockToSectionCoord(ctx.getClickedPos().getZ()),
                s.tier.outpostKeepRadius, level.getServer().overworld().getDayTime() / 24000L);
        // Until the townsperson entity lands, the keeper counts as present.
        claim.keeperPresent = true;
        data.addClaim(claim, level.dimension().location().toString());
        Keeping.apply(level, claim, true);
        ctx.getItemInHand().shrink(1);
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) WorkEvidence.credit(sp, "outpost");
        // sealed: wax pressed on the deed (its fee and town show on the claim's tooltip in the town's ledger)
        level.playSound(null, ctx.getClickedPos(), net.minecraft.sounds.SoundEvents.BOOK_PUT, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 0.8f);
        Cue.done(level, ctx.getClickedPos());
        return InteractionResult.CONSUME;
    }
}
