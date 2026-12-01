package net.saksolm.monsterexpansion.screen;

import net.saksolm.monsterexpansion.screen.util.InventoryEntityRender;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;

public class KobekoScreen extends AbstractContainerScreen<KobekoMenu> {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/kobeko_inventory.png");
   private final KobekoEntity kobeko;

   public KobekoScreen(KobekoMenu pMenu, Inventory pPlayerInventory, Component pTitle) {
      super(pMenu, pPlayerInventory, pTitle);
      this.kobeko = pMenu.kobeko;
   }

   protected void init() {
      super.init();
      int x = (this.width - this.imageWidth) / 2;
      int y = (this.height - this.imageHeight) / 2;
      this.addRenderableWidget(Button.builder(Component.literal("Aggressive"), button -> this.handleButtonClick(0)).bounds(x + 175, y + 74, 50, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Neutral"), button -> this.handleButtonClick(1)).bounds(x + 175, y + 94, 50, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Passive"), button -> this.handleButtonClick(2)).bounds(x + 175, y + 114, 50, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Follow"), button -> this.handleButtonClick(3)).bounds(x + 175, y + 4, 50, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Sit"), button -> this.handleButtonClick(4)).bounds(x + 175, y + 24, 50, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Wander"), button -> this.handleButtonClick(5)).bounds(x + 175, y + 44, 50, 20).build());
   }

   private void handleButtonClick(int pId) {
      if (this.minecraft != null && this.minecraft.gameMode != null) {
         this.minecraft.gameMode.handleInventoryButtonClick(((KobekoMenu)this.menu).containerId, pId);
      }
   }

   protected void renderBg(GuiGraphics guiGraphics, float pPartialTick, int pMouseX, int pMouseY) {
      RenderSystem.setShaderTexture(0, TEXTURE);
      int x = (this.width - this.imageWidth) / 2;
      int y = (this.height - this.imageHeight) / 2;
      guiGraphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);
      if (this.kobeko != null) {
         int xPos = x + 88;
         int yPos = y + 60;
         int scale = 30;
         float mouseXLook = (float)xPos - (float)pMouseX;
         float mouseYLook = (float)(yPos - 50) - (float)pMouseY;
         InventoryEntityRender.renderFollowsMouse(guiGraphics, xPos, yPos, scale, mouseXLook, mouseYLook, this.kobeko);
      }
   }

   public void render(GuiGraphics guiGraphics, int pMouseX, int pMouseY, float pPartialTick) {
      this.updateButtonStates();
      super.render(guiGraphics, pMouseX, pMouseY, pPartialTick);
      this.renderTooltip(guiGraphics, pMouseX, pMouseY);
   }

   private void updateButtonStates() {
      KobekoEntity.TamedBehavior currentBehavior = ((KobekoMenu)this.menu).kobeko.getTamedBehavior();
      KobekoEntity.TamedStance currentStance = ((KobekoMenu)this.menu).kobeko.getTamedStance();
   }

   protected void renderLabels(GuiGraphics pGuiGraphics, int pMouseX, int pMouseY) {
      pGuiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 4210752, false);
   }
}
