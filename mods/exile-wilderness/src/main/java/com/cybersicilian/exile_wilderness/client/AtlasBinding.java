package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.world.atlas.AtlasBind;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasContents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Bind strip on the open atlas (#2270): a paper slip in the plate's top-left corner showing every filled map you
 * carry that the atlas doesn't hold, held and locked ones too (the atlas gathers the rest by itself). Click a map to
 * bind it, or "Bind all". Hidden when there is nothing to bind.
 */
final class AtlasBinding {
    private static final int CELL = 18;
    private static final int MAX_SHOWN = 8;

    private record Loose(int slot, ItemStack map) {
    }

    private final Font font;
    private List<Loose> loose = List.of();
    private int x0;
    private int y0;
    private int allX;

    AtlasBinding(Font font) {
        this.font = font;
    }

    /** The maps in this inventory the atlas lacks, one per map id, as of this frame. */
    void refresh(Inventory inv, AtlasContents contents) {
        List<Loose> out = new ArrayList<>();
        List<Integer> seen = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize() && out.size() < MAX_SHOWN; i++) {
            ItemStack s = inv.getItem(i);
            MapId id = s.get(DataComponents.MAP_ID);
            if (s.getItem() instanceof MapItem && id != null && !contents.has(id.id()) && !seen.contains(id.id())) {
                seen.add(id.id());
                out.add(new Loose(i, s));
            }
        }
        loose = out;
    }

    boolean isEmpty() {
        return loose.isEmpty();
    }

    /** Draws the slip at the plate's top-left corner; returns the map under the mouse for its tooltip, or empty. */
    ItemStack draw(GuiGraphics g, int[] plate, int mouseX, int mouseY) {
        if (loose.isEmpty()) {
            return ItemStack.EMPTY;
        }
        Component all = Component.translatable("screen.exile_wilderness.atlas.bind_all");
        int w = loose.size() * CELL + font.width(all) + 14;
        x0 = plate[0] + 6;
        y0 = plate[1] + 6;
        allX = x0 + 4 + loose.size() * CELL + 2;
        g.fill(x0, y0, x0 + w, y0 + CELL + 4, 0xF0E9DDBA);
        g.renderOutline(x0, y0, w, CELL + 4, AtlasScreen.INK);
        ItemStack hovered = ItemStack.EMPTY;
        for (int i = 0; i < loose.size(); i++) {
            int x = x0 + 3 + i * CELL;
            if (inCell(mouseX, mouseY, x)) {
                g.fill(x, y0 + 2, x + CELL, y0 + CELL + 2, 0x40A8322A);
                hovered = loose.get(i).map();
            }
            g.renderItem(loose.get(i).map(), x + 1, y0 + 3);
        }
        boolean onAll = mouseX >= allX && mouseX <= x0 + w && mouseY >= y0 && mouseY <= y0 + CELL + 4;
        g.drawString(font, all, allX + 4, y0 + 7, onAll ? AtlasScreen.RED_INK : AtlasScreen.INK, false);
        return hovered;
    }

    private boolean inCell(double mouseX, double mouseY, int x) {
        return mouseX >= x && mouseX < x + CELL && mouseY >= y0 + 2 && mouseY < y0 + CELL + 2;
    }

    /** A click on the slip: binds that map, or all of them. True if the slip took the click. */
    boolean clicked(double mouseX, double mouseY) {
        if (loose.isEmpty() || mouseY < y0 || mouseY > y0 + CELL + 4 || mouseX < x0) {
            return false;
        }
        for (int i = 0; i < loose.size(); i++) {
            if (inCell(mouseX, mouseY, x0 + 3 + i * CELL)) {
                PacketDistributor.sendToServer(new AtlasBind(loose.get(i).slot()));
                return true;
            }
        }
        if (mouseX >= allX && mouseX <= allX + font.width(Component.translatable("screen.exile_wilderness.atlas.bind_all")) + 8) {
            PacketDistributor.sendToServer(new AtlasBind(AtlasBind.ALL));
            return true;
        }
        return false;
    }
}
