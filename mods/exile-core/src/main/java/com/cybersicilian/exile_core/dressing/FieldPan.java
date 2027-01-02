package com.cybersicilian.exile_core.dressing;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** A portable sample wash. Standing at a stream costs recovery but needs no installation. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class FieldPan {
    public static final ResourceLocation MESH = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "riddle_mesh");

    private FieldPan() {}

    @SubscribeEvent
    public static void pan(PlayerInteractEvent.RightClickItem event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)
                || !NicheActs.real(player) || player.isSpectator() || !player.isShiftKeyDown()) return;
        var mesh = player.getMainHandItem();
        var grade = SifterMesh.held(mesh);
        if (grade == null || player.getCooldowns().isOnCooldown(mesh.getItem())) return;
        var level = player.serverLevel();
        if (!level.getFluidState(player.blockPosition()).is(FluidTags.WATER)) return;
        ItemStack feed = player.getOffhandItem();
        ItemStack sample = grade.sample(OreDressing.handWashed(level, feed));
        if (sample.isEmpty()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!player.getAbilities().instabuild) {
            if (!ExileXp.of(player).calories().trySpend(2)) {
                Cue.spent(player);
                return;
            }
            feed.shrink(1);
        }
        for (var other : SifterMesh.values())
            net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(other.id)
                    .ifPresent(item -> player.getCooldowns().addCooldown(item, grade.ticks));
        Beats.beat(player, WorkBeat.ROCK, "field");
        player.getInventory().placeItemBackInInventory(sample);
        level.sendParticles(ParticleTypes.SPLASH, player.getX(), player.getY() + .6, player.getZ(), 12, .2, .1, .2, .03);
        level.playSound(null, player.blockPosition(), SoundEvents.BOAT_PADDLE_WATER, SoundSource.PLAYERS, .6f, 1.2f);
    }
}
