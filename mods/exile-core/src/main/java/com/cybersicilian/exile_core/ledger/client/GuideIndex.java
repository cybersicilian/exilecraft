package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;

import com.cybersicilian.exile_core.ledger.GuideMenus;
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
import net.minecraft.world.item.ItemStack;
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

    record Chapter(Component title, Component text) {}

    /** Chapters stay on the paper. Only the three GuideMenus have neither chapters nor a client reader. */
    record Entry(ResourceLocation id, Topic topic, Component title, String mod, Open reader, List<Chapter> chapters) {
        String words() {
            StringBuilder headings = new StringBuilder();
            for (Chapter chapter : chapters) headings.append(chapter.title().getString()).append(' ');
            return headings + title.getString() + " " + mod + " " + topic.label().getString() + " " + id + " "
                    + id.toString().replace('_', ' ') + switch (id.getNamespace()) {
                case "voltaic" -> " nuclear science electrodynamics power reactor";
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
        special("create:ponder", () -> GuideReaders.screen("net.createmod.ponder.foundation.ui.PonderIndexScreen"));
        item("parcool:parcool_guide", () -> GuideReaders.call("com.alrex.parcool.client.gui.GuiHelper", "openGuideGui"));
        special("punchy_moves:tutorial", GuideReaders::moves);
        item("alexsmobs:animal_dictionary", () -> GuideReaders.dictionary(
                new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("alexsmobs:animal_dictionary")))));
        item("betterfishtanks:guide_book", () -> GuideReaders.screen("net.mint_gaming_studios.betterfishtanksmod.screen.GuideBookScreen"));
        item("tide:fishing_journal", () -> GuideReaders.call("com.li64.tide.client.TideClientHelper", "openJournalScreen"));
        for (String volume : List.of("materials_and_you", "puny_smelting", "mighty_smelting", "fantastic_foundry",
                "tinkers_gadgetry", "encyclopedia")) {
            item("tconstruct:" + volume, () -> GuideReaders.tinkers(volume, Component.translatable("item.tconstruct." + volume)));
        }
        item("immersiveengineering:manual", GuideReaders::engineering);
        item("minetorio:guide_book", () -> GuideReaders.screen("com.projectreddog.minetorio.client.GuideScreen"));
        item("ars_nouveau:worn_notebook", () -> GuideReaders.call("com.hollingsworth.arsnouveau.api.documentation.DocClientUtils", "openBook"));
        item("alexscaves:cave_book", () -> GuideReaders.screen("com.github.alexmodguy.alexscaves.client.gui.book.CaveBookScreen"));
        item("monsterexpansion:guidebook", () -> GuideReaders.call("net.saksolm.monsterexpansion.util.ClientAccess", "openGuidebook"));
        if (ModList.get().isLoaded("apotheosis")) worldTiers();
        for (GuideMenus menu : GuideMenus.values()) item(menu.id.toString(), null);
        int first = entries.size();
        GuideReaders.discover(this::add);
        entries.subList(first, entries.size()).sort(Comparator.comparing(e -> e.title().getString()));
    }

    private void written(String name, Topic topic) {
        String prefix = "exile_core.guide." + name + ".";
        List<Chapter> chapters = new ArrayList<>();
        for (int n = 1; Language.getInstance().has(prefix + n + ".title"); n++) {
            chapters.add(new Chapter(Component.translatable(prefix + n + ".title"), Component.translatable(prefix + n)));
        }
        if (!chapters.isEmpty()) entries.add(new Entry(ResourceLocation.fromNamespaceAndPath("exile_core", name),
                topic, chapters.getFirst().title(), "Exilecraft", null, List.copyOf(chapters)));
    }

    // Closing the native overlay can press Activate. Reread its lessons without changing the player's tier.
    private void worldTiers() {
        var chapters = List.of("introduction", "world_tiers", "tier_name", "tier_difficulty", "detailed_info", "activate")
                .stream().map(step -> "tutorial.apotheosis.world_tier." + step)
                .map(key -> new Chapter(Component.translatable(key + ".title"), Component.translatable(key + ".desc"))).toList();
        entries.add(new Entry(ResourceLocation.parse("apotheosis:world_tiers"), Topic.ADVENTURE,
                tr("guides.world_tiers"), "Apotheosis", null, chapters));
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
        entries.add(new Entry(id, Topic.of(id), title, mod, read, List.of()));
    }
}
