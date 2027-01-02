package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile_core.bestiary.GemStacks;
import com.cybersicilian.exile_core.compat.SeamlessOres;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Per-piece counts in Atomizer units. A partial bill must never stand in for a complete stack. */
public final class ElementCounts {
    private ElementCounts() {}

    private record Amount(BigInteger n, BigInteger d) {
        Amount {
            if (n.signum() <= 0 || d.signum() <= 0) throw new IllegalArgumentException("Nonpositive count");
            var gcd = n.gcd(d);
            n = n.divide(gcd);
            d = d.divide(gcd);
        }

        static Amount parse(String text) {
            var pair = text.split("/", 2);
            return new Amount(new BigInteger(pair[0]), pair.length == 2 ? new BigInteger(pair[1]) : BigInteger.ONE);
        }

        Amount plus(Amount other) {
            return new Amount(n.multiply(other.d).add(d.multiply(other.n)), d.multiply(other.d));
        }

        Amount times(int count) {
            return new Amount(n.multiply(BigInteger.valueOf(count)), d);
        }

        @Override public String toString() {
            return d.equals(BigInteger.ONE) ? n.toString() : n + "/" + d;
        }
    }

    private static final Map<String, Map<String, Amount>> ROWS = read();

    private static Map<String, Map<String, Amount>> read() {
        var result = new HashMap<String, Map<String, Amount>>();
        try (var stream = ElementCounts.class.getResourceAsStream("/assets/exile_core/element_counts.json")) {
            if (stream == null) return Map.of();
            var reader = new InputStreamReader(stream, StandardCharsets.UTF_8);
            JsonParser.parseReader(reader).getAsJsonObject().entrySet().forEach(entry -> {
                var bill = new LinkedHashMap<String, Amount>();
                entry.getValue().getAsJsonObject().entrySet().forEach(
                        part -> bill.put(part.getKey(), Amount.parse(part.getValue().getAsString())));
                result.put(entry.getKey(), bill);
            });
        } catch (IOException error) {
            throw new IllegalStateException(error);
        }
        return result;
    }

    public static Map<String, String> of(ItemStack stack) {
        var result = new LinkedHashMap<String, String>();
        resolve(stack, 0).forEach((symbol, amount) -> result.put(symbol, amount.toString()));
        return result;
    }

    private static Map<String, Amount> resolve(ItemStack stack, int depth) {
        if (stack.isEmpty() || depth > 32) return Map.of();
        var id = BuiltInRegistries.ITEM.getKey(SeamlessOres.base(stack.getItem()));
        var key = GemStacks.APOTHEOSIS.equals(id.getNamespace()) ? GemStacks.gem(stack).orElse(id.toString()) : id.toString();
        var base = ROWS.get(key);
        if (base == null || !base.keySet().containsAll(MakeupData.of(stack).elements())) return Map.of();
        var counts = new LinkedHashMap<>(base);
        var pot = stack.get(DataComponents.POT_DECORATIONS);
        if (pot != null) {
            if (!stack.is(Items.DECORATED_POT)) return Map.of();
            counts.clear();
            if (!add(counts, pot.ordered().stream().map(ItemStack::new).toList(), depth)) return Map.of();
        }
        var trim = stack.get(DataComponents.TRIM);
        if (trim != null) {
            var ingredient = trim.material().value().ingredient().value();
            var coating = ROWS.get(BuiltInRegistries.ITEM.getKey(ingredient).toString());
            if (coating == null || coating.isEmpty()) return Map.of();
            coating.forEach((symbol, amount) -> counts.merge(symbol, amount, Amount::plus));
        }
        var contents = stack.get(DataComponents.CONTAINER);
        if (contents != null && !add(counts, contents.nonEmptyItems(), depth)) return Map.of();
        var bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null && !add(counts, bundle.items(), depth)) return Map.of();
        return counts;
    }

    private static boolean add(Map<String, Amount> total, Iterable<ItemStack> children, int depth) {
        for (var child : children) {
            if (child.isEmpty()) continue;
            var bill = resolve(child, depth + 1);
            if (bill.isEmpty()) return false;
            bill.forEach((key, amount) -> total.merge(key, amount.times(child.getCount()), Amount::plus));
        }
        return true;
    }
}
