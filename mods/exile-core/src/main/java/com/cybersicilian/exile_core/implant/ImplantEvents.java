package com.cybersicilian.exile_core.implant;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.ImplantSpec;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Using an implant item fits it (UI rule: worn items are equipped by using them; no menus), using the frame fits the
 * frame, and once a second the installed implants are rewritten for the parts' current health. Any item with an
 * {@link ImplantTable} entry works, whichever mod it comes from.
 */
public final class ImplantEvents {
    @SubscribeEvent
    public void onUse(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack stack = event.getItemStack();
        boolean frame = stack.is(ImplantInit.IMPLANT_FRAME.get());
        ImplantSpec spec = frame ? null : ImplantTable.INSTANCE.spec(stack);
        if (!frame && spec == null) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (player.getCooldowns().isOnCooldown(stack.getItem())) return;
        boolean done = frame ? fitFrame(player) : install(player, spec);
        if (!done) return;
        if (!player.getAbilities().instabuild) stack.shrink(1);
        player.getCooldowns().addCooldown(stack.getItem(), ImplantSettings.cooldownTicks());
    }

    private static boolean fitFrame(ServerPlayer player) {
        boolean fitted = Implants.fitFrame(player);
        if (fitted) player.playNotifySound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 0.8f, 1.2f);
        else Cue.no(player, Why.DONE);   // a frame is already fitted
        return fitted;
    }

    private static boolean install(ServerPlayer player, ImplantSpec spec) {
        BodyPart part = Implants.placement(player, spec).orElse(null);
        if (part == null) {
            Cue.no(player, Why.FULL);   // no free place on the body (or none it fits); the body figure in the Ledger shows which
            return false;
        }
        Implants.install(player, part, spec);
        Cue.done(player.serverLevel(), player.blockPosition());   // installed: the body figure shows where
        return true;
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0) {
            Implants.apply(p);
            Implants.framePool(p);   // the frame's pool slots (#2968)
            CelestechImplants.tick(p);   // CelesTech's implants weaken with a hurt limb too (#939)
            Implants.settleUses(p);   // Cybernetics for an implant used this second (#3017)
        }
    }

    /** A new login or respawn entity has no transient modifiers yet; write them without waiting a second. */
    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            Implants.apply(p);
            Implants.framePool(p);
        }
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            Implants.apply(p);
            Implants.framePool(p);
        }
    }
}
