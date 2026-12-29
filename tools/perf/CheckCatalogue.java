package com.cybersicilian.exile_core.recipes;

import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;
import java.util.zip.ZipFile;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

/** Isolated catalogue and discovery test. No registry, game, JEI runtime or renderer is started. */
public class CheckCatalogue {
    static int visits, conversions, checks;
    static final boolean defer = Boolean.parseBoolean(System.getProperty("exilecraft.optimize.ledgerItems", "true"));
    static final ResourceLocation A = ResourceLocation.parse("example:a"), B = ResourceLocation.parse("example:b");
    static final ResourceLocation C = ResourceLocation.parse("minecraft:c");
    static final List<String> FIRST = List.of("example:b", "fluid:example:a", "c", "bad::id");

    record Token(int id, ResourceLocation family) {
        Thing visible() {
            visits++;
            if (id % 7 == 0) return null;
            conversions++;
            return new ItemThing(this);
        }
    }

    record Pending(Source owner, Token token) implements Catalogue.Candidate {
        public boolean discovered() { checks++; return Known.knowsItem(token.family); }
        public Thing visible() { return token.visible(); }
    }

    record Source(List<List<Token>> groups) implements RecipeBook.Library, Catalogue.Provider {
        public Iterator<Thing> everythingIterator() {
            return groups.stream().flatMap(g -> g.stream().map(Token::visible).filter(Objects::nonNull)).iterator();
        }
        public Iterator<Catalogue.Candidate> candidates() {
            return Catalogue.grouped(groups, g -> g, t -> new Pending(this, t));
        }
    }

    record Other(String key) implements Thing {
        public ResourceLocation id() { throw new AssertionError(); }
        public Component name() { throw new AssertionError(); }
        public List<Component> tooltip() { throw new AssertionError(); }
        public Stream<ResourceLocation> tags() { return Stream.empty(); }
        public long amount() { return 1; }
        public Thing times(long count) { return this; }
        public void draw(GuiGraphics g, int x, int y) { throw new AssertionError(); }
    }

    static List<Token> tokens(int size) {
        var rows = new ArrayList<Token>(size);
        for (int i = 0; i < size; i++) rows.add(new Token(i, i % 100 == 1 ? B : (i % 2 == 0 ? A : C)));
        return rows;
    }

