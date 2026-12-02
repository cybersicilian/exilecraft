package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile_core.character.CharacterNet;
import com.cybersicilian.exile_core.look.client.LookBaker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The character screens on the client (docs/characters.md): the pause menu's Sleepers button, the server's views, and
 * the look kit that built looks are drawn from.
 */
public final class CharacterClient {
    /** Whether sleepers hand over anywhere here; if not, only at their place (a Wake Hall pod), which opens the register. */
    private static boolean anywhere = true;

    private CharacterClient() {}

    public static void rules(CharacterNet.Rules rules) { anywhere = rules.anywhere(); }

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(CharacterClient::onPause);
        modBus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener(LookKitLoader.INSTANCE));
        LookBaker.init();
        CharacterSenses.init();
    }

    /** In a world where sleepers hand over anywhere, the pause menu carries their register in its top-left corner. */
    private static void onPause(ScreenEvent.Init.Post e) {
        if (!anywhere || !(e.getScreen() instanceof PauseScreen pause) || !pause.showsPauseMenu()
                || Minecraft.getInstance().player == null) return;
        e.addListener(Button.builder(Component.translatable("exile_core.sleepers.button"),
                b -> PacketDistributor.sendToServer(new CharacterNet.Ask(false))).bounds(6, 6, 90, 20).build());
    }

    public static void open(CharacterNet.CreationView view) {
        Minecraft.getInstance().setScreen(new CreationScreen(view));
    }

    public static void open(CharacterNet.RegisterView view) {
        Minecraft.getInstance().setScreen(new RegisterScreen(view));
    }
}
