package com.cybersicilian.exile_core.ui.client.dusk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * The words on a card that have a card of their own ({@link CardStack}): a modifier, effect, enchantment, attribute,
 * augment, spell or tool stat whose language file describes it beside its name ({@code <key>.description}, {@code .desc} or
 * {@code .guide}), whichever mod it comes from. Nothing is written here; a term joins by having that second line.
 */
public final class Glossary {
    private static final Set<String> KINDS = Set.of("modifier", "effect", "enchantment", "attribute", "augment", "spell", "tool_stat", "affix", "ritual");
    private static final String[] SUFFIXES = {".description", ".desc", ".guide"};
    /** Shorter names are too often ordinary words. */
    private static final int MIN_NAME = 4;

    /** The language the rest was read from. */
    private static Map<String, String> read = Map.of();
    private static Map<String, String> described = Map.of(), keyByName = Map.of();
    @Nullable private static Pattern names;

    private Glossary() {}

    @FunctionalInterface
    public interface TermConsumer {
        void accept(String id, String title, String definition);
    }

    /** Share the active language's definitions with the journal without exposing the mutable lookup cache. */
    public static void forEachTerm(TermConsumer consumer) {
        described().forEach((key, definition) -> consumer.accept(key, name(read.get(key)), definition));
    }

    /** The component with every described term underlined in place and opening its card. */
    static Component link(Component c) {
        MutableComponent out;
        Style style = c.getStyle();
        if (c.getContents() instanceof TranslatableContents t) {
            Object[] args = t.getArgs().clone();
            for (int i = 0; i < args.length; i++) if (args[i] instanceof Component a) args[i] = link(a);
            out = MutableComponent.create(new TranslatableContents(t.getKey(), t.getFallback(), args));
            String term = term(t.getKey());
            if (term != null && style.getHoverEvent() == null) style = opening(style, term);
        } else {
            out = MutableComponent.create(c.getContents());
        }
        out.setStyle(style);
        for (Component s : c.getSiblings()) out.append(link(s));
        return out;
    }

    /** What a hover on the component opens: a described term's name and description, else the component itself. */
    static Component card(Component of) {
        if (!(of.getContents() instanceof TranslatableContents t)) return of;
        String text = described().get(t.getKey());
        if (text == null) return of;
        return Component.empty()
                .append(Component.literal(name(read.getOrDefault(t.getKey(), t.getKey()))).withStyle(Style.EMPTY.withColor(Dusk.HEADING)))
                .append("\n").append(words(text, t.getKey()));
    }

    /** The described term a line's key names: itself, or what it is a level of ({@code modifier.tconstruct.sharpness.2}). */
    @Nullable
    private static String term(String key) {
        if (described().containsKey(key)) return key;
        int dot = key.lastIndexOf('.');
        if (dot < 0 || !key.substring(dot + 1).chars().allMatch(Character::isDigit)) return null;
        return described().containsKey(key.substring(0, dot)) ? key.substring(0, dot) : null;
    }

    /** A term's name as a heading: some are written with the colon that leads to their figure. */
    private static String name(String s) {
        String n = s.strip();
        return n.endsWith(":") ? n.substring(0, n.length() - 1) : n;
    }

    private static Style opening(Style style, String key) {
        return style.withUnderlined(true).withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable(key)));
    }

    /** A description with the terms it names linked; a capital that only starts a sentence is not a name. */
    private static Component words(String text, String self) {
        MutableComponent out = Component.empty().withStyle(Style.EMPTY.withColor(Dusk.TEXT));
        if (names == null) return out.append(text);
        Matcher m = names.matcher(text);
        int at = 0;
        while (m.find()) {
            String key = keyByName.get(m.group());
            if (key.equals(self) || startsSentence(text, m.start())) continue;
            out.append(text.substring(at, m.start())).append(Component.literal(m.group()).withStyle(opening(Style.EMPTY, key)));
            at = m.end();
        }
        return out.append(text.substring(at));
    }

    private static boolean startsSentence(String text, int at) {
        int i = at - 1;
        while (i >= 0 && Character.isWhitespace(text.charAt(i))) i--;
        return i < 0 || ".!?:\n".indexOf(text.charAt(i)) >= 0;
    }

    private static Map<String, String> described() {
        Map<String, String> data = Language.getInstance().getLanguageData();
        if (data == read) return described;
        read = data;
        Map<String, String> found = new HashMap<>(), keys = new HashMap<>();
        for (Map.Entry<String, String> e : data.entrySet()) {
            String key = e.getKey(), text = e.getValue();
            int dot = key.indexOf('.');
            if (dot < 0 || !KINDS.contains(key.substring(0, dot)) || text.isBlank() || text.indexOf('%') >= 0) continue;
            for (String suffix : SUFFIXES) {
                if (!key.endsWith(suffix)) continue;
                String term = key.substring(0, key.length() - suffix.length()), name = data.get(term);
                if (name == null || name.equals(text)) break;
                found.putIfAbsent(term, text);
                if (name(name).length() >= MIN_NAME) keys.putIfAbsent(name(name), term);
                break;
            }
        }
        List<String> longest = new ArrayList<>(keys.keySet());
        longest.sort(Comparator.comparingInt(String::length).reversed());
        names = longest.isEmpty() ? null : Pattern.compile("\\b(?:" + String.join("|", longest.stream().map(Pattern::quote).toList()) + ")\\b");
        keyByName = keys;
        return described = found;
    }
}
