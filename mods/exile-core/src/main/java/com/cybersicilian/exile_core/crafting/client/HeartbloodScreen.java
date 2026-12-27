package com.cybersicilian.exile_core.crafting.client;

import com.cybersicilian.exile_core.crafting.CraftingStumpBlock;
import com.cybersicilian.exile_core.crafting.HeartbloodCircle;
import com.cybersicilian.exile_core.crafting.HeartbloodCircle.Rite;
import com.cybersicilian.exile_core.crafting.HeartbloodCircle.Terms;
import com.cybersicilian.exile_core.crafting.HeartbloodMessages;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.network.PacketDistributor;

import static com.cybersicilian.exile_core.ui.client.dusk.DuskArt.opaque;

/** A live top view of the foot and two keyboard-accessible actions. Opening the plan needs no formed blocks. */
final class HeartbloodScreen extends Screen {
    private static final int W = 306, H = 184, CELL = 23;
    private final HeartbloodMessages.Panel panel;
    private int x, y;
    private boolean formed;
    private int matched;
    private final boolean[] present = new boolean[9];

    HeartbloodScreen(HeartbloodMessages.Panel panel) {
        super(label("title"));
        this.panel = panel;
    }

    private static Component label(String key, Object... args) {
        return Component.translatable(HeartbloodCircle.KEY + key, args);
    }

    private static Block block(int i) {
        return i == 4 ? Blocks.CHISELED_STONE_BRICKS : i % 2 == 0 ? Blocks.COPPER_GRATE : Blocks.STONE_BRICKS;
    }

    @Override protected void init() {
        x = (width - W) / 2;
        y = (height - H) / 2;
        inspect();
        addRenderableWidget(new Action(y + 32, Rite.STORM_SIGHT, panel.storm()));
        addRenderableWidget(new Action(y + 91, Rite.FEATHERFALL, panel.feather()));
    }

    @Override public Component getNarrationMessage() {
        return title.copy().append(" ").append(label(formed ? "inventory" : "plan"));
    }

    @Override public boolean isPauseScreen() { return false; }

    private void inspect() {
        formed = HeartbloodCircle.formed(minecraft.level, panel.pos());
        matched = 0;
        for (int i = 0; i < 9; i++) {
            BlockPos at = panel.pos().offset(i % 3 - 1, -1, i / 3 - 1);
            present[i] = formed || minecraft.level.getBlockState(at).is(block(i));
            if (present[i]) matched++;
        }
    }

    @Override public void tick() {
        if (minecraft.player == null || minecraft.level == null || !minecraft.player.canInteractWithBlock(panel.pos(), 0)
                || CraftingStumpBlock.kind(minecraft.level.getBlockState(panel.pos())) != StationKind.HEARTBLOOD_ALTAR) {
            onClose();
            return;
        }
        inspect();
        for (var child : children()) if (child instanceof Action button) button.refresh();
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        DuskArt.panel(g, x, y, W, H, 250);
        DuskArt.spaced(g, font, title, x + W / 2, y + 12, opaque(Dusk.HEADING), 1);
        DuskArt.rule(g, x + 11, y + 25, W - 22);
        g.drawCenteredString(font, label("base"), x + 53, y + 35, opaque(Dusk.TEXT));
        int hover = -1;
        for (int i = 0; i < 9; i++) {
            int left = x + 19 + i % 3 * CELL, top = y + 49 + i / 3 * CELL;
            DuskArt.slot(g, left, top, 22, 22);
            g.renderItem(new ItemStack(block(i)), left + 3, top + 3);
            if (present[i]) {
                DuskArt.box(g, left, top, 22, 22, opaque(Dusk.GILT_DIM));
                DuskArt.diamond(g, left + 18, top + 18, 2, opaque(Dusk.GILT_HI));
            } else {
                g.fill(left + 1, top + 1, left + 21, top + 21, DuskArt.argb(Dusk.SLOT, 100));
            }
            if (mx >= left && mx < left + 22 && my >= top && my < top + 22) {
                hover = i;
                DuskArt.box(g, left, top, 22, 22, opaque(Dusk.GILT_HI));
            }
        }
        DuskArt.bar(g, x + 20, y + 122, 66, 3, matched / 9f, Dusk.GILT, false);
        g.drawCenteredString(font, formed ? label("formed") : label("count", matched), x + 53, y + 132,
                opaque(formed ? Dusk.GILT_HI : Dusk.TEXT));
        DuskArt.rule(g, x + 11, y + 151, W - 22);
        Component help = label(formed ? "inventory" : matched == 9 ? "strike" : "build");
        g.drawCenteredString(font, help, x + W / 2, y + 162, opaque(Dusk.TEXT));
        super.render(g, mx, my, partial);
        if (hover >= 0) g.renderTooltip(font, label(present[hover] ? "placed" : "missing", block(hover).getName()), mx, my);
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        // Leave the world visible behind this compact panel.
    }

