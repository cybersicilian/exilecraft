package com.cybersicilian.exile_core.alchemy.client;

import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlock;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.alchemy.CauldronView;
import com.cybersicilian.exile_core.alchemy.HandTable;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * The strip of tools under the scheme (Ian, 2026-12-06: "better visual cues what items to use"). Every thing the pot
 * takes stands in a slot as its own item: fire, an ingredient, a salt, paddle, ladle, bellows, the vessel this brew
 * bottles into, paper. What would do nothing now is greyed; what you hold is framed in brass; the one step that moves
 * the brew on is framed in a pulsing ember. One plain line under it says what the held thing does here, or, with
 * nothing useful in hand, what to pick up next.
 */
final class SchemeTools {
    static final int SLOT = 20, GAP = 2, LINE_GAP = 2;
    /** The strip's height under the sheet: the row of slots and the tag with its line. */
    static final int HEIGHT = SLOT + LINE_GAP + SchemeOverlay.TAG_H;
    private static final int BRASS = 0xFFC8A040, DIM = 0xB0EADCB8, FRAME = 0xFF7A6448;

    private SchemeTools() {}

    /** One slot: the item shown, the line's key, whether it does anything now, and which held stacks count as it. */
    private record Slot(ItemStack icon, String key, boolean live, Predicate<ItemStack> is) {}

    /** What the pot can do now, read from its view. {@code inField}: the bellows would brew an effect where it sits. */
    private record State(boolean fire, boolean ready, boolean flask, boolean fresh, boolean centred, boolean stirrable,
                         boolean inField, boolean taking) {}

    /** Draws the strip at {@code y}, centred on a sheet {@code width} wide from {@code x0}. */
    static void draw(GuiGraphics g, Font font, CauldronView v, Player player, Level level, BlockPos pos, int x0, int y,
                     int width, boolean inField) {
        boolean ready = !v.ready().isEmpty();
        State s = new State(AlchemistCauldronBlock.heated(level, pos), ready, "flask".equals(v.ready()), v.fresh(),
                Math.abs(v.markerX()) + Math.abs(v.markerY()) < 0.05f, !v.fresh() && (!v.preview() || v.path().length > 0),
                inField, !ready && !v.bottling());
        List<Slot> slots = slots(s, player);
        int next = next(s, slots);
        ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
        int held = -1;
        for (int i = 0; i < slots.size() && held < 0; i++) if (slots.get(i).is.test(main)) held = i;
        for (int i = 0; i < slots.size() && held < 0; i++) if (slots.get(i).is.test(off)) held = i;

        int rowW = slots.size() * (SLOT + GAP) - GAP, x = x0 + (width - rowW) / 2;
        boolean pulse = (level.getGameTime() / 8) % 2 == 0;
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            int sx = x + i * (SLOT + GAP);
            int frame = i == held ? BRASS : i == next ? (pulse ? SchemeChart.EMBER : SchemeChart.EMBER_DARK) : FRAME;
            g.fill(sx, y, sx + SLOT, y + SLOT, frame);
            g.fill(sx + 1, y + 1, sx + SLOT - 1, y + SLOT - 1, SchemeChart.PAPER);
            if (i == held || i == next) g.fill(sx + 1, y + 1, sx + SLOT - 1, y + 2, frame);   // a thicker lip on top
            g.renderItem(slot.icon, sx + 2, y + 2);
            if (!slot.live) {   // greyed under a wash of paper, above the item
                g.pose().pushPose();
                g.pose().translate(0, 0, 300);   // over the item, which draws at 150 and up
                g.fill(sx + 1, y + 1, sx + SLOT - 1, y + SLOT - 1, DIM);
                g.pose().popPose();
            }
        }

