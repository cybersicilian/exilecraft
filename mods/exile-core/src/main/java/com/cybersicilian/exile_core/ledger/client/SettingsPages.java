package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.InkLine.head;
import static com.cybersicilian.exile_core.ledger.client.InkLine.opt;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.sounds.SoundSource;

/**
 * The back of the Ledger: the game's settings, written on its last pages (Ian, 2026-12-01: "full skeuomorphize the
 * settings page ... an extension of the Journal"; 2026-12-04: "skeumorphize fully the settings page as part of my
 * journal"). Nine spreads in the Settings chapter: Sound, Sight, Video, Packs, Keys, Chat, Comfort, Extras and Game.
 * Every option is the game's own {@link net.minecraft.client.OptionInstance} (or Sodium's, or the pack's client configs,
 * wrapped as one) written by {@link OptionInk} through {@link InkFlow}; the key bindings are {@link KeysPage}, the video
 * leaves {@link VideoSpread}, resource packs {@link PacksPage}, difficulty, skin and language {@link GamePage}. Nothing
 * leaves the book but a shader pack's own option menus. The pause menu's and the title screen's Options open here
 * ({@link LedgerClient}).
 */
final class SettingsPages {
    private final OptionInk ink = new OptionInk();
    private final InkFlow flow = new InkFlow(ink, this::reread);
    private final KeysPage keys = new KeysPage();
    private final VideoSpread video = new VideoSpread(flow, ink);
    private final PacksPage packs = new PacksPage();
    private final GamePage game = new GamePage(flow);
    /** The pack's client configs as lines, read when the Extras spread opens. */
    private List<InkLine> extras;

    /** A page turn: options are read afresh, a half-chosen key binding is dropped and packs moved are put in. */
    void turned() {
        reread();
        keys.leave();
        video.turned();
        game.turned();
        packs.apply();
    }

    /** The book closes: packs moved are put in. */
    void closed() { packs.apply(); }

    private void reread() {
        ink.reset();
        extras = null;
        video.reread();
    }

    void draw(LedgerCtx c, LedgerScreen.Spread s) {
        ink.spots.clear();
        Options o = Minecraft.getInstance().options;
        switch (s) {
            case SOUND -> {
                List<InkLine> left = new ArrayList<>(List.of(head("sound"), opt(o.getSoundSourceOptionInstance(SoundSource.MASTER))));
                List<InkLine> right = new ArrayList<>(List.of(head("sound_more")));
                SoundSource[] all = SoundSource.values();
                for (int i = 1; i < all.length; i++) (i <= 5 ? left : right).add(opt(o.getSoundSourceOptionInstance(all[i])));
                right.addAll(List.of(opt(o.showSubtitles()), opt(o.directionalAudio()), opt(o.soundDevice())));
                spread(c, left, right);
            }
            case SIGHT -> spread(c,
                    List.of(head("sight"), new InkLine.Profile(), opt(o.renderDistance()), opt(o.simulationDistance()), opt(o.fov()),
                            opt(o.gamma()), opt(o.framerateLimit()), opt(o.guiScale()), opt(o.enableVsync()), opt(o.fullscreen())),
                    List.of(head("sight_more"), opt(o.graphicsMode()), opt(o.particles()), opt(o.cloudStatus()), opt(o.ambientOcclusion()),
                            opt(o.entityShadows()), opt(o.bobView()), opt(o.attackIndicator())));
            case VIDEO -> video.draw(c);
            case PACKS -> packs.draw(c);
            case KEYS -> {
                flow.write(c, c.lx(), c.top(), List.of(head("mouse"), opt(o.sensitivity()), opt(o.mouseWheelSensitivity()),
                        opt(o.invertYMouse()), opt(o.discreteMouseScroll()), opt(o.rawMouseInput()), opt(o.toggleCrouch()),
                        opt(o.toggleSprint()), opt(o.autoJump()), opt(o.operatorItemsTab()), opt(o.touchscreen())), 0);
                keys.draw(c, c.rx());
            }
            case CHAT -> spread(c,
                    List.of(head("chat"), opt(o.chatVisibility()), opt(o.chatColors()), opt(o.chatLinks()), opt(o.chatLinksPrompt()),
                            opt(o.autoSuggestions()), opt(o.hideMatchedNames()), opt(o.onlyShowSecureChat()), opt(o.reducedDebugInfo()),
                            opt(o.narrator()), opt(o.chatOpacity()), opt(o.textBackgroundOpacity())),
                    List.of(head("chat_layout"), opt(o.chatScale()), opt(o.chatLineSpacing()), opt(o.chatDelay()), opt(o.chatWidth()),
                            opt(o.chatHeightFocused()), opt(o.chatHeightUnfocused()), opt(o.backgroundForChatOnly())));
            case COMFORT -> spread(c,
                    List.of(head("comfort"), opt(o.highContrast()), opt(o.hideLightningFlash()), opt(o.darkMojangStudiosBackground()),
                            opt(o.hideSplashTexts()), opt(o.narratorHotkey()), opt(o.darknessEffectScale()), opt(o.damageTiltStrength()),
                            opt(o.screenEffectScale()), opt(o.fovEffectScale())),
                    List.of(head("comfort_more"), opt(o.menuBackgroundBlurriness()), opt(o.notificationDisplayTime()), opt(o.glintSpeed()),
                            opt(o.glintStrength()), opt(o.panoramaSpeed()), opt(o.showAutosaveIndicator())));
            case EXTRAS -> {
                if (extras == null) {
                    extras = new ArrayList<>(List.of(head("extras")));
                    extras.addAll(ConfigInk.lines());
                }
                flow.write(c, c.rx(), c.top(), extras, flow.write(c, c.lx(), c.top(), extras, 0));
            }
            case GAME -> game.draw(c);
            default -> { }
        }
    }

    /** One list on each page. */
    private void spread(LedgerCtx c, List<InkLine> left, List<InkLine> right) {
        flow.write(c, c.lx(), c.top(), left, 0);
        flow.write(c, c.rx(), c.top(), right, 0);
    }

    // ---- Input, handed on by the book --------------------------------------------------------------------------

    boolean mouseClicked(LedgerScreen.Spread s, double mx, double my, int button) {
        if (s == LedgerScreen.Spread.KEYS && keys.click(mx, my, button)) return true;
        return ink.click(mx, my, button);
    }

    boolean mouseDragged(double mx, double my, double dx, double dy) { return ink.drag(mx, my, dx, dy); }

    boolean mouseReleased(double mx, double my) { return ink.release(mx, my); }

    /** The search line of the page that has one (the keys, the languages); null on the others. */
    ListSearch<?> search(LedgerScreen.Spread s) {
        return switch (s) {
            case KEYS -> keys.search;
            case GAME -> game.search;
            default -> null;
        };
    }

    boolean keyPressed(LedgerScreen.Spread s, int keyCode, int scanCode) {
        return s == LedgerScreen.Spread.KEYS && keys.keyPressed(keyCode, scanCode);
    }

    boolean keyReleased(LedgerScreen.Spread s, int keyCode, int scanCode) {
        return s == LedgerScreen.Spread.KEYS && keys.keyReleased(keyCode, scanCode);
    }

    boolean charTyped(LedgerScreen.Spread s) { return s == LedgerScreen.Spread.KEYS && keys.charTyped(); }
}
