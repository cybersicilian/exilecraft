package com.cybersicilian.exile_core.budget;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

/** One directory scan. Keep mutable trees independent for Almost Unified and other recipe editors. */
public final class RecipeText {
    private static final boolean SCALARS = Boolean.getBoolean("exilecraft.experiment.recipeScalars");
    private final JsonPrimitive[] numbers = SCALARS ? new JsonPrimitive[512] : null;
    private static final JsonPrimitive YES = new JsonPrimitive(true), NO = new JsonPrimitive(false);
    private final String[] keys = new String[1024];
    private final JsonPrimitive[] strings = new JsonPrimitive[16384];

    public JsonElement compact(JsonElement value) {
        return compact(value, 0);
    }

    private JsonElement compact(JsonElement value, int depth) {
        if (depth > 64) return value;
        if (value instanceof JsonPrimitive p && p.isString()) {
            String text = p.getAsString();
            if (text.length() > 256) return p;
            int slot = index(text, strings.length);
            JsonPrimitive old = strings[slot];
            if (old != null && text.equals(old.getAsString())) return old;
            strings[slot] = p;
        } else if (SCALARS && value instanceof JsonPrimitive p) {
            if (p.isBoolean()) return p.getAsBoolean() ? YES : NO;
            // Preserve numeric spelling, exact parser type and negative zero. Mods may supply mutable Numbers.
            if (p.isNumber() && p.getAsNumber().getClass() == com.google.gson.internal.LazilyParsedNumber.class) {
                String text = p.getAsString();
                if (text.length() > 32) return p;
                int slot = index(text, numbers.length);
                var old = numbers[slot];
                if (old != null && text.equals(old.getAsString())) return old;
                numbers[slot] = p;
            }
        } else if (value instanceof JsonObject obj && obj.size() > 0) {
            JsonObject out = new JsonObject();
            for (var e : obj.entrySet()) {
                String key = e.getKey();
                if (key.length() <= 128) {
                    int slot = index(key, keys.length);
                    if (key.equals(keys[slot])) key = keys[slot];
                    else keys[slot] = key;
                }
                out.add(key, compact(e.getValue(), depth + 1));
            }
            return out;
        } else if (value instanceof JsonArray array && array.size() > 0) {
            JsonArray out = new JsonArray(array.size());
            for (var child : array) out.add(compact(child, depth + 1));
            return out;
        }
        return value;
    }

    private static int index(String text, int length) {
        int h = text.hashCode();
        return (h ^ h >>> 16) & (length - 1);
    }
}
