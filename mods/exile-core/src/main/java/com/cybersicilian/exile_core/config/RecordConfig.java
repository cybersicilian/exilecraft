package com.cybersicilian.exile_core.config;

import com.cybersicilian.exile_core.ExileCore;
import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * A config file whose values are one rules record's components (design bible: Content design spec, "every tunable
 * number in one place"). The pure rules in {@code libs/exile-rules} keep their numbers in records with a
 * {@code DEFAULTS} constant; this turns such a record into a TOML file, one key per component (snake_case), with the
 * record's defaults, and gives the loaded record back. Supports int, long, double and boolean components.
 *
 * <p>Until the file loads (or when it is malformed) {@link #get()} returns the defaults, so rules hold from the
 * first tick. The record is rebuilt only when the file loads or reloads.
 */
public final class RecordConfig<T extends Record> {
    private final T defaults;
    private final Constructor<T> constructor;
    private final List<ModConfigSpec.ConfigValue<?>> values = new ArrayList<>();
    private final ModConfigSpec spec;
    private final String fileName;
    private volatile T current;

    /**
     * @param section  the TOML table the keys sit in
     * @param comments optional comments by component name
     */
    public RecordConfig(Class<T> type, T defaults, String fileName, String section, Map<String, String> comments) {
        this.defaults = defaults;
        this.current = defaults;
        this.fileName = fileName;
        RecordComponent[] parts = type.getRecordComponents();
        Class<?>[] types = new Class<?>[parts.length];
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push(section);
        for (int i = 0; i < parts.length; i++) {
            RecordComponent c = parts[i];
            types[i] = c.getType();
            String comment = comments.get(c.getName());
            if (comment != null) b.comment(comment);
            values.add(define(b, snake(c.getName()), c.getType(), read(c, defaults)));
        }
        b.pop();
        this.spec = b.build();
        try {
            this.constructor = type.getDeclaredConstructor(types);
        } catch (NoSuchMethodException e) {
            throw new IllegalArgumentException(type + " has no canonical constructor", e);
        }
    }

    public RecordConfig(Class<T> type, T defaults, String fileName, String section) {
        this(type, defaults, fileName, section, Map.of());
    }

    /** Registers the file ({@code config/<fileName>}) and rebuilds the record when it loads or reloads. */
    public RecordConfig<T> register(ModContainer container, IEventBus modBus) {
        container.registerConfig(ModConfig.Type.COMMON, spec, fileName);
        modBus.addListener((ModConfigEvent.Loading e) -> refresh(e.getConfig()));
        modBus.addListener((ModConfigEvent.Reloading e) -> refresh(e.getConfig()));
        return this;
    }

    /** The loaded numbers, or the defaults before the file loads. */
    public T get() { return current; }

    public T defaults() { return defaults; }

    public ModConfigSpec spec() { return spec; }

    private void refresh(ModConfig config) {
        if (config.getSpec() != spec) return;
        current = build();
    }

    /** Builds the record from the spec's values; the defaults if any value is unreadable. */
    T build() {
        Object[] args = new Object[values.size()];
        try {
            for (int i = 0; i < args.length; i++) args[i] = values.get(i).get();
            return constructor.newInstance(args);
        } catch (ReflectiveOperationException | IllegalStateException | IllegalArgumentException e) {
            ExileCore.LOGGER.error("Exile Core: config {} unreadable, using defaults: {}", fileName, e.toString());
            return defaults;
        }
    }

    private static ModConfigSpec.ConfigValue<?> define(ModConfigSpec.Builder b, String key, Class<?> type, Object def) {
        if (type == int.class) return b.defineInRange(key, (int) def, Integer.MIN_VALUE, Integer.MAX_VALUE);
        if (type == long.class) return b.defineInRange(key, (long) def, Long.MIN_VALUE, Long.MAX_VALUE);
        if (type == double.class) return b.defineInRange(key, (double) def, -Double.MAX_VALUE, Double.MAX_VALUE);
        if (type == boolean.class) return b.define(key, (boolean) def);
        throw new IllegalArgumentException("Unsupported config component type " + type + " for " + key);
    }

    private static Object read(RecordComponent c, Object record) {
        try {
            return c.getAccessor().invoke(record);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** {@code headBlurMax} to {@code head_blur_max}. */
    static String snake(String camel) {
        return camel.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
    }
}
