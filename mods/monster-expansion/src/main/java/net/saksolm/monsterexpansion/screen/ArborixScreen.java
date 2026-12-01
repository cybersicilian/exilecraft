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
import net.saksolm.monsterexpansion.entity.custom.ArborixEntity;

public class ArborixScreen extends AbstractContainerScreen<ArborixMenu> {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "textures/gui/arborix_gui.png");
   private final ArborixEntity arborix;
   private Button followBtn;
   private Button sitBtn;
   private Button wanderBtn;

   public ArborixScreen(ArborixMenu pMenu, Inventory pPlayerInventory, Component pTitle) {
      super(pMenu, pPlayerInventory, pTitle);
      this.arborix = pMenu.arborix;
      this.imageWidth = 176;
      this.imageHeight = 166;
   }

   protected void init() {
      super.init();
      int x = (this.width - this.imageWidth) / 2;
      int y = (this.height - this.imageHeight) / 2;
      this.followBtn = (Button)this.addRenderableWidget(
         Button.builder(Component.literal("Follow"), button -> this.handleButtonClick(0)).bounds(x + 115, y + 16, 50, 20).build()
      );
      this.sitBtn = (Button)this.addRenderableWidget(
         Button.builder(Component.literal("Sit"), button -> this.handleButtonClick(1)).bounds(x + 115, y + 38, 50, 20).build()
      );
      this.wanderBtn = (Button)this.addRenderableWidget(
         Button.builder(Component.literal("Wander"), button -> this.handleButtonClick(2)).bounds(x + 115, y + 60, 50, 20).build()
      );
   }

   private void handleButtonClick(int pId) {
      if (this.minecraft != null && this.minecraft.gameMode != null) {
         this.minecraft.gameMode.handleInventoryButtonClick(((ArborixMenu)this.menu).containerId, pId);
      }
   }

   protected void renderBg(GuiGraphics guiGraphics, float pPartialTick, int pMouseX, int pMouseY) {
      RenderSystem.setShaderTexture(0, TEXTURE);
      int x = (this.width - this.imageWidth) / 2;
      int y = (this.height - this.imageHeight) / 2;
      guiGraphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, this.imageHeight);
      if (this.arborix != null) {
         this.arborix.isInventoryRender = true;
         InventoryEntityRender.renderFollowsMouse(guiGraphics, x + 50, y + 70, 17, (float)(x + 50) - (float)pMouseX, (float)(y + 70 - 50) - (float)pMouseY, this.arborix);
         this.arborix.isInventoryRender = false;
      }
   }

   public void render(GuiGraphics guiGraphics, int pMouseX, int pMouseY, float pPartialTick) {
      this.updateButtonVisuals();
      super.render(guiGraphics, pMouseX, pMouseY, pPartialTick);
      this.renderTooltip(guiGraphics, pMouseX, pMouseY);
   }

   private void updateButtonVisuals() {
      ArborixEntity.BehaviorState current = this.arborix.getBehaviorState();
      if (this.followBtn != null) {
         this.followBtn.active = current != ArborixEntity.BehaviorState.FOLLOW;
      }

      if (this.sitBtn != null) {
         this.sitBtn.active = current != ArborixEntity.BehaviorState.SIT;
      }

      if (this.wanderBtn != null) {
         this.wanderBtn.active = current != ArborixEntity.BehaviorState.WANDER;
      }
   }

   protected void renderLabels(GuiGraphics pGuiGraphics, int pMouseX, int pMouseY) {
      pGuiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 4210752, false);
      pGuiGraphics.drawString(this.font, this.playerInventoryTitle, 8, this.imageHeight - 96 + 2, 4210752, false);
   }
}