    private final class Action extends AbstractButton {
        private final Rite rite;
        private final Terms terms;
        private final ItemStack cost;
        private Component status;
        private String state;

        Action(int top, Rite rite, Terms terms) {
            super(HeartbloodScreen.this.x + 99, top, 195, 55, label(rite.key));
            this.rite = rite;
            this.terms = terms;
            cost = new ItemStack(terms.offering());
            refresh();
        }

        void refresh() {
            String next = !formed ? "incomplete" : !minecraft.player.isCreative() && panel.act() < terms.school().openAct() ? "locked"
                    : rite == Rite.FEATHERFALL && minecraft.player.hasEffect(MobEffects.SLOW_FALLING) ? "in_effect"
                    : terms.payment(minecraft.player).isEmpty() ? "short" : "cast";
            if (next.equals(state)) return;
            state = next;
            active = state.equals("cast");
            status = label(state, terms.school().openAct());
            Component detail = label(rite.key + ".detail", terms.seconds(), terms.radius());
            Component description = label("action", label(rite.key), detail, cost.getHoverName(), status);
            setMessage(description);
            setTooltip(Tooltip.create(description));
        }

        @Override public void onPress() {
            if (!active) return;
            PacketDistributor.sendToServer(new HeartbloodMessages.Cast(panel.pos(), rite));
            onClose();
        }

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            int l = getX(), t = getY();
            boolean lit = active && isHoveredOrFocused();
            int accent = rite == Rite.STORM_SIGHT ? Dusk.RARE : Dusk.UNCOMMON;
            g.fill(l, t, l + width, t + height, opaque(lit ? Dusk.BUTTON_LIT : Dusk.SLOT));
            DuskArt.box(g, l, t, width, height, opaque(lit ? Dusk.GILT_HI : Dusk.SLOT_EDGE));
            DuskArt.diamond(g, l + 9, t + 10, 3, opaque(accent));
            g.drawString(font, label(rite.key), l + 17, t + 6, opaque(Dusk.GILT_HI), false);
            Component school = Component.translatable("exile_core.spellcraft.school." + terms.school().id());
            g.drawString(font, school, l + width - 7 - font.width(school), t + 6, opaque(accent), false);
            g.drawString(font, label(rite.key + ".detail", terms.seconds(), terms.radius()), l + 7, t + 20, opaque(Dusk.TEXT), false);
            g.renderItem(cost, l + 5, t + 33);
            g.drawString(font, label("cost", cost.getHoverName()), l + 24, t + 37, opaque(Dusk.TEXT), false);
            int s = font.width(status);
            if (active) DuskArt.box(g, l + width - s - 16, t + 33, s + 10, 16, opaque(Dusk.GILT_DIM));
            g.drawString(font, status, l + width - s - 11, t + 37, opaque(active ? Dusk.GILT_HI : Dusk.MUTED), false);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }
}
