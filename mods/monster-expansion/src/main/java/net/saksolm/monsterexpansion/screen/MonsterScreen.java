package net.saksolm.monsterexpansion.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class MonsterScreen extends AbstractContainerScreen<MonsterMenu> {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/gui/demo_background.png");

   public MonsterScreen(MonsterMenu pMenu, Inventory pPlayerInventory, Component pTitle) {
      super(pMenu, pPlayerInventory, pTitle);
   }

   protected void init() {
      super.init();
      int x = (this.width - this.imageWidth) / 2;
      int y = (this.height - this.imageHeight) / 2;
      this.addRenderableWidget(Button.builder(Component.literal("Aggressive"), button -> this.sendButtonPress(0)).bounds(x + 10, y + 20, 70, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Neutral"), button -> this.sendButtonPress(1)).bounds(x + 10, y + 45, 70, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Passive"), button -> this.sendButtonPress(2)).bounds(x + 10, y + 70, 70, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Follow"), button -> this.sendButtonPress(3)).bounds(x + 100, y + 20, 70, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Sit"), button -> this.sendButtonPress(4)).bounds(x + 100, y + 45, 70, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Wander"), button -> this.sendButtonPress(5)).bounds(x + 100, y + 70, 70, 20).build());
   }

   private void sendButtonPress(int buttonId) {
      this.minecraft.gameMode.handleInventoryButtonClick(((MonsterMenu)this.menu).containerId, buttonId);
   }

   protected void renderBg(GuiGraphics pGuiGraphics, float pPartialTick, int pMouseX, int pMouseY) {
      RenderSystem.setShaderTexture(0, TEXTURE);
      int x = (this.width - this.imageWidth) / 2;
      int y = (this.height - this.imageHeight) / 2;
      pGuiGraphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);
   }

   public void render(GuiGraphics pGuiGraphics, int pMouseX, int pMouseY, float pPartialTick) {
      this.renderBackground(pGuiGraphics);
      super.render(pGuiGraphics, pMouseX, pMouseY, pPartialTick);
      this.renderTooltip(pGuiGraphics, pMouseX, pMouseY);
   }
}
