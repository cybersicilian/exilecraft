package io.github.stainlessstasis.manifold.client.factory_component_screen;

import io.github.stainlessstasis.manifold.Manifold;
import io.github.stainlessstasis.manifold.client.util.GuiRenderUtils;
import io.github.stainlessstasis.manifold.client.util.ScreenUtils;
import io.github.stainlessstasis.manifold.client.util.SearchLine;
import io.github.stainlessstasis.manifold.network.serverbound.SelectRecipePacket;
import io.github.stainlessstasis.manifold.recipe.MachineRecipe;
import io.github.stainlessstasis.manifold.recipe.ManifoldMachineRecipes;
import io.github.stainlessstasis.manifold.recipe.RecipeIngredient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static io.github.stainlessstasis.manifold.menu.GuiColors.*;

/** Picks a machine's recipe from a grid, with a search line over it that finds a recipe by its goods' names (#1752). */
public class RecipeSelectScreen extends Screen {
    private static final int TITLE_HEIGHT = 22;
    private static final int CELL_SIZE = 36;
    private static final int CELL_PADDING = 4;
    private static final int GRID_COLUMNS = 5;
    private static final int DETAIL_PANEL_WIDTH = 170;

    private final BlockPos machinePos;
    private final ResourceLocation currentRecipeId;
    private final @Nullable Screen parentScreen;
    private final List<MachineRecipe> recipes;
    private final SearchLine<MachineRecipe> search =
            new SearchLine<>(Minecraft.getInstance().font, RecipeSelectScreen::words, this::searchChanged);

    private int panelX, panelY, panelWidth, panelHeight;
    private int gridX, gridY, gridWidth, gridHeight;
    private int scrollOffset = 0;
    private @Nullable MachineRecipe hoveredRecipe = null;

    public RecipeSelectScreen(BlockPos machinePos, ResourceLocation machineType, ResourceLocation currentRecipeId, @Nullable Screen parentScreen) {
        super(Component.translatable(Manifold.MODID+".recipe_menu.title"));
        this.machinePos = machinePos;
        this.currentRecipeId = currentRecipeId;
        this.parentScreen = parentScreen;
        this.recipes = new ArrayList<>(ManifoldMachineRecipes.recipesForMachineType(machineType));
        this.recipes.sort(Comparator.comparing(recipe -> recipe.mainOutput().itemId().toString()));
    }

    @Override
    protected void init() {
        panelWidth = Math.min(420, this.width - 40);
        panelHeight = Math.min(280, this.height - 40);
        panelX = (this.width - panelWidth) / 2;
        panelY = (this.height - panelHeight) / 2;

        gridX = panelX + 8;
        gridY = panelY + TITLE_HEIGHT + 8 + SearchLine.ROW;
        gridWidth = panelWidth - DETAIL_PANEL_WIDTH - 16;
        gridHeight = panelHeight - TITLE_HEIGHT - 16 - SearchLine.ROW;
    }

    /** The recipes the search keeps: what the grid draws and scrolls over. */
    private List<MachineRecipe> shown() {
        return search.kept(recipes);
    }

    /** What a recipe is found by: the names of everything it makes and takes. */
    private static String words(MachineRecipe recipe) {
        StringBuilder out = new StringBuilder();
        for (List<RecipeIngredient> side : List.of(recipe.outputs(), recipe.inputs())) {
            for (RecipeIngredient ingredient : side) {
                out.append(BuiltInRegistries.ITEM.get(ingredient.itemId()).getDescription().getString()).append(' ');
            }
        }
        return out.toString();
    }

    private void searchChanged() {
        scrollOffset = 0;
        hoveredRecipe = null;
    }

