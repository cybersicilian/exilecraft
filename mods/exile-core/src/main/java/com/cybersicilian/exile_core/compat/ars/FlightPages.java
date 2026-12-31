package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.spellcraft.*;
import com.cybersicilian.exile.rules.spellcraft.FlightProgram.Page;
import com.hollingsworth.arsnouveau.api.registry.SpellCasterRegistry;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.hollingsworth.arsnouveau.common.items.Glyph;
import com.hollingsworth.arsnouveau.common.items.SpellBook;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.hollingsworth.arsnouveau.setup.config.ServerConfig;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Boundary between portable spell programs and the player's actual, independently paid book pages. */
public final class FlightPages {
    private FlightPages() {}
    private static final String KEY = "exile_core:flights";

    public static Optional<AbstractCaster<?>> open(ItemStack book) {
        if (!(book.getItem() instanceof SpellBook) || book.getCount()!=1) return Optional.empty();
        var c=SpellCasterRegistry.from(book);
        return c==null || c.isSpellHidden() || c.getMaxSlots()<1 ? Optional.empty() : Optional.of(c);
    }
    public static int slots(AbstractCaster<?> book) { return Math.min(10,book.getMaxSlots()); }

    public static Optional<Page> page(Spell spell) {
        if (spell.size()<2 || spell.size()>32) return Optional.empty();
        var words=new ArrayList<String>();
        for (var part:spell.recipe()) {
            var glyph=part.getGlyph();
            if (glyph==null || glyph.spellPart!=part) return Optional.empty();
            var id=BuiltInRegistries.ITEM.getKey(glyph);
            if (id==null || BuiltInRegistries.ITEM.get(id)!=glyph) return Optional.empty();
            words.add(id.toString());
        }
        try { return Optional.of(new Page(spell.name(),words)); }
        catch (IllegalArgumentException e) { return Optional.empty(); }
    }

    /** Refuse missing or disabled add-ons, unknown symbols, and malformed native recipes. */
    public static Optional<Spell> spell(Page page) {
        List<AbstractSpellPart> parts=new ArrayList<>();
        for (String id:page.glyphs()) {
            var key=ResourceLocation.tryParse(id);
            if (key==null || !(BuiltInRegistries.ITEM.get(key) instanceof Glyph g)
                    || g.spellPart==null || !g.spellPart.isEnabled()) return Optional.empty();
            parts.add(g.spellPart);
        }
        if (!(parts.getFirst() instanceof AbstractCastMethod)
                || parts.stream().skip(1).anyMatch(p -> p instanceof AbstractCastMethod)) return Optional.empty();
        var spell=new Spell(parts,page.name());
        return page(spell).filter(page::equals).isPresent() && Spellforge.valid(spell)
                ? Optional.of(spell) : Optional.empty();
    }

    public static boolean compatible(FlightProgram draft, Spell spell) {
        if (!draft.flight().equals(Flight.DEFAULT) || !draft.weave().isEmpty()) {
            if (!(spell.getCastMethod() instanceof MethodProjectile)) return false;
        }
        return !draft.flight().has(Flight.Mod.POISON) || draft.page().glyphs().contains("ars_nouveau:glyph_harm");
    }

    public static FlightPath.Glyphs traits(Spell spell) {
        int split=0,pierce=0,bounce=0;
        double acceleration=0;
        boolean sensitive=false;
        for (var part:spell.recipe()) {
            if (part instanceof AbstractEffect) break;
            if (!(part instanceof AbstractAugment)) continue;
            switch (BuiltInRegistries.ITEM.getKey(part.getGlyph()).toString()) {
                case "ars_nouveau:glyph_split" -> split++;
                case "ars_nouveau:glyph_pierce" -> pierce++;
                case "ars_nouveau:glyph_bounce" -> bounce++;
                case "ars_nouveau:glyph_accelerate" -> acceleration++;
                case "ars_nouveau:glyph_decelerate" -> acceleration-=.5;
                case "ars_nouveau:glyph_sensitive" -> sensitive=true;
            }
        }
        // MethodProjectile applies half the acceleration modifier to a base speed of .75.
        return new FlightPath.Glyphs(split,pierce,bounce,Math.max(.1,.75+acceleration*.5)/.75,sensitive);
    }

