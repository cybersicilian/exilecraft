package com.cybersicilian.terramity.client;

import com.cybersicilian.terramity.Terramity;
import com.cybersicilian.terramity.registry.PortEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Screen shake for {@link PortEffects}: each tick the camera jolts a random way. Trembling jolts up to
 * 0.05° × min(ticks left, 40) and fades as it runs out; tremor holds a steady 0.2°.
 */
@EventBusSubscriber(modid = Terramity.MOD_ID, value = Dist.CLIENT)
final class Shake {
    private Shake() {}

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || Minecraft.getInstance().isPaused()) return;
        float jolt = 0;
        MobEffectInstance trembling = player.getEffect(PortEffects.TREMBLING);
        if (trembling != null) jolt += 0.05F * Math.min(trembling.getDuration(), 40);
        if (player.hasEffect(PortEffects.TREMOR)) jolt += 0.2F;
        if (jolt == 0) return;
        RandomSource random = player.getRandom();
        player.setYRot(player.getYRot() + (random.nextBoolean() ? jolt : -jolt));
        player.setXRot(player.getXRot() + (random.nextBoolean() ? jolt : -jolt));
    }
}