    @Override
    public void renderBackground(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0xB0000000);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, OVERLAY_BG);
        GuiRenderUtils.centeredText(graphics, this.font, this.title, gridX + gridWidth / 2, panelY + 7, HEADER_TEXT_COLOR);

        search.draw(graphics, this.font, gridX, gridY - SearchLine.ROW, gridWidth);
        renderGrid(graphics, mouseX, mouseY);
        MachineRecipe detail = hoveredRecipe != null ? hoveredRecipe : ManifoldMachineRecipes.get(currentRecipeId);
        renderDetailPanel(graphics, detail);
        // 1.21.1 port: no super call; Screen.renderBackground would blur over the panel just drawn.
    }

    private void renderGrid(GuiGraphics graphics, int mouseX, int mouseY) {
        hoveredRecipe = null;
        List<MachineRecipe> recipes = shown();
        if (recipes.isEmpty() && search.active()) search.drawNoneFound(graphics, this.font, gridX + gridWidth / 2, gridY + 8);
        graphics.enableScissor(gridX, gridY, gridX + gridWidth, gridY + gridHeight);

        for (int i = 0; i < recipes.size(); i++) {
            MachineRecipe recipe = recipes.get(i);
            int col = i % GRID_COLUMNS;
            int row = i / GRID_COLUMNS;
            int cellX = gridX + col * (CELL_SIZE + CELL_PADDING);
            int cellY = gridY + row * (CELL_SIZE + CELL_PADDING) - scrollOffset;

            if (cellY + CELL_SIZE < gridY || cellY > gridY + gridHeight) continue;

            boolean isHovered = ScreenUtils.isInside(mouseX, mouseY, cellX, cellY, CELL_SIZE, CELL_SIZE)
                    && mouseY >= gridY && mouseY <= gridY + gridHeight;
            boolean isSelected = recipe.id().equals(currentRecipeId);
            if (isHovered) hoveredRecipe = recipe;

            graphics.fill(cellX, cellY, cellX + CELL_SIZE, cellY + CELL_SIZE, isHovered ? GRID_CELL_BG_HOVER : GRID_CELL_BG);

            ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(recipe.mainOutput().itemId()));
            graphics.renderItem(icon, cellX + (CELL_SIZE - 16) / 2, cellY + (CELL_SIZE - 16) / 2);

            if (isSelected) GuiRenderUtils.border(graphics, cellX, cellY, CELL_SIZE, CELL_SIZE, ACCENT_COLOR);
        }

        graphics.disableScissor();
    }

    private void renderDetailPanel(GuiGraphics graphics, @Nullable MachineRecipe recipe) {
        int px = gridX + gridWidth + 8;
        int py = panelY + TITLE_HEIGHT + 8;
        int pw = DETAIL_PANEL_WIDTH - 8;
        int ph = panelHeight - TITLE_HEIGHT - 16;

        graphics.fill(px, py, px + pw, py + ph, GRID_CELL_BG);
        if (recipe == null) return;

        int centerX = px + pw / 2;
        int y = py + 8;

        ItemStack mainIcon = new ItemStack(BuiltInRegistries.ITEM.get(recipe.mainOutput().itemId()));
        GuiRenderUtils.scaledItem(graphics, mainIcon, centerX, y + 16, 2f);
        y += 40;

        GuiRenderUtils.centeredText(graphics, this.font, Component.translatable(mainIcon.getItem().getDescriptionId()), centerX, y, HEADER_TEXT_COLOR);
        y += 12;

        double craftsPerMinute = 1200d / recipe.durationTicks();
        String durationText = String.format("%.1fs", recipe.durationTicks() / 20d);
        GuiRenderUtils.centeredText(graphics, this.font,
                Component.translatable(Manifold.MODID+".recipe_menu.duration", durationText), centerX, y, TEXT_COLOR_DIM);
        y += 14;

        y = renderIngredientList(graphics, Component.translatable(Manifold.MODID+".recipe_menu.inputs"), recipe.inputs(), px + 6, y, craftsPerMinute);
        renderIngredientList(graphics, Component.translatable(Manifold.MODID+".recipe_menu.outputs"), recipe.outputs(), px + 6, y, craftsPerMinute);
    }

    private int renderIngredientList(GuiGraphics graphics, Component label, List<RecipeIngredient> ingredients, int x, int y, double craftsPerMinute) {
        if (ingredients.isEmpty()) return y;

        GuiRenderUtils.text(graphics, this.font, label, x, y, TEXT_COLOR_DIM);
        y += 11;

        for (RecipeIngredient ingredient : ingredients) {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ingredient.itemId()));
            graphics.renderItem(stack, x, y);

            double perMinute = ingredient.amount() * craftsPerMinute;
            Component rateText = Component.translatable(
                    Manifold.MODID+".recipe_menu.ingredient_rate",
                    ingredient.amount(), FactoryScreen.formatRate(perMinute)
            );
            GuiRenderUtils.text(graphics, this.font, rateText, x + 20, y + 5, HEADER_TEXT_COLOR);
            y += 18;
        }
        return y + 4;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && search.clicked(mouseX, mouseY)) return true;
        if (button == 0 && hoveredRecipe != null) {
            if (!hoveredRecipe.id().equals(currentRecipeId)) {
                PacketDistributor.sendToServer(new SelectRecipePacket(machinePos, hoveredRecipe.id()));
            }
            this.onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (ScreenUtils.isInside(mouseX, mouseY, gridX, gridY, gridWidth, gridHeight)) {
            int rows = (int) Math.ceil(shown().size() / (double) GRID_COLUMNS);
            int maxScroll = Math.max(0, rows * (CELL_SIZE + CELL_PADDING) - gridHeight);
            scrollOffset = Math.clamp(scrollOffset - (int) (scrollY * (CELL_SIZE + CELL_PADDING) / 2), 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Keys go to the search line first: Ctrl/Cmd+F goes to it, and typing never closes the picker. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return search.keyPressed(key, scan, modifiers) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char ch, int modifiers) {
        return search.charTyped(ch, modifiers) || super.charTyped(ch, modifiers);
    }

    @Override
    public void onClose() {
        super.onClose();
        minecraft.setScreen(parentScreen);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}