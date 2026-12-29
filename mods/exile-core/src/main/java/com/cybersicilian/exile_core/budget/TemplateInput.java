package com.cybersicilian.exile_core.budget;

import com.google.common.collect.Lists;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.io.DataInput;
import java.io.IOException;
import java.util.AbstractList;
import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.RandomAccess;
import java.util.Set;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagType;

/** One per compressed structure. Mirrors NbtAccounter.unlimitedHeap() on NeoForge 21.1.267. */
public final class TemplateInput extends NbtAccounter {
    private boolean blocks, position;

    public TemplateInput() {
        super(Long.MAX_VALUE, 512);
    }

    @Override public String readUTF(String input) {
        String key = super.readUTF(input);
        if (getDepth() == 1) blocks = "blocks".equals(key);
        position = false;
        if (!blockRow()) return key;
        if ("pos".equals(key)) {
            position = true;
            return "pos";
        }
        if ("state".equals(key)) return "state";
        return "nbt".equals(key) ? "nbt" : key;
    }

    private boolean blockRow() {
        // Root compound -> blocks list -> row. Contents of block entity tags are deeper.
        return blocks && getDepth() == 3;
    }

    /** Return either a complete triple or an empty list for the original fill loop. */
    public static List<Tag> list(int capacity, TagType<?> type, DataInput data, NbtAccounter reader) throws IOException {
        if (capacity == 3 && reader instanceof TemplateInput input && input.position
                && input.getDepth() == 4 && type == IntTag.TYPE) {
            // Use the same element loader for byte order, accounting and malformed input.
            return new Coordinates(IntTag.TYPE.load(data, reader), IntTag.TYPE.load(data, reader),
                    IntTag.TYPE.load(data, reader));
        }
        return Lists.newArrayListWithCapacity(capacity);
    }

    /** The ListTag remains mutable. Only edited positions need a separate storage array. */
    private static final class Coordinates extends AbstractList<Tag> implements RandomAccess {
        private Tag x, y, z;
        private ArrayList<Tag> edits;

        Coordinates(Tag x, Tag y, Tag z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override public int size() { return edits == null ? 3 : edits.size(); }

        @Override public Tag get(int index) {
            if (edits != null) return edits.get(index);
            Objects.checkIndex(index, 3);
            return index == 0 ? x : index == 1 ? y : z;
        }

        @Override public void add(int index, Tag value) {
            expand().add(index, value);
            modCount++;
        }

        @Override public Tag set(int index, Tag value) {
            return expand().set(index, value);
        }

        @Override public Tag remove(int index) {
            Tag old = expand().remove(index);
            modCount++;
            return old;
        }

        private ArrayList<Tag> expand() {
            if (edits == null) {
                edits = new ArrayList<>(4);
                edits.add(x);
                edits.add(y);
                edits.add(z);
                x = y = z = null;
            }
            return edits;
        }
    }

    /** Lithium 0.15.4 discards the original argument and always creates an independent map. */
    public static Map<String, Tag> map(Map<String, Tag> ignored, NbtAccounter reader) {
        return reader instanceof TemplateInput input && input.blockRow()
                ? new Row() : new Object2ObjectOpenHashMap<>();
    }

    /**
     * Lithium visits occupied slots high to low. In an eight-slot table the
     * standard keys occupy slots 6, 3 and 2 without collisions. Keep their
     * values inline until a custom column or a null mapping needs a full map.
     * No row, value or view is shared between blocks.
     */
    private static final class Row extends AbstractMap<String, Tag> {
        private static final String[] ORDER = {"state", "pos", "nbt"};
        private Tag state, pos, nbt;
        private Map<String, Tag> extra;

        @Override public int size() {
            return extra != null ? extra.size()
                    : (state == null ? 0 : 1) + (pos == null ? 0 : 1) + (nbt == null ? 0 : 1);
        }

        @Override public Tag get(Object key) {
            if (extra != null) return extra.get(key);
            if ("state".equals(key)) return state;
            if ("pos".equals(key)) return pos;
            return "nbt".equals(key) ? nbt : null;
        }

        @Override public boolean containsKey(Object key) {
            return extra != null ? extra.containsKey(key) : get(key) != null;
        }

        @Override public Tag put(String key, Tag value) {
            if (extra != null) return extra.put(key, value);
            if (key == null || value == null) return expand().put(key, value);
            Tag old;
            switch (key) {
                case "state" -> { old = state; state = value; }
                case "pos" -> { old = pos; pos = value; }
                case "nbt" -> { old = nbt; nbt = value; }
                default -> { return expand().put(key, value); }
            }
            return old;
        }

        private Map<String, Tag> expand() {
            var map = new Object2ObjectOpenHashMap<String, Tag>(4);
            if (state != null) map.put("state", state);
            if (pos != null) map.put("pos", pos);
            if (nbt != null) map.put("nbt", nbt);
            state = pos = nbt = null;
            return extra = map;
        }

        @Override public Tag remove(Object key) {
            if (extra != null) return extra.remove(key);
            Tag old = get(key);
            if ("state".equals(key)) state = null;
            else if ("pos".equals(key)) pos = null;
            else if ("nbt".equals(key)) nbt = null;
            return old;
        }

        @Override public void clear() {
            if (extra != null) extra.clear();
            else state = pos = nbt = null;
        }

        // CompoundTag.write iterates keys. Don't promote the entire structure
        // when saving it. Views obtained before an expansion stay backed.
        private abstract class Columns<T> extends AbstractSet<T> {
            abstract T element(String key);
            abstract Set<T> expanded();
            @Override public int size() { return Row.this.size(); }
            @Override public void clear() { Row.this.clear(); }

            @Override public Iterator<T> iterator() {
                if (extra != null) return expanded().iterator();
                return new Iterator<>() {
                    private int next;
                    private String current;

                    @Override public boolean hasNext() {
                        while (next < ORDER.length && get(ORDER[next]) == null) next++;
                        return next < ORDER.length;
                    }

                    @Override public T next() {
                        if (!hasNext()) throw new NoSuchElementException();
                        current = ORDER[next++];
                        return element(current);
                    }

                    @Override public void remove() {
                        if (current == null) throw new IllegalStateException();
                        Row.this.remove(current);
                        current = null;
                    }
                };
            }
        }

        @Override public Set<String> keySet() {
            if (extra != null) return extra.keySet();
            return new Columns<>() {
                @Override String element(String key) { return key; }
                @Override Set<String> expanded() { return extra.keySet(); }
                @Override public boolean contains(Object key) { return containsKey(key); }
            };
        }

        @Override public Set<Entry<String, Tag>> entrySet() {
            if (extra != null) return extra.entrySet();
            return new Columns<>() {
                @Override Set<Entry<String, Tag>> expanded() { return extra.entrySet(); }
                @Override Entry<String, Tag> element(String key) {
                    return new SimpleEntry<>(key, get(key)) {
                        @Override public Tag setValue(Tag value) {
                            super.setValue(value);
                            return Row.this.put(key, value);
                        }
                    };
                }
            };
        }
    }
}
