package com.cybersicilian.exile_frontier.boss.dreadqueen;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_frontier.registry.LoreItem;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Seal of the Seneschal (docs/bosses/29-dread-queen.md § Summon and arena; #3113): the signet she kept the king's
 * seals with, found in the Hall of Standards' treasury and never crafted. Pressed into the seat of the empty throne
 * ({@link HallOfStandards#isSeat}), it calls the Dread Queen: the block throne gives way to her own, she is seated on
 * the dais, and her riders come in from the four stable doors. One seal a call. A fight left unfinished puts the seal
 * back on the seat ({@code DreadQueenEntity.resetIfEmpty}); a kill spends it.
 */
public class SealOfTheSeneschalItem extends LoreItem {
    public SealOfTheSeneschalItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        Player player = context.getPlayer();
        BlockPos seat = context.getClickedPos();
        if (!HallOfStandards.isSeat(level, seat)) {
            if (player instanceof ServerPlayer sp) {
                sp.playNotifySound(SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.6F, 0.8F);
                Cue.no(sp, Why.PLACE);
            }
            return InteractionResult.FAIL;
        }
        if (!level.getEntitiesOfClass(DreadQueenEntity.class, new AABB(seat).inflate(DreadQueenEntity.PRESENT)).isEmpty()) {
            return InteractionResult.FAIL; // she is already seated
        }
        if (call(level, player, seat) == null) return InteractionResult.FAIL;
        context.getItemInHand().consume(1, player);
        return InteractionResult.CONSUME;
    }

    /**
     * The summon's own half: the empty throne's blocks give way (noted, so a reset sets them back), she is seated on
     * the seat facing the door, and her reveal plays. Null if no queen could be made.
     */
    public static @Nullable DreadQueenEntity call(ServerLevel level, @Nullable Player caller, BlockPos seat) {
        DreadQueenEntity queen = FrontierRegistries.DREAD_QUEEN.get().create(level);
        if (queen == null) return null;
        FightBlocks throne = new FightBlocks(HallOfStandards.throne(seat));
        throne.take(level);
        throne.clear(level);
        Vec3 at = Vec3.atBottomCenterOf(seat.above());
        queen.moveTo(at.x, at.y, at.z, -90.0F, 0.0F); // the empty throne faces east, down the hall to the main door
        queen.setYHeadRot(-90.0F);
        queen.setCentre(seat.above());
        queen.sealedAt(seat, throne);
        queen.setPersistenceRequired();
        if (caller != null && !caller.isCreative() && !caller.isSpectator()) queen.setTarget(caller);
        level.addFreshEntity(queen);
        queen.reveal();
        level.sendParticles(DreadQueenRig.fx(DreadQueenRig.P_ASH), at.x, at.y + 1.5, at.z, 60, 1.0, 1.5, 1.0, 0.03);
        BossSound.play(level, at, "entity.dread_queen.rise", 3.0F, 1.0F);
        level.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.dread_queen.summoned"), false);
        return queen;
    }
}
