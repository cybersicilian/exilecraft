package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.body.Treatments;
import com.cybersicilian.exile.rules.body.Treatments.Treatment;
import com.cybersicilian.exile_core.alchemy.AlchemyStock;
import com.cybersicilian.exile_core.body.BodyClientState;
import com.cybersicilian.exile_core.body.BodyInit;
import com.cybersicilian.exile_core.body.BodySync;
import com.cybersicilian.exile_core.body.GrimeSync;
import com.cybersicilian.exile_core.body.client.BodyClient;
import com.cybersicilian.exile_core.character.CharacterVerbs;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.ledger.client.BodyPlates.Spot;
import com.cybersicilian.exile_core.ui.client.BuffLayout;
import com.cybersicilian.exile_core.ui.client.BuffTray;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Body page. On the left an anatomical plate of your own species ({@link BodyPlates}), each part washed in the colour
 * of its health and labelled in the margin with what is worn on it and what dresses its wounds. On the right what ails
 * you, what each thing does and what cures it, and the effects on you now.
 */
final class BodyPage {
    /** The label's line, in plate pixels from the plate's top, in BodyPart order; heads, left arms and left legs go on the left. */
    private static final int[] LABEL_Y = {22, 46, 84, 104, 146, 162};
    private static final int BROKEN = 0x6A1A1A, EFFECT = 18;
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private BodyPage() {}

