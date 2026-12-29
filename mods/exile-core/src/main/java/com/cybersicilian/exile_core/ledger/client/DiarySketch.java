package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.ledger.client.DiaryIndex.Entry;
import com.cybersicilian.exile_core.ledger.client.DiaryIndex.Tab;
import java.util.Locale;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;

/** Draw only from public entries. No entity, world, untranslated dialogue tree or translated string lookups. */
enum DiarySketch {
    PIE, DOORS, SHELL, FORGE, FISH, BELL, CHALK, SHEEP, LANTERN, PICK, QUILL, BOAT,
    STARS, BIRD, BREAD, POD, ROAD, WINDOW, INGOTS,
    SPRIG("diary/", 110, 44), VILLAGE("diary/", 220, 60);

    private final int width, height;
    private final ResourceLocation sprite;

    DiarySketch() { this("diary/sketch/", 192, 60); }

    DiarySketch(String folder, int width, int height) {
        this.width = width;
        this.height = height;
        sprite = LedgerScreen.sprite(folder + name().toLowerCase(Locale.ROOT));
    }

    boolean fits(int space, int free) { return space >= width && free >= height + 6; }

    void draw(LedgerCtx c, int x, int top, int foot) {
        int space = LedgerCtx.w();
        if (fits(space, foot - top))
            c.g().blitSprite(sprite, x + (space - width) / 2, top + (foot - top - height) / 2, width, height);
    }

    record Spread(DiarySketch left, DiarySketch right) {
        /** A full page can borrow the other margin. Never displace a line or repeat the same drawing. */
        Spread fit(int width, int leftRoom, int rightRoom) {
            boolean leftFits = left != null && left.fits(width, leftRoom);
            boolean rightFits = right != null && right.fits(width, rightRoom);
            if ((left == null || leftFits) && (right == null || rightFits)) return this;
            if (!rightFits && right != null && right.fits(width, leftRoom)) return new Spread(right, null);
            if (!leftFits && !rightFits && left != null && left.fits(width, rightRoom)) return new Spread(null, left);
            return new Spread(leftFits ? left : null, rightFits ? right : null);
        }
    }

    static Spread of(Entry e) {
        Entry who = e.tab == Tab.PEOPLE ? e : e.contact;
        DiarySketch personal = who == null ? null : memory(who);
        DiarySketch trade = who == null ? null : find(who.subtitle, DiarySketch::work);
        DiarySketch task = e.tab == Tab.QUESTS || e.mark.equals("✓") ? find(e.title, DiarySketch::task) : null;
        DiarySketch left = personal != null ? personal : trade;
        if (left == task) left = null;
        if (left == null && task == null) left = SPRIG;
        return new Spread(left, task);
    }

    private static DiarySketch memory(Entry who) {
        // Days are newest first, exchanges within each day oldest first.
        for (var day : who.days.values()) {
            for (var exchange : day.reversed()) {
                var motif = find(exchange.reply(), DiarySketch::story);
                if (motif != null) return motif;
            }
        }
        return null;
    }

    private static DiarySketch find(Component line, Function<String, DiarySketch> table) {
        if (line.getContents() instanceof TranslatableContents translation) {
            var hit = table.apply(translation.getKey());
            if (hit != null) return hit;
        }
        for (Component part : line.getSiblings()) {
            var hit = find(part, table);
            if (hit != null) return hit;
        }
        return null;
    }

    private static DiarySketch story(String key) {
        return switch (key) {
            case "exile_legends.favours.kin.smallfolk.story", "exile_legends.favours.kin.smallfolk.reply" -> DOORS;
            case "exile_legends.favours.kin.human.story" -> POD;
            case "exile_legends.favours.chat.settler.supper.line" -> PIE;
            case "exile_legends.favours.chat.holdfolk.supper.line" -> SHELL;
            case "exile_legends.favours.chat.starwatch.supper.line" -> STARS;
            case "exile_legends.favours.chat.artificer.supper.line" -> BIRD;
            case "exile_legends.favours.chat.hollowed.supper.line" -> BREAD;
            default -> null;
        };
    }

    private static DiarySketch work(String key) {
        if (!key.startsWith("exile_commons.trade.")) return null;
        return switch (key.substring("exile_commons.trade.".length())) {
            case "farmer", "gardener" -> SPRIG;
            case "fisher", "salter" -> FISH;
            case "shepherd", "tailor", "dyer" -> SHEEP;
            case "smith", "armorer", "weaponsmith", "toolsmith", "mechanic" -> FORGE;
            case "guard", "lamplighter", "hunter" -> LANTERN;
            case "miner", "mason", "collier" -> PICK;
            case "scribe", "cartographer", "bookbinder" -> QUILL;
            case "cook", "butcher", "preserver", "brewer" -> BREAD;
            case "woodcutter", "builder", "fletcher" -> VILLAGE;
            case "glassblower" -> WINDOW;
            case "cleric" -> BELL;
            default -> null;
        };
    }

    private static DiarySketch task(String key) {
        return switch (key) {
            case "exile_legends.favours.chalk.title" -> CHALK;
            case "exile_legends.favours.reeds.title" -> FISH;
            case "exile_legends.favours.bells.title" -> BELL;
            case "exile_legends.favours.line.title" -> PICK;
            case "exile_legends.favours.ferry.title" -> BOAT;
            case "exile_legends.favours.lanterns.title", "exile_legends.favours.vigil.title" -> LANTERN;
            case "exile_legends.favours.signal.title" -> WINDOW;
            case "exile_legends.favours.road.title" -> ROAD;
            case "exile_legends.favours.echo.title" -> VILLAGE;
            case "exile_legends.favours.roll.title" -> QUILL;
            case "exile_legends.favours.fold.title" -> SHEEP;
            case "exile_legends.favours.table.title" -> PIE;
            case "exile_legends.favours.seed.title", "item.minecraft.wheat" -> SPRIG;
            case "item.minecraft.iron_ingot", "item.minecraft.gold_ingot", "item.minecraft.copper_ingot" -> INGOTS;
            default -> null;
        };
    }
}
