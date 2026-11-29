package com.cybersicilian.exile_core.implant;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.implant.ImplantSpec;
import com.cybersicilian.exile_core.body.ExileBody;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
        player.displayClientMessage(Component.translatable(fitted ? "exile_core.implant.frame_fitted" : "exile_core.implant.frame_already"), true);
        return fitted;
    }

    private static boolean install(ServerPlayer player, ImplantSpec spec) {
        Component name = BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(spec.item())).getDescription();
        BodyPart part = Implants.placement(player, spec).orElse(null);
        if (part == null) {
            boolean fitsSomewhere = java.util.Arrays.stream(BodyPart.values()).anyMatch(spec::accepts);
            player.displayClientMessage(Component.translatable(fitsSomewhere ? "exile_core.implant.no_room" : "exile_core.implant.no_part", name), true);
            return false;
        }
        Implants.install(player, part, spec);
        player.displayClientMessage(Component.translatable("exile_core.implant.installed", name, ExileBody.name(part)), true);
        return true;
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0) Implants.apply(p);
    }

    /** A new login or respawn entity has no transient modifiers yet; write them without waiting a second. */
    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) Implants.apply(p);
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) Implants.apply(p);
    }
}