    static void draw(LedgerCtx c) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        BodySync s = BodyClientState.get();
        plate(c, p, s);
        int y = condition(c, p, s);
        effects(c, y + 8);
    }

    // ---- The plate -------------------------------------------------------------------------------------------

    private static void plate(LedgerCtx c, LocalPlayer p, BodySync s) {
        String species = p.getData(Characters.DATA).species();
        c.header(tr("body"), c.lx());
        BodyPlates.Plate plate = BodyPlates.of(species);
        BodyClient.Readout now = BodyClient.readout(p);
        int top = c.top() + 20, x = c.lx() + (w() - BodyPlates.W) / 2, y = top + Math.max(4, (c.bottom() - top - BodyPlates.H) / 2);
        if (!s.present()) c.wrap(tr("no_limbs"), c.lx(), c.bottom() - 20, FADED);
        for (BodyPart part : BodyPart.values()) {
            plate.wash(c.g(), part, x, y, now.broken(part.ordinal()) ? BROKEN : BodyClient.tint(now.health()[part.ordinal()]));
        }
        plate.ink(c.g(), x, y);
        for (BodyPart part : BodyPart.values()) {
            Spot at = plate.spot(part);
            label(c, p, part, species, now, x + at.px(), y + at.py(), y + LABEL_Y[part.ordinal()]);
            c.hot().add(x + at.x(), y + at.y(), at.w(), at.h(), null, tip(p, part, species, now));
        }
    }

    /** A part's label in the margin: its name and health over a line to it, and under the line what is on it. */
    private static void label(LedgerCtx c, LocalPlayer p, BodyPart part, String species, BodyClient.Readout now, int px, int py, int y) {
        boolean left = part == BodyPart.HEAD || part.side == BodyPart.Side.LEFT;
        int width = (w() - BodyPlates.W) / 2 - 1, x = left ? c.lx() : c.lx() + w() - width, i = part.ordinal();
        int pct = Math.round(now.health()[i] * 100), colour = pct < 50 ? RED_INK : INK;
        GuiGraphics g = c.g();
        String health = pct + "%";
        LedgerInk.text(g, c.font(), Component.literal(c.font().plainSubstrByWidth(name(part, species).getString(), width - c.font().width(health) - 3)), x, y - 9, INK);
        c.right(health, x + width, y - 9, colour);
        g.fill(x, y, x + width, y + 1, FADED);
        line(g, left ? x + width : x, y, px, py);
        g.fill(px - 1, py - 1, px + 2, py + 2, INK);
        int at = x;
        for (ItemStack stack : on(p, part, now)) {
            g.renderItem(stack, at, y + 3);
            at += 17;
        }
        c.hot().add(x, y - 10, width, 30, null, tip(p, part, species, now));
    }

    /** A pen line, a pixel at a time. */
    private static void line(GuiGraphics g, int x0, int y0, int x1, int y1) {
        int n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= n; i++) {
            int x = x0 + Math.round((x1 - x0) * i / (float) Math.max(1, n)), y = y0 + Math.round((y1 - y0) * i / (float) Math.max(1, n));
            g.fill(x, y, x + 1, y + 1, FADED);
        }
    }

    /** What is on a part: the armour that covers it, then its bandage and splint. */
    private static List<ItemStack> on(LocalPlayer p, BodyPart part, BodyClient.Readout now) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack worn = p.getItemBySlot(SLOTS[i]);
            if (part.coveredBy(BodyPart.ArmorSlot.values()[i]) && !worn.isEmpty()) out.add(worn);
        }
        if (now.bandaged(part.ordinal())) out.add(BodyInit.BANDAGE.toStack());
        if (now.splinted(part.ordinal())) out.add(BodyInit.SPLINT.toStack());
        return out;
    }

    /** A part's name as its species says it (a Coilkin has coils for legs). */
    private static Component name(BodyPart part, String species) {
        String key = "exile_core.body.part." + part.id(), plain = Component.translatable(key).getString();
        String said = species.isEmpty() ? plain : Component.translatableWithFallback(key + "." + species, plain).getString();
        return Component.literal(said.isEmpty() ? said : Character.toUpperCase(said.charAt(0)) + said.substring(1));
    }

    private static List<Component> tip(LocalPlayer p, BodyPart part, String species, BodyClient.Readout now) {
        int i = part.ordinal();
        MutableComponent head = tr("part", name(part, species), Math.round(now.health()[i] * 100)).copy();
        if (now.bandaged(i)) head.append(tr("bandaged"));
        if (now.splinted(i)) head.append(tr("splinted"));
        List<Component> out = new ArrayList<>(List.of(head));
        if (BodyClientState.get().present() && now.health()[i] < 1) {
            if (Characters.has(p, CharacterVerbs.UNMENDABLE)) out.add(tr("care.unmendable"));
            else care(out, part, now);
        }
        for (ItemStack stack : on(p, part, now)) if (!stack.is(BodyInit.BANDAGE) && !stack.is(BodyInit.SPLINT)) out.add(stack.getHoverName().copy().withStyle(ChatFormatting.GRAY));
        return out;
    }

    private static void care(List<Component> out, BodyPart part, BodyClient.Readout now) {
        int i = part.ordinal();
        boolean bandage = !now.bandaged(i) && Treatments.allowed(Treatment.BANDAGE, part);
        boolean splint = !now.splinted(i) && Treatments.allowed(Treatment.SPLINT, part);
        if (bandage || splint) out.add(tr(bandage && splint ? "care.either" : bandage ? "care.bandage" : "care.splint"));
        if (Treatments.allowed(Treatment.REST, part)) {
            boolean needsSplint = part.isLeg() && now.health()[i] <= 0 && !now.splinted(i);
            out.add(tr(needsSplint ? "care.broken_leg" : "care.rest"));
        }
        if (Treatments.allowed(Treatment.BED, part)) out.add(tr("care.bed"));
        if (now.bandaged(i) || now.splinted(i)) out.add(tr("care.flask"));
    }

    // ---- What ails you ---------------------------------------------------------------------------------------

    private static int condition(LedgerCtx c, LocalPlayer p, BodySync s) {
        int x = c.rx(), y = c.top() + 20;
        c.header(tr("condition"), x);
        if (s.load() > 0 || s.medicines() != 0) {
            int left = x + w() - 54;
            c.g().renderItem(new ItemStack(Items.GLASS_BOTTLE), left, c.top());
            for (int i = 0; i < 6; i++) {
                int at = left + 17 + 6 * i;
                c.g().fill(at, c.top() + 4, at + 4, c.top() + 12, FADED);
                c.g().fill(at + 1, c.top() + 5, at + 3, c.top() + 11,
                        i < s.load() ? (i >= 4 ? RED_INK : INK) : 0xffead9b4);
            }
            c.hot().add(left, c.top(), 54, 16, null, com.cybersicilian.exile_core.body.RemedyItem.status(s));
        }
        int from = y;
        for (Sickness k : Sickness.values()) if ((s.sick() & 1 << k.ordinal()) != 0) y = sickness(c, k, s.relieved(k), x, y);
        if (s.noSprint()) y = state(c, effect(MobEffects.MOVEMENT_SLOWDOWN), tr("no_sprint"), x, y);
        if (s.blur() > 0.01f) y = state(c, effect(MobEffects.BLINDNESS), tr("blurred"), x, y);
        if (GrimeSync.shownGrimy(p)) y = state(c, (g, ix, iy) -> g.renderItem(new ItemStack(Items.MUD), ix + 1, iy + 1), tr("grimy"), x, y);
        if (y == from) y = c.wrap(tr("not_sick"), x, y, FADED);
        return y;
    }

    /** A sickness: its drop as the HUD shows it, its name and what it does, then what cures it. Returns the y under it. */
    private static int sickness(LedgerCtx c, Sickness k, boolean relieved, int x, int y) {
        GuiGraphics g = c.g();
        g.pose().pushPose();
        g.pose().translate(x + 4, y + 3, 0);
        g.pose().scale(2, 2, 1);
        BodyClient.drop(g, 0, 0, k);
        g.pose().popPose();
        LedgerInk.text(g, c.font(), Component.translatable("exile_core.body.sickness." + k.id()), x + 22, y + 5, RED_INK);
        int at = x + w();
        List<Component> does = new ArrayList<>();
        if (k.nausea && !relieved) at = does(does, c, effect(MobEffects.CONFUSION), "nausea", at, y);
        if (k.slows) at = does(does, c, effect(MobEffects.MOVEMENT_SLOWDOWN), "slow", at, y);
        if (k.drainsStamina) at = does(does, c, (gg, ix, iy) -> gg.blitSprite(LedgerScreen.sprite("stat/stamina"), ix + 1, iy + 1, 16, 16), "stamina", at, y);
        if (k.slowsHealing) does(does, c, (gg, ix, iy) -> gg.blitSprite(ResourceLocation.withDefaultNamespace("hud/heart/withered_full"), ix + 4, iy + 4, 9, 9), "healing", at, y);
        c.hot().add(x, y, w(), 19, null, does);
        ItemStack cure = new ItemStack(cure(k.cure));
        g.renderItem(cure, x + 1, y + 19);
        if (k.cure != Sickness.Cure.TOWN_HEALER)   // a thing you make: one click to what makes it (#2554); a healer is found, not made
            c.hot().add(x, y + 19, 18, 18, LedgerRecipes.making(cure), List.of(cure.getHoverName(), LedgerRecipes.makingTip()));
        int under = LedgerInk.wrap(g, c.font(), tr("cure." + k.cure.name().toLowerCase(Locale.ROOT)), x + 22, y + 23, w() - 22, FADED);
        y = Math.max(y + 37, under + 2);
        var herb = AlchemyStock.remedy(k);
        if (herb != null) {
            ItemStack dose = herb.getDefaultInstance();
            g.renderItem(dose, x + 1, y);
            Component label = tr(relieved ? "herb.taken" : "herb.ready", dose.getHoverName());
            int bottom = LedgerInk.wrap(g, c.font(), label, x + 22, y + 4, w() - 22, INK);
            int height = Math.max(18, bottom - y + 2);
            c.hot().add(x, y, w(), height, null, List.of(herb.found(),
                    Component.translatable("exile_core.herb." + k.id()),
                    Component.translatable(relieved ? "exile_core.herb.once" : "exile_core.herb.use"),
                    Component.translatable("exile_core.herb.tonic"), Component.translatable("exile_core.herb.grind")));
            y += height;
        }
        g.fill(x, y, x + w(), y + 1, PAPER_EDGE);
        return y + 3;
    }

    private static int does(List<Component> words, LedgerCtx c, Icon icon, String key, int right, int y) {
        icon.draw(c.g(), right - EFFECT, y);
        words.add(tr("does." + key));
        return right - EFFECT - 2;
    }

    private static int state(LedgerCtx c, Icon icon, Component words, int x, int y) {
        icon.draw(c.g(), x, y);
        int under = LedgerInk.wrap(c.g(), c.font(), words, x + 22, y + 5, w() - 22, RED_INK);
        y = Math.max(y + EFFECT + 2, under + 2);
        c.g().fill(x, y, x + w(), y + 1, PAPER_EDGE);
        return y + 3;
    }

    private static Item cure(Sickness.Cure cure) {
        return switch (cure) {
            case RESTORATIVE_FLASK -> Items.POTION;
            case GOOD_HOME_BED -> Items.RED_BED;
            case MEDICINAL_DISH -> Items.RABBIT_STEW;
            case TOWN_HEALER -> Items.BELL;
            case IODINE_DRAUGHT -> Items.HONEY_BOTTLE;
            case SEALED_ROOM_BED -> Items.IRON_DOOR;
            case CHARCOAL_DRAUGHT -> Items.CHARCOAL;
        };
    }

    /** Draws an 18 px picture. */
    @FunctionalInterface
    private interface Icon {
        void draw(GuiGraphics g, int x, int y);
    }

    private static Icon effect(Holder<MobEffect> e) {
        return (g, x, y) -> g.blit(x, y, 0, EFFECT, EFFECT, Minecraft.getInstance().getMobEffectTextures().get(e));
    }

    /** The effects on you now, as the inventory's tray shows them: icons and their time, the words on hover. */
    private static void effects(LedgerCtx c, int y) {
        int x = c.rx();
        LedgerInk.header(c.g(), c.font(), tr("effects"), x, y);
        y += 22;
        List<MobEffectInstance> all = BuffTray.buffs();
        if (all.isEmpty()) {
            LedgerInk.text(c.g(), c.font(), tr("no_effects"), x, y, FADED);
            return;
        }
        int step = BuffLayout.CELL_W + 8, perRow = Math.max(1, w() / step);
        int rows = Mth.positiveCeilDiv(all.size(), perRow), fits = Math.max(1, (c.bottom() - y) / BuffLayout.CELL_H);
        for (int i = 0; i < Math.min(all.size(), Math.min(rows, fits) * perRow); i++) {
            int cx = x + i % perRow * step, cy = y + i / perRow * BuffLayout.CELL_H;
            BuffTray.cell(c.g(), all.get(i), cx, cy);
            c.hot().add(cx, cy, BuffLayout.CELL_W, BuffLayout.CELL_H, null, BuffTray.lines(all.get(i)));
        }
    }
}