        Component line = line(s, slots, held, next, v, main, off);
        if (line == null) return;
        int w = Math.min(width, font.width(line) + 16), ty = y + SLOT + LINE_GAP;
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        SchemeOverlay.tag(g, x0 + (width - w) / 2, ty, w);
        String text = font.plainSubstrByWidth(line.getString(), w - 12);
        g.drawString(font, text, x0 + (width - font.width(text)) / 2, ty + SchemeOverlay.TAG_H / 2 - 4, SchemeChart.INK, false);
        g.pose().popPose();
    }

    private static List<Slot> slots(State s, Player player) {
        List<Slot> out = new ArrayList<>(8);
        out.add(new Slot(new ItemStack(Items.CAMPFIRE), "fire", !s.fire, st -> false));
        out.add(new Slot(sample(player, false), "ingredient", s.taking, st -> isHand(st, false)));
        out.add(new Slot(sample(player, true), "salt", s.taking && !s.fresh, st -> isHand(st, true)));
        out.add(new Slot(new ItemStack(AlchemyRegistry.PADDLE.get()), "paddle", s.taking && s.stirrable,
                st -> st.is(AlchemyRegistry.PADDLE.get())));
        out.add(new Slot(new ItemStack(AlchemyRegistry.LADLE.get()), "ladle", s.taking && !s.fresh && !s.centred,
                st -> st.is(AlchemyRegistry.LADLE.get())));
        out.add(new Slot(new ItemStack(AlchemyRegistry.BELLOWS.get()), "bellows", s.taking && s.fire && s.inField,
                st -> st.is(AlchemyRegistry.BELLOWS.get())));
        out.add(new Slot(new ItemStack(s.flask ? AlchemyRegistry.FLASK_BODY.get() : Items.GLASS_BOTTLE),
                s.flask ? "flask" : "vial", s.ready,
                st -> st.is(Items.GLASS_BOTTLE) || st.is(AlchemyRegistry.FLASK_BODY.get())));
        ItemStack sheet = player.getMainHandItem();
        if (!RoleMaterials.blankSheet(sheet)) sheet = player.getOffhandItem();
        out.add(new Slot(RoleMaterials.blankSheet(sheet) ? sheet.copyWithCount(1) : new ItemStack(RoleMaterials.PARCHMENT.get()),
                "paper", s.ready, RoleMaterials::blankSheet));
        return out;
    }

    /** The one step that moves the brew on: bottle a finished brew, light the fire, brew the field, stir, add. */
    private static int next(State s, List<Slot> slots) {
        String key = s.ready ? (s.flask ? "flask" : "vial") : !s.fire ? "fire" : s.inField ? "bellows"
                : s.stirrable ? "paddle" : "ingredient";
        for (int i = 0; i < slots.size(); i++) if (slots.get(i).key.equals(key)) return i;
        return -1;
    }

    /** What the held thing does here; with nothing useful in hand, the next step's line. */
    private static Component line(State s, List<Slot> slots, int held, int next, CauldronView v, ItemStack main, ItemStack off) {
        if (held >= 0) {
            Slot slot = slots.get(held);
            if (slot.key.equals("vial") || slot.key.equals("flask")) {
                boolean flaskBody = main.is(AlchemyRegistry.FLASK_BODY.get()) || off.is(AlchemyRegistry.FLASK_BODY.get());
                if (s.ready && flaskBody != s.flask) return key(s.flask ? "needs_flask" : "needs_vial");
            }
            if (slot.live) {
                return v.vials() > 0 && s.ready ? key("tool." + slot.key + ".left", v.vials()) : key("tool." + slot.key);
            }
            if (s.ready) return key("tool.done");
            return key("tool." + slot.key + ".idle");
        }
        return next < 0 ? null : key("tool." + slots.get(next).key + ".next");
    }

    private static Component key(String k, Object... args) { return Component.translatable("exile_core.alchemy." + k, args); }

    /** Whether the stack goes in as an ingredient (salt false) or a salt (salt true). */
    private static boolean isHand(ItemStack stack, boolean salt) {
        HandTable.Entry e = HandTable.of(stack);
        return e != null && e.salt() == salt;
    }

    /** The slot's picture: the ingredient or salt in hand, else the first in the table that names a plain item. */
    private static ItemStack sample(Player player, boolean salt) {
        if (isHand(player.getMainHandItem(), salt)) return player.getMainHandItem().copyWithCount(1);
        if (isHand(player.getOffhandItem(), salt)) return player.getOffhandItem().copyWithCount(1);
        for (HandTable.Entry e : HandTable.entries()) {
            if (e.salt() != salt) continue;
            for (String id : e.items()) {
                ResourceLocation rl = id.startsWith("#") ? null : ResourceLocation.tryParse(id);
                Item item = rl == null ? null : BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
                if (item != null && item != Items.AIR) return new ItemStack(item);
            }
        }
        return new ItemStack(salt ? Items.SUGAR : Items.WHEAT_SEEDS);
    }
}
