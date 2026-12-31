package com.cybersicilian.exile_core.hints;

import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The triggers Exile Core fires for first-steps hints; see {@link ExileHints}. */
public final class HintEvents {
    /** How often the world-state triggers (night, hunger) are checked, in ticks. */
    private static final int POLL = 100;
    /** How often the crosshair is read for the {@code look} trigger, in ticks, while a look hint is unseen. */
    private static final int LOOK = 10;

    @SubscribeEvent
    public void onPickup(ItemEntityPickupEvent.Post event) {
        if (event.getPlayer() instanceof ServerPlayer player) {
            ExileHints.fire(player, "pickup", event.getOriginalStack());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlace(BlockEvent.EntityPlaceEvent event) {
        // A harvest permission check presents the ripe crop already standing there.
        if (event.getBlockSnapshot().getState() == event.getPlacedBlock()) return;
        if (event.getEntity() instanceof ServerPlayer player) {
            ExileHints.fire(player, "place", event.getPlacedBlock(), event.getPos());
        }
    }

    @SubscribeEvent
    public void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.getCrafting().isEmpty()) {
            ExileHints.fire(player, "craft", event.getCrafting());
        }
    }

    @SubscribeEvent
    public void onEat(LivingEntityUseItemEvent.Finish event) {
        ItemStack used = event.getItem();
        if (event.getEntity() instanceof ServerPlayer player && used.has(DataComponents.FOOD)) {
            ExileHints.fire(player, "eat", used);
        }
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!event.isEndConquered() && event.getEntity() instanceof ServerPlayer player) {
            ExileHints.fire(player, "respawn", (String) null);
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ExileHints.forget(event.getEntity().getUUID());
    }

    /** The first time the crosshair rests on a block within reach: the encounter with a thing found in the world. */
    private static void look(ServerPlayer player) {
        if (!ExileHints.wants(player, "look")
                && !com.cybersicilian.exile_core.progress.ProgressTriggers.listens(player, "look")) return;
        if (!(player.pick(player.blockInteractionRange(), 1f, false) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return;
        BlockState state = player.level().getBlockState(hit.getBlockPos());
        if (!state.isAir()) ExileHints.fire(player, "look", state, hit.getBlockPos());
    }

    /**
     * The first time the crosshair rests on a creature or vehicle within reach ({@code look_entity}): a cart's how-to
     * stands by the cart.
     */
    private static void lookAtEntity(ServerPlayer player) {
        if (!ExileHints.wants(player, "look_entity")) return;
        double reach = player.entityInteractionRange();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1f).scale(reach));
        AABB sweep = player.getBoundingBox().expandTowards(player.getViewVector(1f).scale(reach)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, sweep, e -> !e.isSpectator() && e.isPickable(), reach * reach);
        if (hit != null) ExileHints.fire(player, "look_entity", hit.getEntity());
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ExileHints.tick(player);
        if ((player.tickCount + player.getId()) % 100 == 0) LoadingTopics.sync(player);
        if (player.tickCount % LOOK == 0 && !player.isSpectator()) {
            look(player);
            lookAtEntity(player);
        }
        if (player.tickCount % POLL != 0 || player.isSpectator()) return;
        Level level = player.level();
        if (level.dimension() == Level.OVERWORLD && level.isNight() && (ExileHints.wants(player, "night")
                || com.cybersicilian.exile_core.progress.ProgressTriggers.listens(player, "night"))) {
            ExileHints.fire(player, "night", (String) null);
        }
        if (!player.isCreative() && (ExileHints.wants(player, "hungry")
                || com.cybersicilian.exile_core.progress.ProgressTriggers.listens(player, "hungry"))
                && ExileXp.of(player).calories().fraction() < ExileHints.hungryBelow()) {
            ExileHints.fire(player, "hungry", (String) null);
        }
    }
}
