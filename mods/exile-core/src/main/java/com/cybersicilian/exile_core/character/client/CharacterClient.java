package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile_core.character.CharacterNet;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.look.client.LookBaker;
import com.cybersicilian.exile_core.look.client.Shapes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The character screens on the client (docs/characters.md): the pause menu's Sleepers button, the server's views, and
 * the look kit and shapes that built looks are drawn from.
 */
public final class CharacterClient {
    /** Whether sleepers hand over anywhere here; if not, only at their place (a Wake Hall pod), which opens the register. */
    private static boolean anywhere = true;

    private CharacterClient() {}

    public static void rules(CharacterNet.Rules rules) { anywhere = rules.anywhere(); }

    public static void init(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(CharacterClient::onPause);
        NeoForge.EVENT_BUS.addListener(CharacterClient::smoke);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> KnownFaces.forget());
        modBus.addListener((RegisterClientReloadListenersEvent e) -> {
            e.registerReloadListener(LookKitLoader.INSTANCE);
            e.registerReloadListener(Shapes.INSTANCE);
        });
        modBus.addListener((EntityRenderersEvent.AddLayers e) -> {
            for (PlayerSkin.Model model : e.getSkins()) {
                if (e.getSkin(model) instanceof PlayerRenderer r) r.addLayer(new FeatureLayer(r));
            }
        });
        LookBaker.init();
        CharacterSenses.init();
    }

    private static void smoke(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level == null || level.getGameTime() % 8 != 0) return;
        for (var player : level.players()) {
            if (player.isInvisible() || !player.hasData(Characters.DATA.get())
                    || !player.getData(Characters.DATA).species().equals("smokeborn")) continue;
            var random = level.random;
            level.addParticle(ParticleTypes.SMOKE, player.getX() + (random.nextDouble() - 0.5) * 0.45,
                    player.getY() + player.getBbHeight() * (0.55 + random.nextDouble() * 0.35),
                    player.getZ() + (random.nextDouble() - 0.5) * 0.45, 0, 0.01, 0);
        }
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

    public static void open(CharacterNet.LookView view) {
        Minecraft.getInstance().setScreen(new LookScreen(view));
    }

    public static void open(CharacterNet.RegisterView view) {
        Minecraft.getInstance().setScreen(new RegisterScreen(view));
    }
}