    /** An Ars rewrite can't attach a prior paid finish to a different sequence of glyphs. */
    private static String signature(Page page) { return String.join(",",page.glyphs()); }
    private static CompoundTag data(ItemStack book) {
        return book.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound(KEY);
    }
    public static Flight saved(ItemStack book, int slot, Page page) {
        var tag=data(book).getCompound(Integer.toString(slot));
        return tag.getString("glyphs").equals(signature(page))
                ? Flight.decode(tag.getString("flight")).orElse(Flight.DEFAULT) : Flight.DEFAULT;
    }

    public static Optional<FlightProgram> read(ItemStack book, int slot) {
        var c=open(book).orElse(null);
        if (c==null || slot<0 || slot>=slots(c)) return Optional.empty();
        var page=page(c.getSpell(slot)).orElse(null);
        if (page==null) return Optional.empty();
        var draft=new FlightProgram(page,saved(book,slot,page));
        var tag=Spellforge.data(book);
        var pattern=Weave.decode(tag.getString("pattern")).orElse(null);
        if (pattern==null || pattern.source()!=slot || tag.getInt("stamp")!=Spellforge.stamp(c))
            return Optional.of(draft);
        Map<Integer,Page> seals=new TreeMap<>();
        for (var strand:pattern.strands()) {
            if (strand.seal()>=slots(c)) return Optional.empty();
            var seal=page(c.getSpell(strand.seal())).orElse(null);
            if (seal==null) return Optional.empty();
            seals.put(strand.seal(),seal);
        }
        return Optional.of(new FlightProgram(page,draft.flight(),pattern.encode(),seals));
    }

    public static int lengthLimit(AbstractCaster<?> caster) {
        return Math.clamp(10L+caster.getBonusGlyphSlots()+(ServerConfig.INFINITE_SPELLS.get()
                ? ServerConfig.INF_SPELLS_LENGHT_MODIFIER.get() : 0), 2, 32);
    }

    /** A weave names its source and seals explicitly. Only fill blank seals, never replace unrelated pages. */
    public static boolean fits(AbstractCaster<?> c, int slot, FlightProgram draft) {
        if (slot<0 || slot>=slots(c) || draft.page().glyphs().size()>lengthLimit(c)) return false;
        var weave=Weave.decode(draft.weave()).orElse(null);
        if (weave!=null && weave.source()!=slot) return false;
        for (var seal:draft.seals().entrySet()) {
            if (seal.getKey()>=slots(c) || seal.getValue().glyphs().size()>lengthLimit(c)) return false;
            var old=c.getSpell(seal.getKey());
            if (old.size()>0 && !page(old).filter(seal.getValue()::equals).isPresent()) return false;
        }
        return true;
    }

    /** Prepare a private stack. Nothing on the original book or in the inventory changes here. */
    static ItemStack prepare(ItemStack original, int slot, FlightProgram draft, Map<Integer,Spell> pages) {
        ItemStack copy=original.copy();
        AbstractCaster<?> c=open(copy).orElseThrow();
        for (var entry:pages.entrySet()) {
            int target=entry.getKey();
            var existing=c.getSpell(target);
            var next=entry.getValue();
            // Preserve native Ars colors, sound and particle timeline for a retained glyph program.
            if (existing.unsafeList().equals(next.unsafeList())) next=existing.withName(next.name());
            c=c.setSpell(next,target);
        }
        c.setCurrentSlot(slot).saveToStack(copy);
        CustomData.update(DataComponents.CUSTOM_DATA,copy,tag -> {
            CompoundTag data=tag.getCompound(KEY);
            for (int target:pages.keySet()) data.remove(Integer.toString(target));
            if (!draft.flight().equals(Flight.DEFAULT)) {
                CompoundTag one=new CompoundTag();
                one.putString("glyphs",signature(draft.page()));
                one.putString("flight",draft.flight().encode());
                data.put(Integer.toString(slot),one);
            }
            if (data.isEmpty()) tag.remove(KEY); else tag.put(KEY,data);
        });
        return copy;
    }
}
