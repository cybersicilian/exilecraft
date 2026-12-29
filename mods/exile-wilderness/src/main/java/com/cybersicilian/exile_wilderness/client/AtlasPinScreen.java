package com.cybersicilian.exile_wilderness.client;

import static com.cybersicilian.exile_wilderness.client.AtlasSymbols.text;

import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.skills.NavigationPerks;
import com.cybersicilian.exile_core.skills.Senses;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasPin;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasPin.Action;
import com.cybersicilian.exile_wilderness.world.atlas.PartySignals;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** The private and party actions are explicit. Enter always saves privately. */
final class AtlasPinScreen extends Screen {
    private final AtlasScreen parent;
    private final InteractionHand hand;
    private final AtlasPin pin;
    private final boolean shared;
    private final UUID party = PartyInk.party();
    private EditBox name;
    private Button save;
    private Button share;

    static boolean unlocked() { return FightSync.clientHas(NavigationPerks.WAYMARK); }

    AtlasPinScreen(AtlasScreen parent, InteractionHand hand, AtlasPin pin, boolean shared) {
        super(text(pin.name().isEmpty() ? "add_pin" : "edit_pin"));
        this.parent = parent;
        this.hand = hand;
        this.pin = pin;
        this.shared = shared;
    }

    @Override
    protected void init() {
        int x = width / 2 - 116, y = height / 2;
        String value = name == null ? pin.name() : name.getValue();
        name = addRenderableWidget(new EditBox(font, x, y - 22, 232, 20, title));
        name.setMaxLength(AtlasPin.LENGTH);
        save = addRenderableWidget(Button.builder(text(shared ? "private" : "save_pin"),
                b -> submit(Action.SAVE, name.getValue().strip())).bounds(x, y + 6, 114, 20).build());
        share = addRenderableWidget(Button.builder(text("share_pin"), b -> {
            if (shared && name.getValue().strip().equals(pin.name())) submit(Action.WITHDRAW, "");
            else submit(Action.SHARE, name.getValue().strip());
        }).bounds(x + 118, y + 6, 114, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
                .bounds(x, y + 30, 114, 20).build());
        if (!pin.name().isEmpty()) {
            addRenderableWidget(Button.builder(text("remove_pin"), b -> minecraft.setScreen(new ConfirmScreen(ok -> {
                if (ok) submit(Action.SAVE, "");
                else minecraft.setScreen(this);
            }, text("confirm_pin"), Component.literal(pin.name())))).bounds(x + 118, y + 30, 114, 20).build());
        }
        name.setResponder(this::update);
        name.setValue(value);
        update(value);
        setInitialFocus(name);
    }

    private void update(String value) {
        boolean valid = AtlasPin.valid(value.strip());
        boolean same = pin.name().equals(value.strip());
        save.active = valid && !same;
        share.active = valid && !party.equals(PartySignals.NONE);
        share.setMessage(text(shared ? same ? "unshare_pin" : "update_pin" : "share_pin"));
    }

    private void submit(Action action, String after) {
        PacketDistributor.sendToServer(AtlasPin.Edit.from(hand, pin, after, action, party));
        onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (name.isFocused() && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            if (save.active) submit(Action.SAVE, name.getValue().strip());
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float tick) {
        super.renderBackground(g, mx, my, tick);
        DuskArt.panel(g, width / 2 - 126, height / 2 - 60, 252, 120, 255);
        g.drawCenteredString(font, title, width / 2, height / 2 - 51, Dusk.GILT_HI);
        int radius = pin.name().isEmpty() ? AtlasPin.accuracy(Senses.navigation()) : pin.radius();
        g.drawCenteredString(font, PartyInk.accuracy(radius), width / 2, height / 2 - 37, Dusk.TEXT);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }
}
