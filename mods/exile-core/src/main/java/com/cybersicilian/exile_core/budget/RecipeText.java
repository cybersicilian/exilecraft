package com.cybersicilian.exile_core.budget;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import java.io.IOException;
import java.io.Reader;

/** One directory scan. Keep mutable trees independent for Almost Unified and other recipe editors. */
public final class RecipeText {
    private static final boolean SCALARS = Boolean.getBoolean("exilecraft.experiment.recipeScalars");
    private final JsonPrimitive[] numbers;
    private static final JsonPrimitive YES = new JsonPrimitive(true), NO = new JsonPrimitive(false);
    private final String[] keys = new String[1024];
    private final JsonPrimitive[] strings = new JsonPrimitive[16384];

    public RecipeText() {
        this("recipe");
    }

    public RecipeText(String directory) {
        numbers = SCALARS && "recipe".equals(directory) ? new JsonPrimitive[512] : null;
    }

    public static boolean supports(String directory) {
        return "recipe".equals(directory) || "loot_table".equals(directory) || "advancement".equals(directory);
    }

    /** Match GsonHelper.fromJson(Reader, JsonElement.class). The resource owner closes the reader. */
    public JsonElement read(Gson gson, Reader source) {
        try {
            var reader = new JsonReader(source);
            reader.setLenient(false);
            return read(reader, gson.getAdapter(JsonElement.class), 0);
        } catch (IOException e) {
            throw new JsonParseException(e);
        }
    }

    private JsonElement read(JsonReader reader, TypeAdapter<JsonElement> adapter, int depth) throws IOException {
        // Leave arbitrary nesting and all numeric parsing to the installed Gson adapter.
        if (depth > 64) return adapter.read(reader);
        switch (reader.peek()) {
            case BEGIN_OBJECT -> {
                reader.beginObject();
                var object = new JsonObject();
                while (reader.hasNext()) object.add(key(reader.nextName()), read(reader, adapter, depth + 1));
                reader.endObject();
                return object;
            }
            case BEGIN_ARRAY -> {
                reader.beginArray();
                // Most pools, ingredients and advancement requirements start and end with one element.
                var array = new JsonArray(1);
                while (reader.hasNext()) array.add(read(reader, adapter, depth + 1));
                reader.endArray();
                return array;
            }
            default -> { return scalar(adapter.read(reader)); }
        }
    }

    private String key(String key) {
        if (key.length() > 128) return key;
        int slot = index(key, keys.length);
        if (key.equals(keys[slot])) return keys[slot];
        keys[slot] = key;
        return key;
    }

    /** Pre-parsed trees and the two-pass comparison in the offline replay. */
    public JsonElement compact(JsonElement value) {
        return compact(value, 0);
    }

    private JsonElement compact(JsonElement value, int depth) {
        if (depth > 64) return value;
        if (value instanceof JsonObject obj && obj.size() > 0) {
            JsonObject out = new JsonObject();
            for (var e : obj.entrySet()) out.add(key(e.getKey()), compact(e.getValue(), depth + 1));
            return out;
        } else if (value instanceof JsonArray array && array.size() > 0) {
            JsonArray out = new JsonArray(array.size());
            for (var child : array) out.add(compact(child, depth + 1));
            return out;
        }
        return scalar(value);
    }

    private JsonElement scalar(JsonElement value) {
        if (value instanceof JsonPrimitive p && p.isString()) {
            String text = p.getAsString();
            if (text.length() > 256) return p;
            int slot = index(text, strings.length);
            JsonPrimitive old = strings[slot];
            if (old != null && text.equals(old.getAsString())) return old;
            strings[slot] = p;
        } else if (numbers != null && value instanceof JsonPrimitive p) {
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
        }
        return value;
    }

    private static int index(String text, int length) {
        int h = text.hashCode();
        return (h ^ h >>> 16) & (length - 1);
    }
}
