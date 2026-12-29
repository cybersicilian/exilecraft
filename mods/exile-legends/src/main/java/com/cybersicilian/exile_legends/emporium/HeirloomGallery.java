package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile.rules.artifact.ArtifactCard;
import com.cybersicilian.exile_legends.delve.DelveGoods;
import com.cybersicilian.exile_legends.heirloom.HeirloomInit;
import com.cybersicilian.exile_legends.heirloom.HeirloomSprite;
import com.cybersicilian.exile_legends.realm.RealmData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Brass impressions of Chronicle pieces. Never call the drop path: it can claim a unique item. */
final class HeirloomGallery {
    private HeirloomGallery() {}

    private static final List<List<String>> PATTERNS = List.of(
            List.of("book/cloth/dreadvelvet", "book/setting/electrum", "book/engraving/star_1"),
            List.of("blade/head/cobalt", "blade/handle/dragon_bone", "blade/binding/leather", "blade/gem/ruby"),
            List.of("crown/setting/gold", "crown/gem/starglass", "crown/engraving/house_mark_1"),
            List.of("axe/head/elementium", "axe/handle/moonhorn", "axe/binding/dreadvelvet"),
            List.of("chalice/setting/electrum", "chalice/gem/amethyst", "chalice/engraving/knot_0"));

    static List<ItemStack> collect(MinecraftServer server, long seed) {
        return arrange(RealmData.heirloomCards(server), seed);
    }

    static List<ItemStack> arrange(List<ArtifactCard> cards, long seed) {
        var result = new ArrayList<ItemStack>();
        for (List<String> pattern : PATTERNS) {
            var form = HeirloomSprite.formOf(pattern);
            var matching = cards.stream().filter(c -> HeirloomSprite.formOf(c.art()).equals(form)
                    && HeirloomSprite.recipeOf(c.art()).isPresent()).toList();
            int i = result.size();
            ArtifactCard card = matching.isEmpty() ? null : matching.get(Math.floorMod(seed + i, matching.size()));
            ListTag art = new ListTag();
            for (String part : card == null ? pattern : card.art()) art.add(StringTag.valueOf(part));
            var impression = new ItemStack(HeirloomInit.HEIRLOOM.get());
            CustomData.update(DataComponents.CUSTOM_DATA, impression, tag -> tag.put(DelveGoods.ART, art));
            impression.set(DataComponents.CUSTOM_NAME, card == null
                    ? Component.translatable("message.exile_legends.rhev.cast." + i) : Component.literal(card.title()));
            result.add(impression);
        }
        return List.copyOf(result);
    }
}
