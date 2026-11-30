package com.cybersicilian.exile_core.naming.client;

import com.cybersicilian.exile.rules.Naming;
import com.cybersicilian.exile_core.naming.NameTags;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** The name tag's text field (#897): type the name, Enter keeps it, Escape leaves the tag as it was. */
public final class NameTagScreen extends Screen {
    private final InteractionHand hand;
    private final String start;
    private EditBox field;

    private NameTagScreen(InteractionHand hand, String start) {
        super(Component.translatable("exile_core.name_tag.title"));
        this.hand = hand;
        this.start = start;
    }

    public static void install() {
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem e) -> {
            if (!e.getLevel().isClientSide() || e.getEntity().isShiftKeyDown() || !e.getItemStack().is(Items.NAME_TAG)) return;
            ItemStack stack = e.getItemStack();
            Component name = stack.get(DataComponents.CUSTOM_NAME);
            Minecraft.getInstance().setScreen(new NameTagScreen(e.getHand(), name == null ? "" : name.getString()));
        });
    }

    @Override
    protected void init() {
        field = new EditBox(font, width / 2 - 80, height / 2 - 10, 160, 20, getTitle());
        field.setMaxLength(Naming.MAX_LENGTH);
        field.setValue(start);
        addRenderableWidget(field);
        setInitialFocus(field);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            PacketDistributor.sendToServer(new NameTags.Rename(hand == InteractionHand.OFF_HAND, field.getValue()));
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        g.drawCenteredString(font, getTitle(), width / 2, height / 2 - 24, 0xFFFFFF);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
