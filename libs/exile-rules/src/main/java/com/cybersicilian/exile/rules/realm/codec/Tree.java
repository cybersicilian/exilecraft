package com.cybersicilian.exile.rules.realm.codec;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Constructor;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.util.*;

/**
 * Records to and from a plain tree of maps, lists, strings, numbers and booleans (what NBT, JSON or a socket can
 * carry). Optional is a value or null; enums are names; a {@link UUID} is its string (a character's id in the story
 * ledger, #1660); maps are lists of [key, value] pairs; a record that
 * implements a sealed interface carries an {@code "@type"} with its simple name. Decoding is driven by the declared
 * generic types, so it needs no schema of its own; a generic record ({@code Pick<Want>}) takes its components' types
 * from the declared arguments. A component marked {@link Sparse} is left out while it is an empty list (or an empty
 * {@code Optional}) and reads as empty when absent, so records that gained it still read and write as they did before.
 */
public final class Tree {
    static final String TYPE = "@type";

    private Tree() {
    }

    /**
     * A list or {@code Optional} component written only when it holds something (players' companies and seats, a
     * pact's payer: most records have none).
     */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.RECORD_COMPONENT)
    public @interface Sparse {
    }

    public static Object encode(Object o) {
        if (o == null || o instanceof String || o instanceof Boolean) return o;
        if (o instanceof Integer || o instanceof Long || o instanceof Double) return o;
        if (o instanceof Enum<?> e) return e.name();
        if (o instanceof UUID u) return u.toString();
        if (o instanceof Optional<?> opt) return opt.map(Tree::encode).orElse(null);
        if (o instanceof Collection<?> c) {
            List<Object> out = new ArrayList<>(c.size());
            for (Object x : c) out.add(encode(x));
            return out;
        }
        if (o instanceof Map<?, ?> m) {
            List<Object> out = new ArrayList<>(m.size());
            for (Map.Entry<?, ?> e : m.entrySet()) out.add(Arrays.asList(encode(e.getKey()), encode(e.getValue())));
            return out;
        }
        if (o.getClass().isRecord()) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Class<?> i : o.getClass().getInterfaces()) if (i.isSealed()) out.put(TYPE, o.getClass().getSimpleName());
            try {
                for (RecordComponent rc : o.getClass().getRecordComponents()) {
                    Object v = rc.getAccessor().invoke(o);
                    if (rc.isAnnotationPresent(Sparse.class) && (v instanceof Collection<?> c && c.isEmpty()
                            || v instanceof Optional<?> opt && opt.isEmpty())) continue;
                    out.put(rc.getName(), encode(v));
                }
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
            return out;
        }
        throw new IllegalArgumentException("cannot encode " + o.getClass());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Object decode(Object v, Type type) {
        if (type instanceof ParameterizedType p) {
            Class<?> raw = (Class<?>) p.getRawType();
            Type[] args = p.getActualTypeArguments();
            if (raw == Optional.class) return Optional.ofNullable(v == null ? null : decode(v, args[0]));
            if (List.class.isAssignableFrom(raw)) {
                List<Object> out = new ArrayList<>();
                for (Object x : (List<?>) v) out.add(decode(x, args[0]));
                return out;
            }
            if (Set.class.isAssignableFrom(raw)) {
                Set out = args[0] instanceof Class<?> k && k.isEnum() ? EnumSet.noneOf((Class) k) : new TreeSet<>();
                for (Object x : (List<?>) v) out.add(decode(x, args[0]));
                return out;
            }
            if (Map.class.isAssignableFrom(raw)) {
                Map<Object, Object> out = new TreeMap<>();
                for (Object x : (List<?>) v) {
                    List<?> kv = (List<?>) x;
                    out.put(decode(kv.get(0), args[0]), decode(kv.get(1), args[1]));
                }
                return out;
            }
            if (raw.isRecord() && v instanceof Map<?, ?> m) {
                Map<String, Type> bind = new HashMap<>();
                TypeVariable<?>[] vars = raw.getTypeParameters();
                for (int i = 0; i < vars.length; i++) bind.put(vars[i].getName(), args[i]);
                return record((Map<String, Object>) m, raw, bind);
            }
            throw new IllegalArgumentException("cannot decode " + type);
        }
        Class<?> c = (Class<?>) type;
        if (v == null) return null;
        if (c == int.class || c == Integer.class) return ((Number) v).intValue();
        if (c == long.class || c == Long.class) return ((Number) v).longValue();
        if (c == double.class || c == Double.class) return ((Number) v).doubleValue();
        if (c == boolean.class || c == Boolean.class || c == String.class) return v;
        if (c.isEnum()) return Enum.valueOf((Class) c, (String) v);
        if (c == UUID.class) return UUID.fromString((String) v);
        Map<String, Object> m = (Map<String, Object>) v;
        if (c.isSealed()) c = subtype(c, (String) m.get(TYPE));
        if (!c.isRecord()) throw new IllegalArgumentException("cannot decode " + c);
        return record(m, c, Map.of());
    }

    /** A record from its map, a component typed by one of the record's own type variables decoded as {@code bind} says. */
    private static Object record(Map<String, Object> m, Class<?> c, Map<String, Type> bind) {
        RecordComponent[] rc = c.getRecordComponents();
        Object[] args = new Object[rc.length];
        Class<?>[] types = new Class<?>[rc.length];
        for (int i = 0; i < rc.length; i++) {
            types[i] = rc[i].getType();
            if (!m.containsKey(rc[i].getName()) && rc[i].getType().isPrimitive()) {
                throw new IllegalArgumentException(c.getSimpleName() + " lacks " + rc[i].getName());
            }
            Type t = rc[i].getGenericType();
            if (t instanceof TypeVariable<?> tv && bind.containsKey(tv.getName())) t = bind.get(tv.getName());
            Object v = m.get(rc[i].getName());
            args[i] = v == null && rc[i].isAnnotationPresent(Sparse.class) && rc[i].getType() != Optional.class
                    ? List.of() : decode(v, t);
        }
        try {
            Constructor<?> ctor = c.getDeclaredConstructor(types);
            return ctor.newInstance(args);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalArgumentException("cannot build " + c.getSimpleName(), ex);
        }
    }

    private static Class<?> subtype(Class<?> sealed, String name) {
        for (Class<?> k : sealed.getPermittedSubclasses()) if (k.getSimpleName().equals(name)) return k;
        throw new IllegalArgumentException("no " + sealed.getSimpleName() + " named " + name);
    }
}
