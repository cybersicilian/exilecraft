package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile_core.client.perf.PerfClient;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.client.gui.ModListScreen;

/**
 * The back of the Ledger: the game's settings, written on its last pages (Ian, 2026-12-01: "full skeuomorphize the
 * settings page ... an extension of the Journal"). Five spreads, each with its own bookmark: Sound, Sight, Keys, Chat
 * and Comfort. Every option is the game's own {@link OptionInstance}, written by {@link OptionInk}; the key bindings
 * are {@link KeysPage}. What a page cannot hold (Sodium's every video setting, shaders, language, skins, mods, and
 * the rest of the vanilla options screen) is a pencilled cross-reference that opens that screen, and closing it
 * comes back to the book. The pause menu's Options opens here ({@link LedgerClient}).
 */
final class SettingsPages {
    /** What a page lists: a heading, an option, the graphics profile, or a cross-reference to another screen. */
    private sealed interface Entry permits Head, Opt, Profile, Link {}

    private record Head(String key) implements Entry {}

    private record Opt(OptionInstance<?> option) implements Entry {}

    private record Profile() implements Entry {}

    private record Link(String key, Function<Screen, Screen> to) implements Entry {}

    private final OptionInk ink = new OptionInk();
    private final KeysPage keys = new KeysPage();
    private final List<Runnable> clicks = new ArrayList<>();
    private final List<int[]> clickAt = new ArrayList<>();

    /** A page turn: options are read afresh and a half-chosen key binding is dropped. */
    void turned() {
        ink.reset();
        keys.leave();
    }

    void draw(LedgerCtx c, LedgerScreen.Spread s) {
        ink.spots.clear();
        clicks.clear();
        clickAt.clear();
        Options o = Minecraft.getInstance().options;
        switch (s) {
            case SOUND -> {
                List<Entry> left = new ArrayList<>(List.of(new Head("sound"), opt(o.getSoundSourceOptionInstance(SoundSource.MASTER))));
                List<Entry> right = new ArrayList<>(List.of(new Head("sound_more")));
                SoundSource[] all = SoundSource.values();
                for (int i = 1; i < all.length; i++) (i <= 5 ? left : right).add(opt(o.getSoundSourceOptionInstance(all[i])));
                right.addAll(List.of(opt(o.showSubtitles()), opt(o.directionalAudio()), opt(o.soundDevice())));
                page(c, c.lx(), left);
                page(c, c.rx(), right);
            }
            case SIGHT -> {
                page(c, c.lx(), List.of(new Head("sight"), new Profile(), opt(o.renderDistance()), opt(o.simulationDistance()),
                        opt(o.fov()), opt(o.gamma()), opt(o.framerateLimit()), opt(o.guiScale()), opt(o.enableVsync()), opt(o.fullscreen())));
                List<Entry> right = new ArrayList<>(List.of(new Head("sight_more"), opt(o.graphicsMode()), opt(o.particles()),
                        opt(o.cloudStatus()), opt(o.ambientOcclusion()), opt(o.entityShadows()), opt(o.bobView()),
                        opt(o.attackIndicator()), new Link("video_all", PerfClient::videoScreen)));
                if (PerfClient.hasShaders()) right.add(new Link("shaders", PerfClient::shadersScreen));
                page(c, c.rx(), right);
            }
            case KEYS -> {
                page(c, c.lx(), List.of(new Head("mouse"), opt(o.sensitivity()), opt(o.mouseWheelSensitivity()), opt(o.invertYMouse()),
                        opt(o.discreteMouseScroll()), opt(o.rawMouseInput()), opt(o.toggleCrouch()), opt(o.toggleSprint()),
                        opt(o.autoJump()), opt(o.operatorItemsTab())));
                keys.draw(c, c.rx());
            }
            case CHAT -> {
                page(c, c.lx(), List.of(new Head("chat"), opt(o.chatVisibility()), opt(o.chatColors()), opt(o.chatLinks()),
                        opt(o.chatLinksPrompt()), opt(o.autoSuggestions()), opt(o.hideMatchedNames()), opt(o.onlyShowSecureChat()),
                        opt(o.reducedDebugInfo()), opt(o.narrator()), opt(o.chatOpacity()), opt(o.textBackgroundOpacity())));
                page(c, c.rx(), List.of(new Head("chat_layout"), opt(o.chatScale()), opt(o.chatLineSpacing()), opt(o.chatDelay()),
                        opt(o.chatWidth()), opt(o.chatHeightFocused()), opt(o.chatHeightUnfocused()), opt(o.backgroundForChatOnly())));
            }
            case COMFORT -> {
                page(c, c.lx(), List.of(new Head("comfort"), opt(o.highContrast()), opt(o.hideLightningFlash()),
                        opt(o.darkMojangStudiosBackground()), opt(o.hideSplashTexts()), opt(o.narratorHotkey()),
                        opt(o.darknessEffectScale()), opt(o.damageTiltStrength()), opt(o.screenEffectScale()), opt(o.fovEffectScale())));
                page(c, c.rx(), List.of(new Head("comfort_more"), opt(o.menuBackgroundBlurriness()), opt(o.notificationDisplayTime()),
                        opt(o.glintSpeed()), opt(o.glintStrength()), opt(o.panoramaSpeed()),
                        new Link("language", p -> new LanguageSelectScreen(p, o, Minecraft.getInstance().getLanguageManager())),
                        new Link("skin", p -> new SkinCustomizationScreen(p, o)), new Link("mods", ModListScreen::new),
                        new Link("everything", p -> new OptionsScreen(p, o))));
            }
            default -> { }
        }
    }

