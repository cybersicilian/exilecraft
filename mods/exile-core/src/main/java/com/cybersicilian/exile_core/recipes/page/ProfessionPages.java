package com.cybersicilian.exile_core.recipes.page;

import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Things;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Items;

/** What a villager of each profession works at. */
final class ProfessionPages {
    private static final PageKind PROFESSIONS = PageKind.of(Paper.id("professions"), Things.of(Items.LECTERN));

    private ProfessionPages() {}

    static void write(RecipeBook.Writer w) {
        BuiltInRegistries.VILLAGER_PROFESSION.holders().filter(p -> p.value() != VillagerProfession.NONE).forEach(p -> {
            List<Things> at = BuiltInRegistries.POINT_OF_INTEREST_TYPE.holders().filter(t -> p.value().acquirableJobSite().test(t))
                    .flatMap(t -> t.value().matchingStates().stream()).map(s -> s.getBlock()).distinct().map(b -> Things.of(b)).toList();
            ResourceLocation id = p.key().location();
            Component name = Component.translatable("entity.minecraft.villager." + (id.getNamespace().equals("minecraft") ? "" : id.getNamespace() + ".") + id.getPath());
            if (!Things.any(at).isEmpty()) {
                w.page(new LaidPage(PROFESSIONS, id.withPrefix("/profession/"), 130, 26).keep(Things.any(at), 4, 4).text(name, 28, 9, Paper.INK).shownOnly().byHand(true));
            }
        });
    }
}