    static long live() {
        System.gc();
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    static List<Catalogue.Entry> finish() {
        var list = Catalogue.all();
        int attempts = 0;
        while (!Catalogue.ready()) {
            if (++attempts > 2000) throw new AssertionError("stalled");
            assert Catalogue.all() == list;
        }
        return list;
    }

    static void match(List<Catalogue.Entry> result, List<Token> original, Set<ResourceLocation> known) {
        var expected = original.stream().filter(t -> known.contains(t.family) && t.id % 7 != 0 && t.id % 11 != 0)
                .map(Token::id).toList();
        var actual = result.stream().map(e -> ((ItemThing)e.thing).token.id).toList();
        assert actual.equals(expected) : actual.size() + " != " + expected.size();
    }

    static void verifyBase(Path jei) throws Exception {
        try (var zip = new ZipFile(jei.toFile())) {
            var node = new ClassNode();
            try (var in = zip.getInputStream(zip.getEntry("mezz/jei/common/ingredients/itemStacks/TypedItemStack.class"))) {
                new ClassReader(in).accept(node, 0);
            }
            var calls = new ArrayList<String>();
            for (var method : node.methods) if (method.name.equals("getBaseIngredient"))
                for (var insn : method.instructions) if (insn instanceof MethodInsnNode c) calls.add(c.name);
            assert calls.equals(List.of("getItem", "getIngredientBaseClass", "cast")) : calls;
        }
    }

    public static void main(String[] args) throws Exception {
        verifyBase(Path.of(args[0]));
        var tokens = tokens(56000);
        var original = List.copyOf(tokens);
        var groups = new ArrayList<>(List.of(List.<Token>of(), tokens, List.<Token>of()));
        RecipeBook.lib = new Source(groups);
        boolean unlocked = Boolean.getBoolean("fixture.unlocked");
        if (!unlocked) {
            Known.await();
            Known.learn(new Met.Sync(true, FIRST));
        }
        if (!unlocked) assert !Known.knowsItem(C) && !Known.knowsItem(A) && Known.knowsItem(B);
        long before = live();
        var cpu = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long start = cpu.getCurrentThreadAllocatedBytes();
        var first = Catalogue.all();
        int firstVisits = visits, firstChecks = checks;
        long firstAllocation = cpu.getCurrentThreadAllocatedBytes() - start;
        if (defer) assert firstChecks == 64 && firstVisits == (unlocked ? 64 : 1) : List.of(firstChecks, firstVisits);
        else assert firstVisits == tokens.size() : firstVisits;
        assert !Catalogue.ready();
        tokens.clear(); // A live iterator held over the next frame would now fail.
        var ready = finish();
        long retained = live() - before;
        assert first == ready;
        assert visits == (defer && !unlocked ? 560 : 56000);
        match(ready, original, unlocked ? Set.of(A,B,C) : Set.of(B));
        var saved = ready.getFirst();
        System.out.printf("compact=%s defer=%s unlocked=%s firstChecks=%d firstVisits=%d firstBytes=%d visits=%d conversions=%d retained=%d%n",
                Boolean.getBoolean("exilecraft.compact"), defer, unlocked, firstChecks, firstVisits, firstAllocation, visits, conversions, retained);
        if (unlocked) {
            System.out.println("PASS all items visible without discovery");
            return;
        }
        assert !Known.knows(new Other("effect:example:a"));
        assert Known.knows(new Other("custom:example:a"));
        int gen = Catalogue.generation();
        Known.learn(new Met.Sync(false, FIRST));
        assert gen == Catalogue.generation();
        Known.learn(new Met.Sync(false, List.of("example:a", "effect:example:a", "effect:custom")));
        assert Known.knows(new Other("effect:example:a")) && Known.knows(new Other("effect:custom"));
        Catalogue.all();
        Known.learn(new Met.Sync(false, List.of("minecraft:c"))); // While rebuilding the discovered view.
        var full = finish();
        match(full, original, Set.of(A, B, C));
        assert full.contains(saved) && visits == 56000;
        Known.learn(new Met.Sync(true, FIRST));
        match(finish(), original, Set.of(B));
        Known.forget();
        var fresh = tokens(314);
        RecipeBook.lib = new Source(List.of(fresh.subList(0, 91), List.of(), fresh.subList(91, 314)));
        Catalogue.reload();
        match(finish(), fresh, Set.of(A, B, C));
        Known.await();
        assert finish().isEmpty();
        Known.forget();
        RecipeBook.lib = new Source(List.of());
        Catalogue.reload();
        assert finish().isEmpty();
        System.out.println("PASS ordered variants, hidden rows, incremental and whole sync, reset, no discovery filter");
    }
}

// Fixtures shadow only dependencies of Catalogue and Known in the separate test VM.
class RecipeBook {
    interface Library { Iterator<Thing> everythingIterator(); }
    static Library lib;
    static Library library() { return lib; }
    static void reload() { Catalogue.reload(); }
    static boolean hidden(Thing t) { return ((ItemThing)t).token.id() % 11 == 0; }
}
class EffectThing { static Stream<Thing> all() { return Stream.empty(); } }
class Met { record Sync(boolean whole, List<String> ids) {} }
class ItemThing implements Thing {
    final CheckCatalogue.Token token;
    ItemThing(CheckCatalogue.Token token) { this.token = token; }
    public String key() { return family() + " " + token.id(); }
    public String family() { return token.family().toString(); }
    public ResourceLocation id() { return token.family(); }
    public Component name() { throw new AssertionError(); }
    public List<Component> tooltip() { throw new AssertionError(); }
    public Stream<ResourceLocation> tags() { return Stream.empty(); }
    public long amount() { return 1; }
    public Thing times(long count) { return this; }
    public void draw(GuiGraphics g, int x, int y) { throw new AssertionError(); }
}
