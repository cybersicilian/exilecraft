package com.cybersicilian.exile_core.critters;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Gilt (#488): a brush drawn over a living gilded critter, as over an armadillo, lifts a pinch of gilt, once a day
 * per critter. Gilt is the Alchemy bench's Gilded finish, which shares a draught with everyone nearby. A jarred
 * critter can't be brushed, so a gilded critter kept alive is a source of gilt and a jarred one is a trophy.
 */
public final class GiltBrushing {
    /** Game time of the critter's last brushing, in its persistent data. */
    static final String LAST = ExileCore.MODID + ":gilt_brushed";
    /** One Minecraft day for the gilt to grow back. */
    public static final long EVERY_TICKS = 24_000L;
    /** What brushing an armadillo for a scute costs the brush. */
    static final int BRUSH_WEAR = 16;

    private GiltBrushing() {
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener(GiltBrushing::onInteract);
    }

    private static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (!e.getItemStack().is(Items.BRUSH) || !Gilding.isGilded(e.getTarget())) return; // a plain critter brushes as usual
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide()));
        if (!e.getLevel().isClientSide()) brush(e.getTarget(), e.getEntity(), e.getHand());
    }

    /** Brushes a gilded critter: drops a gilt and returns true, or knocks: its gilt hasn't grown back. */
    public static boolean brush(Entity critter, Player player, InteractionHand hand) {
        if (!Gilding.isGilded(critter)) return false;
        long now = critter.level().getGameTime();
        CompoundTag data = critter.getPersistentData();
        if (data.contains(LAST) && now - data.getLong(LAST) < EVERY_TICKS) {
            if (player instanceof ServerPlayer sp) Cue.no(sp, critter, Why.TIME);   // its gilt hasn't grown back
            return false;
        }
        data.putLong(LAST, now);
        critter.spawnAtLocation(new ItemStack(AlchemyRegistry.GILT.get()));
        critter.level().playSound(null, critter, SoundEvents.ARMADILLO_BRUSH, SoundSource.NEUTRAL, 1.0f, 1.0f);
        Beats.beat(player, WorkBeat.BRUSH, "husbandry");   // the body's beat (#2884)
        player.getItemInHand(hand).hurtAndBreak(BRUSH_WEAR, player, LivingEntity.getSlotForHand(hand));
        critter.gameEvent(GameEvent.ENTITY_INTERACT, player);
        return true;
    }
}
