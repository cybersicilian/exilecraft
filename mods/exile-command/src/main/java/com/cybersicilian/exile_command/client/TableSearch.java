package com.cybersicilian.exile_command.client;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import org.lwjgl.glfw.GLFW;

/** A live filter over an immutable snapshot. Render, scroll and hit testing all share the same visible list. */
final class TableSearch<T> {
    private final Function<T, String> name;
    private final Runnable changed;
    private List<T> last, visible;
    private String query = "";
    private boolean typing, retain;

    TableSearch(Function<T, String> name, Runnable changed) {
        this.name = name;
        this.changed = changed;
    }

    List<T> rows(List<T> source) {
        if (query.isBlank()) return source;
        if (last != source) {
            var words = query.strip().toLowerCase(Locale.ROOT).split(" +");
            visible = source.stream().filter(row -> {
                String value = name.apply(row).toLowerCase(Locale.ROOT).replace('_', ' ');
                return Arrays.stream(words).allMatch(value::contains);
            }).toList();
            last = source;
        }
        return visible;
    }

    TableSearch<T> retainOnBack() { retain = true; return this; }
    String value() { return query; }
    boolean filtered() { return !query.isEmpty(); }

    void replace(String value) {
        blur();
        String text = value.strip().replace('_', ' ');
        if (text.length() > 48) text = text.substring(0, 48);
        if (!query.equals(text)) set(text);
    }

    void invalidate() { last = visible = null; }
    boolean typing() { return typing; }
    void start() { typing = true; }
    void blur() { typing = false; }

    String title(String label) {
        if (!filtered() && !typing) return label + "   /";
        return "/ " + query + (typing ? "_" : "");
    }

    void reset() {
        blur();
        query = "";
        invalidate();
    }

    void clear() {
        blur();
        if (filtered()) set("");
    }

    private void set(String value) {
        query = value;
        last = visible = null;
        changed.run();
    }

    boolean key(int key, boolean control) {
        if (key == GLFW.GLFW_KEY_SLASH || control && key == GLFW.GLFW_KEY_F) {
            start();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && (typing || filtered() && !retain)) {
            clear();
            return true;
        }
        if (!typing) return false;
        switch (key) {
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (filtered()) set(control ? "" : query.substring(0, query.length() - 1));
            }
            // Finish typing first. Enter must never commit a stock order while editing.
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> blur();
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_PAGE_UP, GLFW.GLFW_KEY_PAGE_DOWN -> {
                blur();
                return false;
            }
            default -> { }
        }
        return true;
    }

    boolean typed(char c) {
        if (!typing) return false;
        if (c == '_') c = ' ';
        if (query.length() < 48 && (Character.isLetterOrDigit(c) || c == '-' || c == ' ' && filtered()
                && !query.endsWith(" "))) set(query + c);
        return true;
    }
}
