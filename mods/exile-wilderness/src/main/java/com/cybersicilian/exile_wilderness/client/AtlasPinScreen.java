package com.cybersicilian.exile_wilderness.client;

import static com.cybersicilian.exile_wilderness.client.AtlasSymbols.text;

import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.skills.NavigationPerks;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasPin;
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

/** A name written on a single atlas. Escape leaves the book at the same centre and scale. */
final class AtlasPinScreen extends Screen {
    private final AtlasScreen parent;
    private final InteractionHand hand;
    private final AtlasPin pin;
    private EditBox name;
    private Button save;

    static boolean unlocked() { return FightSync.clientHas(NavigationPerks.WAYMARK); }

    AtlasPinScreen(AtlasScreen parent, InteractionHand hand, AtlasPin pin) {
        super(text(pin.name().isEmpty() ? "add_pin" : "edit_pin"));
        this.parent = parent;
        this.hand = hand;
        this.pin = pin;
    }

    @Override
    protected void init() {
        int x = width / 2 - 112, y = height / 2;
        String value = name == null ? pin.name() : name.getValue();
        name = addRenderableWidget(new EditBox(font, x, y - 15, 224, 20, title));
        name.setMaxLength(AtlasPin.LENGTH);
        save = addRenderableWidget(Button.builder(text("save_pin"), b -> submit(name.getValue().strip()))
                .bounds(x, y + 12, 72, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
                .bounds(x + 76, y + 12, 72, 20).build());
        if (!pin.name().isEmpty()) {
            addRenderableWidget(Button.builder(text("remove_pin"), b -> minecraft.setScreen(new ConfirmScreen(ok -> {
                if (ok) submit("");
                else minecraft.setScreen(this);
            }, text("confirm_pin"), Component.literal(pin.name())))).bounds(x + 152, y + 12, 72, 20).build());
        }
        name.setResponder(s -> save.active = AtlasPin.valid(s.strip()) && !pin.name().equals(s.strip()));
        name.setValue(value);
        setInitialFocus(name);
    }

    private void submit(String after) {
        PacketDistributor.sendToServer(AtlasPin.Edit.from(hand, pin, after));
        onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (name.isFocused() && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            if (save.active) submit(name.getValue().strip());
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float tick) {
        super.renderBackground(g, mx, my, tick);
        DuskArt.panel(g, width / 2 - 122, height / 2 - 42, 244, 84, 255);
        g.drawCenteredString(font, title, width / 2, height / 2 - 32, Dusk.GILT_HI);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { minecraft.setScreen(parent); }
}
