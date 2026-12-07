package com.cybersicilian.exile_core.bossfight.client;

import com.cybersicilian.exile_core.bossfight.BossFights;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * The death screen's side of a boss fight's respawn hold ({@link BossFights}): while it holds, the Respawn button is
 * off and reads "Respawn in 25 s", counting down; when the hold lifts it is the plain Respawn button again.
 */
public final class RespawnHoldClient {
    private static final String RESPAWN = "deathScreen.respawn";

    /** Ticks left on the hold. */
    private static int left;
    /** The death screen's Respawn button, while one is open. */
    private static @Nullable Button button;
    /** Whether the button shows the hold. */
    private static boolean shown;

    private RespawnHoldClient() {}

    public static void init() {
        BossFights.onClient(ticks -> left = ticks);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> left = 0);
    }

    private static void tick() {
        if (left > 0) left--;
        if (!(Minecraft.getInstance().screen instanceof DeathScreen death)) {
            button = null;
            return;
        }
        if (button == null || !death.children().contains(button)) { // a new screen, or the same one laid out again
            button = respawnButton(death);
            shown = false;
            if (button == null) return;
        }
        if (left > 0) {
            button.active = false;
            button.setMessage(Component.translatable("exile_core.boss_fight.respawn_in", (left + 19) / 20));
            shown = true;
        } else if (shown) {
            button.active = true;
            button.setMessage(Component.translatable(RESPAWN));
            shown = false;
        }
    }

    private static @Nullable Button respawnButton(DeathScreen death) {
        for (GuiEventListener child : death.children()) {
            if (child instanceof Button b && b.getMessage().getContents() instanceof TranslatableContents t
                    && t.getKey().equals(RESPAWN)) {
                return b;
            }
        }
        return null;
    }
}
