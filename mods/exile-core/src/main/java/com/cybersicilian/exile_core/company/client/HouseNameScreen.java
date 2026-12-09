package com.cybersicilian.exile_core.company.client;

import com.cybersicilian.exile.rules.company.Company;
import com.cybersicilian.exile_core.company.CompanyNet.Verb;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Naming a house (docs/companies.md § The house): type the name, Enter founds it (or, for its leader, renames it and
 * raises the banner held), Escape leaves it be. The banner is the one held up in either hand as Enter is pressed.
 */
public final class HouseNameScreen extends Screen {
    private final Verb verb;
    private final String start;
    private EditBox field;

    public HouseNameScreen(Verb verb, String start) {
        super(Component.translatable(verb == Verb.FOUND ? "exile_core.company.house.name_new" : "exile_core.company.house.name_again"));
        this.verb = verb;
        this.start = start;
    }

    @Override
    protected void init() {
        field = new EditBox(font, width / 2 - 90, height / 2 - 10, 180, 20, getTitle());
        field.setMaxLength(Company.MAX_NAME);
        field.setValue(start);
        addRenderableWidget(field);
        setInitialFocus(field);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (!field.getValue().isBlank() || verb == Verb.RESTYLE) {
                CompanyClient.act(Company.Kind.HOUSE, verb, null, field.getValue());
            }
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        g.drawCenteredString(font, getTitle(), width / 2, height / 2 - 26, 0xFFFFFF);
        g.drawCenteredString(font, Component.translatable("exile_core.company.house.name_hint"), width / 2, height / 2 + 16, 0xA0A0A0);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
