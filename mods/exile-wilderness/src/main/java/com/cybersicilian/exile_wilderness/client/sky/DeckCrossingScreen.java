package com.cybersicilian.exile_wilderness.client.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.sky.Welkin;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionTransitionScreenEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * The terrain screen between the overworld and the Welkin. Inside the cloud it never opens (docs/welkin.md, "The
 * crossing"): the same terrain stands on both sides, held keys stay held, and the far side's chunks are ready before
 * the player arrives ({@code SkyCrossing.ready}). The window runs from where the fog starts to close to where it is
 * open again, so a fast flyer who overshoots the crossing still skips it. Any other way between the two (a command, a
 * teleport) shows it as usual.
 */
public final class DeckCrossingScreen extends ReceivingLevelScreen {
    private DeckCrossingScreen(BooleanSupplier received, Reason reason) {
        super(received, reason);
    }

    @EventBusSubscriber(modid = ExileWilderness.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Registration {
        @SubscribeEvent
        static void register(RegisterDimensionTransitionScreenEvent event) {
            event.registerConditionalEffect(Welkin.LEVEL, Level.OVERWORLD, DeckCrossingScreen::new);
            event.registerConditionalEffect(Level.OVERWORLD, Welkin.LEVEL, DeckCrossingScreen::new);
        }
    }

    @EventBusSubscriber(modid = ExileWilderness.MODID, value = Dist.CLIENT)
    public static final class Skip {
        /** Both screens of a crossing open while the player is still the old one, at the height it crossed. */
        @SubscribeEvent
        static void opening(ScreenEvent.Opening event) {
            var player = Minecraft.getInstance().player;
            if (event.getNewScreen() instanceof DeckCrossingScreen && player != null
                    && player.getY() > Welkin.FOG_BELOW && player.getY() < Welkin.FOG_ABOVE) {
                event.setCanceled(true);
            }
        }
    }
}
