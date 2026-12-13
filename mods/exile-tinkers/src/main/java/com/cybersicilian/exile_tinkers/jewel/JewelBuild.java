package com.cybersicilian.exile_tinkers.jewel;

import com.cybersicilian.exile_tinkers.lapidary.GemCut;
import com.cybersicilian.exile_tinkers.lapidary.Lapidary;
import com.cybersicilian.exile.rules.assembly.ToolGrade;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.Forged;
import com.cybersicilian.exile_tinkers.forge.ForgedTools;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.shadowsoffire.apotheosis.socket.gem.GemItem;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/**
 * Item component {@code exile_tinkers:jewel_build} on a ring, pendant or circlet assembled on the bench (#684):
 * every laid part's Tinkers material and forging grade, the bench fit, and the overall {@link ToolGrade} (with each
 * set gem's cut/purity grade counted as a part grade).
 */
public record JewelBuild(List<Piece> parts, ForgeQuality fit, ForgeQuality grade) {
    public record Piece(String material, ForgeQuality grade) {
        public static final Codec<Piece> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("material").forGetter(Piece::material),
                Forged.QUALITY.fieldOf("grade").forGetter(Piece::grade)
        ).apply(i, Piece::new));

        public static final StreamCodec<ByteBuf, Piece> STREAM = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Piece::material,
                Forged.QUALITY_STREAM, Piece::grade,
                Piece::new);

        static Piece of(ItemStack part) {
            return new Piece(IMaterialItem.getMaterialFromStack(part).toString(), ForgedTools.gradeOf(part));
        }

        public MaterialId materialId() {
            MaterialVariantId id = MaterialVariantId.tryParse(material);
            return id == null ? MaterialId.UNKNOWN : id.getId();
        }
    }

    public static final Codec<JewelBuild> CODEC = RecordCodecBuilder.create(i -> i.group(
            Piece.CODEC.listOf().fieldOf("parts").forGetter(JewelBuild::parts),
            Forged.QUALITY.fieldOf("fit").forGetter(JewelBuild::fit),
            Forged.QUALITY.fieldOf("grade").forGetter(JewelBuild::grade)
    ).apply(i, JewelBuild::new));

    public static final StreamCodec<ByteBuf, JewelBuild> STREAM = StreamCodec.composite(
            Piece.STREAM.apply(ByteBufCodecs.list()), JewelBuild::parts,
            Forged.QUALITY_STREAM, JewelBuild::fit,
            Forged.QUALITY_STREAM, JewelBuild::grade,
            JewelBuild::new);

    /** Builds a {@link JewelBuild} from the ordered parts laid on the bench, counting each set gem's cut grade. */
    public static JewelBuild of(List<ItemStack> ordered, ForgeQuality fit) {
        List<Piece> pieces = new ArrayList<>();
        List<ForgeQuality> grades = new ArrayList<>();
        for (ItemStack part : ordered) {
            Piece piece = Piece.of(part);
            pieces.add(piece);
            grades.add(piece.grade());
            ItemStack gem = part.get(Jewelry.SET_GEM.get());
            if (gem != null && !gem.isEmpty()) {
                grades.add(gemGrade(gem));
            }
        }
        return new JewelBuild(List.copyOf(pieces), fit, ToolGrade.of(grades, fit));
    }

    /**
     * A cut gem's grade: the grade it was cut to on the lapidary wheel ({@link GemCut}, #683), else a Forged stamp if
     * it has one, else mapped from its Apotheosis purity.
     */
    public static ForgeQuality gemGrade(ItemStack gem) {
        GemCut cut = gem.get(Lapidary.CUT.get());
        if (cut != null) {
            return cut.grade();
        }
        Forged forged = gem.get(Forge.FORGED.get());
        if (forged != null) {
            return forged.quality();
        }
        Purity purity = GemItem.getPurity(gem);
        if (purity == null) {
            return ForgeQuality.PLAIN;
        }
        return switch (purity) {
            case CRACKED, CHIPPED -> ForgeQuality.ROUGH;
            case FLAWED, NORMAL -> ForgeQuality.PLAIN;
            case FLAWLESS -> ForgeQuality.FINE;
            case PERFECT -> ForgeQuality.MASTERWORK;
        };
    }

    /** True when any band, chain, or setting part is in the given Tinkers material tag. */
    public boolean hasMaterialTag(TagKey<IMaterial> tag) {
        var reg = MaterialRegistry.getInstance();
        for (Piece p : parts) {
            if (reg.isInTag(p.materialId(), tag)) {
                return true;
            }
        }
        return false;
    }

    /** True when any part's material path matches {@code path} (e.g. {@code "silver"}). */
    public boolean hasMaterialPath(String path) {
        for (Piece p : parts) {
            if (p.materialId().getPath().equals(path)) {
                return true;
            }
        }
        return false;
    }

    /** The primary band or chain material id, or {@code MaterialId.UNKNOWN} if empty. */
    public MaterialId primaryMaterial() {
        return parts.isEmpty() ? MaterialId.UNKNOWN : parts.getFirst().materialId();
    }
}