    private static Entry opt(OptionInstance<?> o) { return new Opt(o); }

    /** Writes a page's entries down from its top; what does not fit is left off (each list is sized to fit). */
    private void page(LedgerCtx c, int x, List<Entry> entries) {
        int y = c.top();
        for (Entry e : entries) {
            int h = e instanceof Opt(OptionInstance<?> op) ? ink.height(op) : e instanceof Profile ? 22 : e instanceof Head ? 18 : 11;
            if (y + h > c.bottom() + 2) break;
            switch (e) {
                case Head(String key) -> {
                    if (y == c.top()) {
                        c.header(tr("settings." + key), x);
                        y += 21;
                    } else {
                        c.text(tr("settings." + key), x, y + 2, FADED);
                        y += 13;
                    }
                }
                case Opt(OptionInstance<?> op) -> y = ink.draw(c, op, x, y, LedgerCtx.w());
                case Profile() -> y = profile(c, x, y);
                case Link(String key, Function<Screen, Screen> to) -> {
                    Component text = tr("settings.link." + key);
                    boolean hover = c.mouseX() >= x && c.mouseX() < x + c.font().width(text) && c.mouseY() >= y - 1 && c.mouseY() < y + 9;
                    c.text(text, x, y, hover ? GOLD : RED_INK);
                    click(x, y - 1, c.font().width(text), 10, () -> open(to));
                    c.hot().add(x, y - 1, c.font().width(text), 10, null, List.of(tr("settings.link." + key + ".tip")));
                    y += 11;
                }
            }
        }
    }

    /** Exile's graphics profile: one word circled in ink among Auto, Low, Medium, High and Ultra. */
    private int profile(LedgerCtx c, int x, int y) {
        c.text(Component.translatable("exile_core.graphics.option"), x, y, INK);
        int wx = x;
        y += 11;
        for (PerfClient.Choice ch : PerfClient.Choice.values()) {
            String id = ch.name().toLowerCase(java.util.Locale.ROOT);
            Component word = Component.translatable(ch == PerfClient.Choice.AUTO ? "exile_core.graphics.choice.auto" : "exile_core.graphics.tier." + id);
            int w = c.font().width(word);
            boolean on = PerfClient.choice() == ch;
            boolean hover = c.mouseX() >= wx - 1 && c.mouseX() < wx + w + 1 && c.mouseY() >= y - 2 && c.mouseY() < y + 9;
            if (on) {   // circled
                c.g().fill(wx - 2, y - 2, wx + w + 1, y - 1, RED_INK);
                c.g().fill(wx - 2, y + 8, wx + w + 1, y + 9, RED_INK);
                c.g().fill(wx - 2, y - 1, wx - 1, y + 8, RED_INK);
                c.g().fill(wx + w, y - 1, wx + w + 1, y + 8, RED_INK);
            }
            c.text(word, wx, y, on ? RED_INK : hover ? GOLD : FADED);
            List<Component> tip = new ArrayList<>(List.of(tr("settings.profile_tip." + (ch == PerfClient.Choice.AUTO ? "auto" : "tier"),
                    Component.translatable("exile_core.graphics.tier." + PerfClient.tier().id()))));
            tip.add(Component.translatable("exile_core.graphics.tooltip." + id).copy().withStyle(ChatFormatting.GRAY));
            c.hot().add(wx - 1, y - 2, w + 2, 11, null, tip);
            click(wx - 1, y - 2, w + 2, 11, () -> {
                PerfClient.choose(ch);
                ink.reset();
            });
            wx += w + 4;
        }
        return y + 11;
    }

    private void click(int x, int y, int w, int h, Runnable r) {
        clickAt.add(new int[] {x, y, w, h});
        clicks.add(r);
    }

    private static void open(Function<Screen, Screen> to) {
        Minecraft mc = Minecraft.getInstance();
        Screen next = to.apply(mc.screen);
        if (next != null) mc.setScreen(next);
    }

    // ---- Input, handed on by the book --------------------------------------------------------------------------

    boolean mouseClicked(LedgerScreen.Spread s, double mx, double my, int button) {
        if (s == LedgerScreen.Spread.KEYS && keys.click(mx, my, button)) return true;
        if (ink.click(mx, my, button)) return true;
        for (int i = 0; i < clicks.size(); i++) {
            int[] r = clickAt.get(i);
            if (button == 0 && mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
                clicks.get(i).run();
                return true;
            }
        }
        return false;
    }

    boolean mouseDragged(double mx, double my, double dx, double dy) { return ink.drag(mx, my, dx, dy); }

    boolean mouseReleased(double mx, double my) { return ink.release(mx, my); }

    /** The keys' search line, on the page that lists them; null on the others. */
    ListSearch<?> search(LedgerScreen.Spread s) { return s == LedgerScreen.Spread.KEYS ? keys.search : null; }

    boolean keyPressed(LedgerScreen.Spread s, int keyCode, int scanCode) {
        return s == LedgerScreen.Spread.KEYS && keys.keyPressed(keyCode, scanCode);
    }

    boolean keyReleased(LedgerScreen.Spread s, int keyCode, int scanCode) {
        return s == LedgerScreen.Spread.KEYS && keys.keyReleased(keyCode, scanCode);
    }

    boolean charTyped(LedgerScreen.Spread s) { return s == LedgerScreen.Spread.KEYS && keys.charTyped(); }
}
