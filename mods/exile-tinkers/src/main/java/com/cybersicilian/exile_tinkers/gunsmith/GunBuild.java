package com.cybersicilian.exile_tinkers.gunsmith;

import net.minecraft.network.chat.Component;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.Craft;
import com.cybersicilian.exile.rules.assembly.ToolGrade;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.gunsmithing.GunStats;
import com.cybersicilian.exile_tinkers.forge.Forged;
import com.cybersicilian.exile_tinkers.forge.ForgedTools;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import com.cybersicilian.exile.rules.gunsmithing.GunForm;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import slimeknights.tconstruct.tools.stats.HandleMaterialStats;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;

/**
 * Item component {@code exile_tinkers:gun_build} on a gun put together on the bench: each part's material and grade,
 * the fit, and the gun's grade ({@link ToolGrade}: the parts' mean with the fit). Each gun mod's adapter turns it into
 * the gun's numbers through {@link #scale()} ({@link GunStats}), so two guns of one kind never share their numbers.
 */
public record GunBuild(Piece barrel, Piece lock, Piece stock, ForgeQuality fit, ForgeQuality grade) {
    /**
     * One part: its Tinkers material ({@code tconstruct:steel}, or a variant), its grade and its form
     * ({@link GunForms}), if it was made to one.
     */
    public record Piece(String material, ForgeQuality grade, Optional<ResourceLocation> form) {
        public static final Codec<Piece> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("material").forGetter(Piece::material),
                Forged.QUALITY.fieldOf("grade").forGetter(Piece::grade),
                ResourceLocation.CODEC.optionalFieldOf("form").forGetter(Piece::form)
        ).apply(i, Piece::new));
        public static final StreamCodec<ByteBuf, Piece> STREAM = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Piece::material, Forged.QUALITY_STREAM, Piece::grade,
                ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Piece::form, Piece::new);

        /** A part made to no form. */
        public Piece(String material, ForgeQuality grade) {
            this(material, grade, Optional.empty());
        }

        static Piece of(ItemStack part) {
            return new Piece(IMaterialItem.getMaterialFromStack(part).toString(),
                    ForgedTools.grades(List.of(part)).getFirst(),
                    Optional.ofNullable(part.get(Gunsmith.GUN_FORM.get())));
        }

        /** The form's data, if the part has a form that is still loaded. */
        public Optional<GunForms.Spec> spec() {
            return form.flatMap(GunForms::byId);
        }

        public MaterialId materialId() {
            MaterialVariantId id = MaterialVariantId.tryParse(material);
            return id == null ? MaterialId.UNKNOWN : id.getId();
        }
    }

    public static final Codec<GunBuild> CODEC = RecordCodecBuilder.create(i -> i.group(
            Piece.CODEC.fieldOf("barrel").forGetter(GunBuild::barrel),
            Piece.CODEC.fieldOf("lock").forGetter(GunBuild::lock),
            Piece.CODEC.fieldOf("stock").forGetter(GunBuild::stock),
            Forged.QUALITY.fieldOf("fit").forGetter(GunBuild::fit),
            Forged.QUALITY.fieldOf("grade").forGetter(GunBuild::grade)
    ).apply(i, GunBuild::new));
    public static final StreamCodec<ByteBuf, GunBuild> STREAM = StreamCodec.composite(
            Piece.STREAM, GunBuild::barrel, Piece.STREAM, GunBuild::lock, Piece.STREAM, GunBuild::stock,
            Forged.QUALITY_STREAM, GunBuild::fit, Forged.QUALITY_STREAM, GunBuild::grade, GunBuild::new);

    public static boolean metalPart(Item item) {
        return item == Gunsmith.BARREL.get() || item == Gunsmith.LOCK.get();
    }

    /** Only gun pieces need a workshop stamp. Recovered pieces retain their original craft and grade. */
    public static boolean finishedPart(ItemStack stack) {
        boolean stock = stack.is(Gunsmith.STOCK.get());
        if (!stock && !metalPart(stack.getItem())) return true;
        Forged made = stack.get(Forge.FORGED.get());
        if (made == null) return false;
        return stock ? made.craft() == Craft.WHITTLED || made.craft() == Craft.CARVED
                : made.craft() == Craft.FORGED;
    }

    public static net.minecraft.network.chat.MutableComponent instruction(ItemStack stack) {
        return Component.translatable(stack.is(Gunsmith.STOCK.get())
                ? "exile_tinkers.gun.carve" : "exile_tinkers.gun.forge");
    }

    /** The build of a barrel, lock and stock (in that order) fitted with this fit. */
    public static GunBuild of(List<ItemStack> ordered, ForgeQuality fit) {
        return new GunBuild(Piece.of(ordered.get(0)), Piece.of(ordered.get(1)), Piece.of(ordered.get(2)), fit,
                ToolGrade.of(ForgedTools.grades(ordered), fit));
    }

    /** The gun's numbers as multipliers on its mod's own, from the parts' Tinkers stats. */
    public GunStats.Scale scale() {
        var registry = MaterialRegistry.getInstance();
        GunStats.Barrel bore = registry.<HeadMaterialStats>getMaterialStats(barrel.materialId(), HeadMaterialStats.ID)
                .map(h -> new GunStats.Barrel(h.attack(), h.miningSpeed()))
                .orElse(new GunStats.Barrel(GunStats.REF_ATTACK, GunStats.REF_SPEED));
        GunStats.Stock grip = registry.<HandleMaterialStats>getMaterialStats(stock.materialId(), HandleMaterialStats.ID)
                .map(h -> new GunStats.Stock(h.meleeSpeed(), h.durability()))
                .orElse(GunStats.Stock.PLAIN);
        return GunStats.of(bore, lock.grade(), grip, grade);
    }

    /** The parts in plan order: barrel, lock, stock. */
    public List<Piece> pieces() {
        return List.of(barrel, lock, stock);
    }

    /** Every effect the parts' forms bring. */
    public List<GunForm.Effect> effects() {
        List<GunForm.Effect> out = new ArrayList<>();
        pieces().forEach(p -> p.spec().ifPresent(s -> out.addAll(s.effects())));
        return out;
    }

    /** Whether a part's form makes this gun load from charge cells, not bullets (the Coil barrel, #1173). */
    public boolean cellFed() {
        return pieces().stream().anyMatch(p -> p.spec().map(GunForms.Spec::cellFed).orElse(false));
    }

    /** The gun's maker: its lock's form, when that form is a house. */
    public Optional<GunForms.Spec> house() {
        return lock.spec().filter(GunForms.Spec::house);
    }

    /** The first relic part, barrel to stock. */
    public Optional<GunForms.Spec> relic() {
        return pieces().stream().flatMap(p -> p.spec().stream()).filter(GunForms.Spec::relic).findFirst();
    }

    public GunForm.Rarity rarity() {
        return GunForm.Rarity.of(grade.ordinal(), relic().isPresent());
    }

    /** The parts a gun is built from, by the order a gun plan lays them. */
    public static List<Item> parts() {
        return List.of(Gunsmith.BARREL.get(), Gunsmith.LOCK.get(), Gunsmith.STOCK.get());
    }
}
