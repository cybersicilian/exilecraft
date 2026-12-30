package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;

import com.cybersicilian.exile_core.ledger.client.GuideReaders.Open;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;

/** One catalogue for live book registries, single-mod readers and the two written Wake Hall guides. */
final class GuideIndex {
    enum Topic {
        BASICS(Items.COMPASS), NATURE(Items.OAK_SAPLING), TOOLS(Items.ANVIL),
        MACHINES(Items.REDSTONE), MAGIC(Items.AMETHYST_SHARD), ADVENTURE(Items.MAP), OTHER(Items.BOOK);

        final Item icon;
        Topic(Item icon) { this.icon = icon; }
        Component label() { return tr("guides." + name().toLowerCase(Locale.ROOT)); }

        static Topic of(ResourceLocation id) {
            return switch (id.getNamespace()) {
                case "parcool", "punchy_moves", "create" -> BASICS;
                case "alexsmobs", "tide", "wildernature", "betterfishtanks", "complicated_bees", "dynamictrees",
                        "mysticalagriculture", "twilightdelight" -> NATURE;
                case "tconstruct", "modulargolems" -> TOOLS;
                case "voltaic", "ae2", "immersiveengineering", "minetorio" -> MACHINES;
                case "ars_nouveau", "botania", "neovitae", "hexalia", "irons_spellbooks", "goety" -> MAGIC;
                case "apotheosis", "aether", "alexscaves", "monsterexpansion", "superbwarfare" -> ADVENTURE;
                default -> OTHER;
            };
        }
    }

    record Entry(ResourceLocation id, Topic topic, Component title, String mod, Open reader) {
        String words() {
            return title.getString() + " " + mod + " " + topic.label().getString() + " " + id + " "
                    + id.toString().replace('_', ' ') + switch (id.getNamespace()) {
                case "voltaic" -> " nuclear science electrodynamics power reactor";
                case "exile_core" -> " " + Language.getInstance().getOrDefault(
                        "exile_core.guide." + id.getPath() + ".keywords", "");
                case "create" -> " ponder scenes tutorials";
                case "tconstruct" -> " tinkers construct";
                case "ae2" -> " storage applied energistics";
                case "punchy_moves" -> " camera emotes";
                default -> "";
            };
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    static List<Entry> load() {
        GuideIndex index = new GuideIndex();
        index.populate();
        // Stable within a subject: introductory volumes come before advanced ones.
        index.entries.sort(Comparator.comparing(Entry::topic));
        return List.copyOf(index.entries);
    }

    private void populate() {
        written("survivalist", Topic.BASICS);
        written("bug_bible", Topic.NATURE);
        special("punchy_moves:tutorial", b -> GuideWords.read(b, "punchy_moves"));
        item("parcool:parcool_guide");
        special("create:ponder", b -> GuideWords.read(b, "create"));
        item("alexsmobs:animal_dictionary");
        item("wildernature:field_guide");
        item("tide:fishing_journal", GuideReaders::fishing);
        item("betterfishtanks:guide_book");
        for (String volume : List.of("materials_and_you", "puny_smelting", "mighty_smelting", "fantastic_foundry",
                "tinkers_gadgetry", "encyclopedia")) {
            item("tconstruct:" + volume);
        }
        item("immersiveengineering:manual");
        item("minetorio:guide_book");
        if (ModList.get().isLoaded("ars_nouveau")) written("spellbuilding", Topic.MAGIC);
        item("ars_nouveau:worn_notebook");
        if (ModList.get().isLoaded("apotheosis")) worldTiers();
        item("alexscaves:cave_book");
        item("monsterexpansion:guidebook");
        item("aether:book_of_lore");
        item("voltaic:guidebook", GuideReaders::voltaic);
        int first = entries.size();
        GuideReaders.discover(this::add);
        entries.subList(first, entries.size()).sort(Comparator.comparing(e -> e.title().getString()));
    }

    private void written(String name, Topic topic) {
        String prefix = "exile_core.guide." + name + ".";
        if (Language.getInstance().has(prefix + "1.title")) entries.add(new Entry(
                ResourceLocation.fromNamespaceAndPath("exile_core", name), topic,
                Component.translatable(prefix + "1.title"), "Exilecraft", b -> {
                    for (int n = 1; Language.getInstance().has(prefix + n + ".title"); n++) {
                        b.begin(prefix + n, prefix + n + ".title");
                        b.add(prefix + n);
                    }
                }));
    }

    private void worldTiers() {
        entries.add(new Entry(ResourceLocation.parse("apotheosis:world_tiers"), Topic.ADVENTURE,
                tr("guides.world_tiers"), "Apotheosis", b -> {
                    for (String step : List.of("introduction", "world_tiers", "tier_name", "tier_difficulty", "detailed_info", "activate")) {
                        String key = "tutorial.apotheosis.world_tier." + step;
                        b.begin(step, key + ".title");
                        b.add(key + ".desc");
                    }
                }));
    }

    private void item(String id) {
        ResourceLocation key = ResourceLocation.parse(id);
        item(id, b -> GuideFiles.read(b, key.getNamespace(), key.getPath()));
    }

    private void item(String id, Open read) {
        ResourceLocation key = ResourceLocation.parse(id);
        BuiltInRegistries.ITEM.getOptional(key).ifPresent(item -> add(key, item.getDescription(), read));
    }

    private void special(String id, Open read) {
        ResourceLocation key = ResourceLocation.parse(id);
        if (ModList.get().isLoaded(key.getNamespace())) add(key, tr("guides." + key.getPath()), read);
    }

    private void add(ResourceLocation id, Component title, Open read) {
        if (entries.stream().anyMatch(book -> book.id().equals(id))) return;
        String mod = ModList.get().getModContainerById(id.getNamespace())
                .map(m -> m.getModInfo().getDisplayName()).orElse(id.getNamespace());
        entries.add(new Entry(id, Topic.of(id), title, mod, read));
    }
}
