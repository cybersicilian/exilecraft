package com.cybersicilian.exile_core.character.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;

import com.cybersicilian.exile_core.ui.client.BlockedSlot;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;

/** A 16-pixel picture of something the creation sheet offers (docs/feedback.md, Icons before words). */
@FunctionalInterface
interface Icon {
    int SIZE = 16;

    void draw(GuiGraphics g, int x, int y);

    /** A species: its own head, as the figure is drawn. */
    static Icon species(String id) { return (g, x, y) -> Figure.portrait(g, id, x, y); }

    /** A species' racial verb, what it does that others can't. */
    static Icon verb(String species) { return sprite("species/" + species + "/verb"); }

    /** A species' racial price, what it pays for its verb. */
    static Icon price(String species) { return sprite("species/" + species + "/price"); }

    static Icon background(String id) { return sprite("background/" + id); }

    static Icon boon(String id) { return sprite("perk/" + id); }

    /** An origin, the Background page's life before the pod. */
    static Icon origin(String id) { return sprite("origin/" + id); }

    static Icon flaw(String id) { return sprite("flaw/" + id); }

    /** An armour place a species' body takes nothing in (an EquipmentSlot name): its outline, struck out. */
    static Icon bare(String slot) {
        EquipmentSlot place = EquipmentSlot.byName(slot);
        return (g, x, y) -> BlockedSlot.struck(g, x, y, place);
    }

    /** Every armour place a body refuses at once, at half size: head and chest above, legs and feet below. */
    static Icon bare(List<String> slots) {
        return (g, x, y) -> {
            for (String slot : slots) {
                int k = List.of("head", "chest", "legs", "feet").indexOf(slot);
                g.pose().pushPose();
                g.pose().translate(x + (k % 2) * SIZE / 2f, y + (k / 2) * SIZE / 2f, 0);
                g.pose().scale(0.5f, 0.5f, 1f);
                bare(slot).draw(g, 0, 0);
                g.pose().popPose();
            }
        };
    }

    /** A place for a trait not taken yet: a dotted frame. */
    Icon SLOT = (g, x, y) -> {
        for (int i = 1; i < SIZE - 1; i += 2) {
            g.fill(x + i, y + 1, x + i + 1, y + 2, PAPER_EDGE);
            g.fill(x + i, y + SIZE - 2, x + i + 1, y + SIZE - 1, PAPER_EDGE);
            g.fill(x + 1, y + i, x + 2, y + i + 1, PAPER_EDGE);
            g.fill(x + SIZE - 2, y + i, x + SIZE - 1, y + i + 1, PAPER_EDGE);
        }
    };

    /** This picture with another at half size in its lower right corner: where it comes from. */
    default Icon badged(Icon from) {
        return (g, x, y) -> {
            draw(g, x, y);
            g.pose().pushPose();
            g.pose().translate(x + SIZE / 2f + 1, y + SIZE / 2f + 1, 0);
            g.pose().scale(0.5f, 0.5f, 1f);
            from.draw(g, 0, 0);
            g.pose().popPose();
        };
    }

    /** One of Exile Core's GUI sprites (tools/skills/skill_icons.py draws them). */
    private static Icon sprite(String path) {
        ResourceLocation at = ResourceLocation.fromNamespaceAndPath("exile_core", path);
        return (g, x, y) -> {
            // a picture not drawn yet shows the dotted slot, never the missing-texture checks
            if (Minecraft.getInstance().getGuiSprites().getSprite(at).contents().name().equals(MissingTextureAtlasSprite.getLocation())) {
                SLOT.draw(g, x, y);
            } else {
                g.blitSprite(at, x, y, SIZE, SIZE);
            }
        };
    }
}
