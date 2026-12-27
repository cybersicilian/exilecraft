package com.cybersicilian.exile_core.keys.client;

import com.cybersicilian.exile_core.keys.KeyNet.Action;
import com.cybersicilian.exile_core.keys.KeyNet.Reply;
import com.cybersicilian.exile_core.keys.KeyNet.Request;
import com.cybersicilian.exile_core.keys.KeyProbe.Result;
import com.cybersicilian.exile_core.keys.WorldKeys;
import com.cybersicilian.exile_core.keys.WorldKeys.Provider;
import com.cybersicilian.exile_core.keys.WorldKeys.Source;
import java.util.EnumMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/** Write-only fields. A test never sends a save, even when checking a draft succeeds. */
public final class KeyScreen extends Screen {
    private static int sequence;
    private static int menuRequest;
    private final PauseScreen parent;
    private final EnumMap<Provider, Row> rows = new EnumMap<>(Provider.class);
    private Reply state;
    private int pending;
    private Row target;
    private Action confirm;
    private String message = "";
    private int left, top, span;

    private KeyScreen(PauseScreen parent, Reply state) {
        super(Component.literal("Server API keys"));
        this.parent = parent;
        this.state = state;
    }

    public static void initMenu() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post event) -> {
            if (!(event.getScreen() instanceof PauseScreen pause) || !pause.showsPauseMenu()) return;
            var connection = Minecraft.getInstance().getConnection();
            if (connection == null || !connection.hasChannel(Request.TYPE)) return;
            // Never retain a grant between pauses, worlds or connections.
            var button = new MenuButton(pause);
            event.addListener(button);
            menuRequest = ++sequence;
            PacketDistributor.sendToServer(new Request(menuRequest, 0, Provider.JEV, Action.STATUS, ""));
        });
    }

    private static final class MenuButton extends Button {
        private Reply status;

        MenuButton(PauseScreen pause) {
            super(pause.width - 86, 6, 80, 20, Component.literal("API Keys"), b ->
                    Minecraft.getInstance().setScreen(new KeyScreen(pause, ((MenuButton) b).status)), DEFAULT_NARRATION);
            visible = false;
        }

        void show(Reply reply) {
            status = reply;
            visible = reply.result() != Result.DENIED;
            active = reply.result() == Result.STATUS && secure();
            if (visible && !active) setTooltip(Tooltip.create(Component.literal(reply.result() == Result.STORAGE
                    ? "The host cannot read the key file." : "An encrypted server connection is required.")));
        }
    }

    private static boolean secure() {
        var listener = Minecraft.getInstance().getConnection();
        if (listener == null) return false;
        var c = listener.getConnection();
        return c.isMemoryConnection() || c.isEncrypted();
    }

    public static void receive(Reply reply) {
        Screen screen = Minecraft.getInstance().screen;
        if (screen instanceof PauseScreen && reply.id() == menuRequest) {
            for (var child : screen.children()) if (child instanceof MenuButton b) b.show(reply);
        } else if (screen instanceof KeyScreen keys && reply.id() == keys.pending && keys.pending != 0) {
            keys.complete(reply);
        }
    }

    @Override protected void init() {
        span = Math.min(366, width - 18);
        left = (width - span) / 2;
        top = (height - 222) / 2;
        for (Provider p : Provider.values()) {
            Row old = rows.get(p);
            Row row = new Row(p, top + 33 + 46 * p.ordinal(), old == null ? "" : old.field.getValue());
            if (target == old && old != null) target = row;
            rows.put(p, row);
        }
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(width / 2 - 50, top + 202, 100, 20).build());
        refresh();
    }

    private final class Row {
        final Provider provider;
        final String name;
        final EditBox field;
        final Button test, save, clear;
        final int y;

        Row(Provider p, int y, String draft) {
            provider = p;
            name = switch (p) {
                case JEV -> "Jev";
                case OPENAI -> "OpenAI";
                case CLAUDE -> "Claude";
            };
            this.y = y;
            int end = left + span;
            field = addRenderableWidget(new EditBox(font, left, y, span - 162, 20,
                    Component.literal(name + " API key")) {
                @Override protected MutableComponent createNarrationMessage() { return getMessage().copy(); }
                @Override public boolean keyPressed(int code, int scan, int mods) {
                    return Screen.isCopy(code) || Screen.isCut(code) || super.keyPressed(code, scan, mods);
                }
                @Override public void insertText(String input) {
                    if (input.isEmpty()) {
                        super.insertText(""); // Backspace or Delete with a selection
                        return;
                    }
                    String value = input.strip();
                    int length = getValue().length() - getHighlighted().length() + value.length();
                    if (length > WorldKeys.LIMIT || !WorldKeys.valid(value)) {
                        say("Use a single key of up to 512 printable characters.");
                        return;
                    }
                    super.insertText(value);
                }
            });
            field.setMaxLength(WorldKeys.LIMIT);
            field.setFilter(value -> value.isEmpty() || WorldKeys.valid(value));
            field.setFormatter((s, offset) -> FormattedCharSequence.forward("*".repeat(s.length()), Style.EMPTY));
            field.setHint(Component.literal("Paste new key"));
            field.setValue(draft);
            field.setResponder(value -> {
                if (pending == 0) {
                    message = "";
                    confirm = null;
                    refresh();
                }
            });
            test = button("Test", end - 158, 43, () -> act(this, Action.TEST));
            save = button("Save", end - 111, 55, () -> act(this, use() ? Action.USE : Action.SAVE));
            clear = button("Clear", end - 52, 52, () -> act(this, Action.CLEAR));
            clear.setTooltip(Tooltip.create(Component.literal("Remove " + name + " override. An environment key takes over if set.")));
        }

        Button button(String label, int x, int w, Runnable action) {
            return addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, w, 20).build());
        }

        boolean selected() {
            return provider == Provider.OPENAI && state.openaiOn() || provider == Provider.CLAUDE && state.claudeOn();
        }

        boolean use() {
            return provider != Provider.JEV && field.getValue().isEmpty() && state.source(provider) != Source.NONE
                    && !selected() && state.enabled();
        }

        void update() {
            Source source = state.source(provider);
            boolean draft = !field.getValue().isEmpty();
            boolean available = pending == 0 && (provider != Provider.JEV || state.standardJev());
            field.setEditable(available);
            field.active = available;
            test.active = available && (draft || source != Source.NONE);
            test.setTooltip(Tooltip.create(Component.literal("Check " + name + (draft ? " draft without saving" : " current key"))));
            save.setTooltip(Tooltip.create(Component.literal(use() ? "Use the existing " + name + " key for writing"
                    : "Save on this host for this world. Future calls may cost money.")));
            save.active = available && (draft || use());
            save.setMessage(Component.literal(target == this && (confirm == Action.SAVE || confirm == Action.USE)
                    ? "Confirm" : use() ? "Use" : provider == Provider.JEV ? "Save" : "Save+use"));
            clear.active = pending == 0 && source == Source.SAVED && !draft;
            clear.setMessage(Component.literal(target == this && confirm == Action.CLEAR ? "Confirm" : "Clear"));
        }

        void draw(GuiGraphics g) {
            String source = switch (state.source(provider)) {
                case NONE -> "No key";
                case SAVED -> "Saved";
                case ENVIRONMENT -> "Environment";
            };
            if (provider == Provider.JEV && !state.standardJev()) source = "Custom host · env only";
            String role = provider == Provider.JEV ? "Judge" : selected() ? "> Active writer" : "Writer";
            g.drawString(font, name + "  ·  " + role, left, y - 12, selected() ? 0xFAD794 : 0xFFFFFF);
            g.drawString(font, source, left + span - font.width(source), y - 12, 0xC1CFDC);
        }
    }

    private void refresh() { rows.values().forEach(Row::update); }

    private void say(String text) {
        message = text;
        minecraft.getNarrator().sayNow(Component.literal(text));
    }

    private void act(Row row, Action action) {
        if (pending != 0 || !secure()) return;
        if (action != Action.TEST && (target != row || confirm != action)) {
            confirm = action;
            target = row;
            say(action == Action.CLEAR ? "Remove " + row.name + "? Environment key may resume."
                    : row.provider == Provider.JEV ? "Save this Jev key for the world?"
                    : "Use " + row.name + " for new writing? Calls may cost money.");
            refresh();
            return;
        }
        target = row;
        confirm = null;
        pending = ++sequence;
        String draft = action == Action.TEST || action == Action.SAVE ? row.field.getValue() : "";
        say(action == Action.TEST ? "Checking " + row.name + (draft.isEmpty() ? " key..." : " draft...") : "Updating...");
        refresh();
        PacketDistributor.sendToServer(new Request(pending, state.revision(), row.provider, action, draft));
    }

    private void complete(Reply reply) {
        if (reply.result() == Result.DENIED || reply.result() == Result.INSECURE) {
            onClose();
            return;
        }
        state = reply;
        pending = 0;
        String name = target.name;
        if (reply.result() == Result.SAVED) target.field.setValue("");
        say(switch (reply.result()) {
            case VALID -> target.field.getValue().isEmpty() ? name + " key has model access."
                    : name + " draft has model access. Still unsaved.";
            case SAVED -> name + " key saved.";
            case CLEARED -> name + " override removed.";
            case SELECTED -> name + " selected.";
            case INVALID -> "Enter a valid key.";
            case REJECTED -> name + " refused the key or its permissions.";
            case LIMIT -> "Rate limit or quota reached. Try later.";
            case MODEL -> "Configured model unavailable for this key.";
            case NETWORK -> "Connection failed or timed out.";
            case UNEXPECTED -> "Unexpected response from " + name + ".";
            case BUSY -> "A test just ran. Try again shortly.";
            case STORAGE -> "Cannot save keys. Check host file permissions.";
            case CHANGED -> "Settings changed. Review and retry.";
            default -> "Check the service and server model settings.";
        });
        refresh();
    }

    @Override public void render(GuiGraphics g, int x, int y, float partial) {
        super.render(g, x, y, partial);
        g.drawCenteredString(font, title, width / 2, top, 0xFAD794);
        rows.values().forEach(row -> row.draw(g));
        String hint = !state.enabled() ? "Writing disabled in server config."
                : state.jev() == Source.NONE ? "Writing needs Jev for fact checks."
                : !state.claudeOn() && !state.openaiOn() ? "Choose a writer with Save+use or Use."
                : "Tests check model access without generating text.";
        g.drawCenteredString(font, hint, width / 2, top + 171, 0xC1CFDC);
        g.drawCenteredString(font, message.isEmpty() ? "Test a draft or leave blank to check the current key." : message,
                width / 2, top + 185, 0xFFFFFF);
    }

    @Override public void removed() { rows.values().forEach(row -> row.field.setValue("")); }
    @Override public void onClose() { minecraft.setScreen(parent); }
}
