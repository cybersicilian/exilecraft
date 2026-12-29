package com.cybersicilian.exile_core.recipes.page;

import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.Things;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** One of the pack's own recipe pages: says what it takes and gives, and writes itself on a {@link PageSheet}. */
public abstract class Page implements Leaf {
    private final PageKind kind;
    private final ResourceLocation id;
    protected final List<Things> inputs = new ArrayList<>(), outputs = new ArrayList<>(), catalysts = new ArrayList<>();
    protected int width, height;
    private PageSheet sheet;

    protected Page(PageKind kind, ResourceLocation id, int width, int height) {
        this.kind = kind;
        this.id = id;
        this.width = width;
        this.height = height;
    }

    /** Writes the page. */
    protected abstract void draw(PageSheet w);

    /** Made with bare hands, so it shows whether or not its worksite has been met. */
    public boolean byHand() { return false; }

    protected PageSheet sheet() {
        if (sheet == null) {
            sheet = new PageSheet(width, height);
            draw(sheet);
        }
        return sheet;
    }

    @Override
    public PageKind kind() { return kind; }

    @Override
    public ResourceLocation id() { return id; }

    @Override
    public List<Things> inputs() { return inputs; }

    @Override
    public List<Things> outputs() { return outputs; }

    @Override
    public List<Things> catalysts() { return catalysts; }

    @Override
    public int width() { return width; }

    @Override
    public int height() { return height; }

    @Override
    public void draw(GuiGraphics g, Font font, int mx, int my) { sheet().draw(g, font, mx, my); }

    @Override
    public Spot at(double mx, double my) { return sheet().at(mx, my); }

    @Override
    public void tip(GuiGraphics g, Font font, int mx, int my, int x, int y) { sheet().tip(g, font, mx, my, x, y); }
}
