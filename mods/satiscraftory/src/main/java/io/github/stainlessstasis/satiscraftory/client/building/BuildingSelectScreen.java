package io.github.stainlessstasis.satiscraftory.client.building;

import io.github.stainlessstasis.manifold.client.multiblock.gui.MultiblockPreviewPanel;
import io.github.stainlessstasis.manifold.client.util.GuiRenderUtils;
import io.github.stainlessstasis.manifold.client.util.ScreenUtils;
import io.github.stainlessstasis.manifold.client.util.SearchLine;
import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import io.github.stainlessstasis.satiscraftory.building.BuildingCatalog;
import io.github.stainlessstasis.satiscraftory.building.BuildingCategory;
import io.github.stainlessstasis.satiscraftory.network.serverbound.SelectBuildingPacket;
import io.github.stainlessstasis.satiscraftory.progression.TierUnlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Picks a building to place: category tabs over a grid, and a search line under the tabs that finds a building by its
 * name (#1752). The tabs stay the filter by kind: while searching, a tab with no match is dimmed, and when the open tab
 * has none the menu turns to the first that has.
 */
public class BuildingSelectScreen extends Screen {
    private static final int PANEL_BG = 0xF0101010;
    private static final int TAB_BG = 0xFF2A2A2A;
    private static final int TAB_BG_SELECTED = 0xFF3D3D3D;
    private static final int GRID_CELL_BG = 0xFF262626;
    private static final int GRID_CELL_BG_HOVER = 0xFF3A3A3A;
    private static final int GRID_CELL_LOCKED_TINT = 0x90000000;
    private static final int TEXT_COLOR = 0xFFE0E0E0;
    private static final int TEXT_COLOR_DIM = 0xFF9A9A9A;

    private static final int TAB_HEIGHT = 22;
    private static final int CELL_SIZE = 36;
    private static final int CELL_PADDING = 4;
    private static final int GRID_COLUMNS = 5;
    private static final int PREVIEW_PANEL_WIDTH = 160;

    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int gridX;
    private int gridY;
    private int gridWidth;
    private int gridHeight;

    private BuildingCategory selectedCategory = BuildingCategory.values()[0];
    private int scrollOffset = 0;
    private BuildingCatalog.@Nullable BuildingEntry hoveredBuildingEntry = null;
    private final SearchLine<BuildingCatalog.BuildingEntry> search =
            new SearchLine<>(Minecraft.getInstance().font, BuildingSelectScreen::words, this::searchChanged);

    public BuildingSelectScreen() {
        super(Component.translatable(Satiscraftory.MODID+".build_menu.title"));
    }

    @Override
    protected void init() {
        panelWidth = Math.min(420, this.width - 40);
        panelHeight = Math.min(280, this.height - 40);
        panelX = (this.width - panelWidth) / 2;
        panelY = (this.height - panelHeight) / 2;

        gridX = panelX + 8;
        gridY = panelY + TAB_HEIGHT + 8 + SearchLine.ROW;
        gridWidth = panelWidth - PREVIEW_PANEL_WIDTH - 16;
        gridHeight = panelHeight - TAB_HEIGHT - 16 - SearchLine.ROW;
    }

    /** The buildings of {@code category} the search keeps: what the grid draws and scrolls over. */
    private List<BuildingCatalog.BuildingEntry> shown(BuildingCategory category) {
        return search.kept(BuildingCatalog.byCategory(category));
    }

    /** What a building is found by: its name and its category's. */
    private static String words(BuildingCatalog.BuildingEntry entry) {
        return entry.blockItem().getDescription().getString() + " " + entry.category().displayName().getString();
    }

    /** New words: back to the top, and to the first tab with a match when the open one has none. */
    private void searchChanged() {
        scrollOffset = 0;
        hoveredBuildingEntry = null;
        if (!shown(selectedCategory).isEmpty()) return;
        for (BuildingCategory category : BuildingCategory.values()) {
            if (!shown(category).isEmpty()) {
                selectedCategory = category;
                return;
            }
        }
    }

    @Override
    public void renderBackground(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 1.21.1 port: the blur draws straight away here (26.1 sorts it below), so it goes first.
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, this.width, this.height, 0xB0000000);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, PANEL_BG);

        renderTabs(graphics, mouseX, mouseY);
        search.draw(graphics, this.font, gridX, gridY - SearchLine.ROW, gridWidth);
        renderGrid(graphics, mouseX, mouseY);
        renderPreviewPanel(graphics);

        if (hoveredBuildingEntry != null) {
            renderTooltip(graphics, hoveredBuildingEntry, mouseX, mouseY);
        }
    }

    private void renderTabs(GuiGraphics graphics, int mouseX, int mouseY) {
        BuildingCategory[] categories = BuildingCategory.values();
        int tabWidth = gridWidth / categories.length;

        for (int i = 0; i < categories.length; i++) {
            BuildingCategory category = categories[i];
            int tabX = gridX + i * tabWidth;
            boolean isSelected = category == selectedCategory;
            boolean isHovered = ScreenUtils.isInside(mouseX, mouseY, tabX, panelY, tabWidth, TAB_HEIGHT);

            int bg = isSelected ? TAB_BG_SELECTED : (isHovered ? GRID_CELL_BG_HOVER : TAB_BG);
            graphics.fill(tabX, panelY, tabX + tabWidth, panelY + TAB_HEIGHT, bg);
            int ink = search.active() && shown(category).isEmpty() ? TEXT_COLOR_DIM : TEXT_COLOR;
            GuiRenderUtils.scaledCenteredText(graphics, this.font, category.displayName(), tabX + tabWidth / 2, panelY + 7, ink, 0.8f);
        }
    }

    private void renderGrid(GuiGraphics graphics, int mouseX, int mouseY) {
        List<BuildingCatalog.BuildingEntry> entries = shown(selectedCategory);
        hoveredBuildingEntry = null;
        if (entries.isEmpty() && search.active()) search.drawNoneFound(graphics, this.font, gridX + gridWidth / 2, gridY + 8);

        graphics.enableScissor(gridX, gridY, gridX + gridWidth, gridY + gridHeight);

        for (int i = 0; i < entries.size(); i++) {
            BuildingCatalog.BuildingEntry entry = entries.get(i);

            int col = i % GRID_COLUMNS;
            int row = i / GRID_COLUMNS;
            int cellX = gridX + col * (CELL_SIZE + CELL_PADDING);
            int cellY = gridY + row * (CELL_SIZE + CELL_PADDING) - scrollOffset;

            if (cellY + CELL_SIZE < gridY || cellY > gridY + gridHeight) continue;

            boolean isHovered = ScreenUtils.isInside(mouseX, mouseY, cellX, cellY, CELL_SIZE, CELL_SIZE)
                    && mouseY >= gridY && mouseY <= gridY + gridHeight;
            boolean unlocked = TierUnlocks.isUnlockedOnClient(entry.unlock());

            if (isHovered) hoveredBuildingEntry = entry;

            int bg = isHovered ? GRID_CELL_BG_HOVER : GRID_CELL_BG;
            graphics.fill(cellX, cellY, cellX + CELL_SIZE, cellY + CELL_SIZE, bg);

            ItemStack icon = new ItemStack(entry.blockItem());
            graphics.renderItem(icon, cellX + (CELL_SIZE - 16) / 2, cellY + (CELL_SIZE - 16) / 2);

            if (!unlocked) {
                graphics.fill(cellX, cellY, cellX + CELL_SIZE, cellY + CELL_SIZE, GRID_CELL_LOCKED_TINT);
            }
        }

        graphics.disableScissor();
    }

    private void renderPreviewPanel(GuiGraphics graphics) {
        int previewX = gridX + gridWidth + 8;
        int previewY = panelY + TAB_HEIGHT + 8;
        int previewWidth = PREVIEW_PANEL_WIDTH - 8;
        int previewHeight = panelHeight - TAB_HEIGHT - 16;

        graphics.fill(previewX, previewY, previewX + previewWidth, previewY + previewHeight, GRID_CELL_BG);

        BuildingCatalog.BuildingEntry buildingEntry = hoveredBuildingEntry;
        if (buildingEntry == null) return;

        int centerX = previewX + previewWidth / 2;
//        int centerY = previewY + previewHeight / 2 - 10;
        long fakeGameTime = System.currentTimeMillis() / 50L;
        MultiblockPreviewPanel.render(graphics, buildingEntry.blockItem(), previewX, previewY, previewWidth, previewHeight, fakeGameTime);

        GuiRenderUtils.centeredText(graphics, this.font, Component.translatable(buildingEntry.blockItem().getDescriptionId()),
                centerX, previewY + previewHeight - 24, TEXT_COLOR);
        // Exilecraft (#1141): no tier line; tier unlocks are cut.
    }

    private void renderTooltip(GuiGraphics graphics, BuildingCatalog.BuildingEntry entry, int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(entry.blockItem().getDescriptionId()));
        if (!TierUnlocks.isUnlockedOnClient(entry.unlock())) {
            lines.add(Component.translatable(Satiscraftory.MODID+".progression.locked", entry.tier()));
        }

        int textWidth = lines.stream().mapToInt(this.font::width).max().orElse(0);
        int boxWidth = textWidth + 8;
        int boxHeight = lines.size() * (this.font.lineHeight + 2) + 6;
        int boxX = mouseX + 12;
        int boxY = mouseY - 4;

        graphics.fill(boxX, boxY, boxX + boxWidth, boxY + boxHeight, 0xF0100010);
        for (int i = 0; i < lines.size(); i++) {
            GuiRenderUtils.text(graphics, this.font, lines.get(i), boxX + 4, boxY + 4 + i * (this.font.lineHeight + 2), TEXT_COLOR);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && search.clicked(mouseX, mouseY)) return true;
        if (button == 0) {
            BuildingCategory[] categories = BuildingCategory.values();
            int tabWidth = gridWidth / categories.length;
            for (int i = 0; i < categories.length; i++) {
                int tabX = gridX + i * tabWidth;
                if (ScreenUtils.isInside(mouseX, mouseY, tabX, panelY, tabWidth, TAB_HEIGHT)) {
                    selectedCategory = categories[i];
                    scrollOffset = 0;
                    return true;
                }
            }

            if (hoveredBuildingEntry != null) {
                selectBuilding(hoveredBuildingEntry);
                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (ScreenUtils.isInside(mouseX, mouseY, gridX, gridY, gridWidth, gridHeight)) {
            int rows = (int) Math.ceil(shown(selectedCategory).size() / (double) GRID_COLUMNS);
            int contentHeight = rows * (CELL_SIZE + CELL_PADDING);
            int maxScroll = Math.max(0, contentHeight - gridHeight);

            scrollOffset -= (int) (scrollY * (CELL_SIZE + CELL_PADDING) / 2);
            scrollOffset = Math.clamp(scrollOffset, 0, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void selectBuilding(BuildingCatalog.BuildingEntry entry) {
        if (!TierUnlocks.isUnlockedOnClient(entry.unlock())) {
            return;
        }
        PacketDistributor.sendToServer(new SelectBuildingPacket(entry.id()));
        this.onClose();
    }

    /** Keys go to the search line first: Ctrl/Cmd+F goes to it, and typing never closes the menu. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return search.keyPressed(key, scan, modifiers) || super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean charTyped(char ch, int modifiers) {
        return search.charTyped(ch, modifiers) || super.charTyped(ch, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}