package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.artifact.ArtifactCard;
import com.cybersicilian.exile_core.artefact.Artefacts;
import com.cybersicilian.exile_core.artefact.HeirloomData;
import com.cybersicilian.exile.rules.artifact.ArtifactProfile;
import com.cybersicilian.exile.rules.realm.calc.Heirlooms;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Ids;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile.rules.story.delve.Goods;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.emporium.EmporiumSettings;
import com.cybersicilian.exile_legends.realm.RealmData;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * Turns a delve's planned goods ({@link Goods}, #2329) into items: what a grave or the hoard holds is the history's,
 * never a random table. Each {@link Goods.Good} names its kind, its people and its grade (an act); the items that make
 * it are data, the loot table {@code exile_legends:delve/goods/<kind>[/<people>]/act_<n>} (an heirloom's kind is
 * {@code heirloom/<form>}), so a pack or a people can dress its dead without code. The nearest table at or below the
 * good's grade serves, a people's own before the shared one, then the kind's table with no act; relics fall back to
 * gear (a beast's victims were armed like anyone). The table is rolled with a seed of the site and the good, so one
 * delve gives one list, every time. No coins, no XP (README rule 8): the tables hold gear, keepsakes and heirlooms.
 *
 * <p>Every good is marked with whose it was: a grave's with the dead's name, an heirloom with its title as the
 * Chronicle told it, its artifact id ({@value #HEIRLOOM} in custom data), its runtime stats adapted via
 * {@link Artefacts#adaptArtifact} (#3287), and what its making generated: its trait and history as lore and its
 * sprite's parts ({@value #ART}).
 */
public final class DelveGoods {
    /** Custom-data key on an heirloom stack: its realm artifact id. */
    public static final String HEIRLOOM = HeirloomData.ID;
    /** Custom-data key on an heirloom stack: its sprite's parts library ids, bottom layer first (#1425). */
    public static final String ART = "exile_artifact_art";
    /** Custom-data key on an heirloom stack: its {@code ArtifactForm} enum name (#3287). */
    public static final String HEIRLOOM_FORM = HeirloomData.FORM;
    /** Custom-data key on a regalia heirloom stack: its active verb id ({@code command}, {@code purify}, ...) (#3287). */
    public static final String HEIRLOOM_VERB = "exile_heirloom_verb";
    /** Custom-data key on an heirloom stack: its generated artifact trait id ({@code artifact_...}) (#3287). */
    public static final String HEIRLOOM_TRAIT = "exile_heirloom_trait";
    private static final String ROOT = "delve/goods/";

    private DelveGoods() {
    }

    /** The goods the plan gives the content {@code source} (a grave or a lost heirloom), as items; may be empty. */
    static List<ItemStack> of(ServerLevel level, BlockPos at, DelvePlanned planned, Content source) {
        List<ItemStack> out = new ArrayList<>();
        for (Goods.Good g : planned.goods()) {
            if (g.source().equals(source)) out.addAll(items(level, at, planned, g));
        }
        return out;
    }

    /** Puts {@code stacks} into the container at {@code at}, slot by slot; what does not fit is left out. */
    static void fill(ServerLevel level, BlockPos at, List<ItemStack> stacks) {
        if (level.getBlockEntity(at) instanceof com.cybersicilian.exile_core.loot.find.FindBlockEntity find) { // each player's own
            for (int i = 0; i < Math.min(stacks.size(), com.cybersicilian.exile_core.loot.find.FindBlockEntity.SLOTS); i++) {
                find.setFixed(i, stacks.get(i));
            }
            return;
        }
        if (!(level.getBlockEntity(at) instanceof Container box)) return;
        int slot = 0;
        for (ItemStack s : stacks) {
            if (slot >= box.getContainerSize()) break;
            box.setItem(slot++, s);
        }
        box.setChanged();
    }

    private static List<ItemStack> items(ServerLevel level, BlockPos at, DelvePlanned planned, Goods.Good g) {
        MinecraftServer server = level.getServer();
        Optional<LootTable> table = table(server, g);
        if (table.isEmpty()) return List.of();
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(at))
                .create(LootContextParamSets.CHEST);
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : table.get().getRandomItems(params, seed(planned, g))) {
            if (s.isEmpty()) continue;
            ItemStack marked = mark(level, planned, g, s);
            if (!marked.isEmpty()) out.add(marked);
        }
        return out;
    }

    /** The first table that exists of the good's lookup order. */
    private static Optional<LootTable> table(MinecraftServer server, Goods.Good g) {
        for (ResourceLocation id : candidates(server, g)) {
            LootTable t = server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
            if (t != LootTable.EMPTY) return Optional.of(t);
        }
        return Optional.empty();
    }

    /** The tables a good may come from, most particular first. */
    private static List<ResourceLocation> candidates(MinecraftServer server, Goods.Good g) {
        List<String> kinds = new ArrayList<>();
        // The simulation sends a family. A victory horn must never take the blade family's sword loot.
        g.heirloom().ifPresent(h -> {
            var form = RealmData.heirloomProfile(server, h.artifact().v()).map(ArtifactProfile::form)
                    .orElseGet(() -> Heirlooms.form(physical(server, h).form()));
            kinds.add("heirloom/" + (form == com.cybersicilian.exile.rules.artifact.ArtifactForm.CHALICE
                    ? "relic" : form.id()));
        });
        kinds.add(g.kind().name().toLowerCase(Locale.ROOT));
        if (g.kind() == Goods.Kind.RELICS) kinds.add("gear");
        String people = path(g.people().v());
        List<ResourceLocation> out = new ArrayList<>();
        for (String kind : kinds) {
            for (int act = Math.max(0, g.grade()); act >= 0; act--) {
                if (!people.isEmpty()) add(out, kind + "/" + people + "/act_" + act);
                add(out, kind + "/act_" + act);
            }
            if (!people.isEmpty()) add(out, kind + "/" + people);
            add(out, kind);
        }
        return out;
    }

    private static void add(List<ResourceLocation> out, String path) {
        ResourceLocation id = ResourceLocation.tryBuild(ExileLegends.MOD_ID, ROOT + path);
        if (id != null) out.add(id);
    }

    /** A people's id as a path segment: lower case, anything a path can't hold as an underscore. */
    private static String path(String people) {
        return people == null ? "" : people.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
    }

    /** One seed per good: the site, its event and whose or which it is, so two graves of one battle differ. */
    private static long seed(DelvePlanned planned, Goods.Good g) {
        long who = switch (g.source()) {
            case Content.Grave grave -> grave.dead().v();
            case Content.Lost lost -> lost.artifact().v();
            default -> 0;
        };
        long h = planned.site() * 0x9E3779B97F4A7C15L;
        h = (h ^ g.event()) * 0xBF58476D1CE4E5B9L;
        h = (h ^ who) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    /** Whose it was: the dead's name on a grave's goods; an heirloom's real stats, title, lore and art (#3287). */
    private static ItemStack mark(ServerLevel level, DelvePlanned planned, Goods.Good g, ItemStack base) {
        MinecraftServer server = level.getServer();
        ItemStack stack = base;
        if (g.source() instanceof Content.Grave grave) {
            String name = planned.names().get((long) grave.dead().v());
            if (name != null && !name.isBlank()) {
                stack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("From the grave of " + name.strip()))));
            }
        }
        if (g.heirloom().isPresent()) stack = dress(level, g.heirloom().get(), stack, g.grade());
        return stack;
    }

    /** An heirloom's real stats, title, lore and art on {@code base} (#3287). */
    private static ItemStack dress(ServerLevel level, Goods.Heirloom h, ItemStack base, int grade) {
        MinecraftServer server = level.getServer();
        ItemStack stack = base;
        int id = h.artifact().v();
        ArtifactProfile profile = RealmData.heirloomProfile(server, id)
                .orElseGet(() -> synthesizeProfile(server, h));
        var find = new HeirloomData.Find(server, grade < 0 ? profile.act() : grade, EmporiumSettings::firstAct);
        ItemStack adapted = HeirloomData.drop(stack, profile, find, id);
        if (!adapted.isEmpty()) stack = adapted;

        String title = RealmData.heirloomTitle(server, id)
                .orElseGet(() -> Heirlooms.word(profile.mainMaterialId()) + " " + profile.form().noun);
        // Preserve the chronicle name for quest recognition and identify the actual piece beside it.
        Component name = Artefacts.mark(stack).isPresent() || profile.kind() == com.cybersicilian.exile.rules.artifact.ArtifactForm.Kind.LEGENDARY
                ? stack.getHoverName().copy().append(" • ").append(title)
                : Component.literal(title);
        stack.set(DataComponents.CUSTOM_NAME, name);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putInt(HEIRLOOM, id);
            tag.putString(HEIRLOOM_FORM, profile.form().name());
            tag.putString(HEIRLOOM_TRAIT, profile.traitId());
            profile.regaliaVerb().ifPresent(v -> tag.putString(HEIRLOOM_VERB, v));
        });
        Optional<ArtifactCard> card = RealmData.heirloomCard(server, id);
        if (card.isPresent()) {
            carry(stack, card.get());
        } else {
            carry(stack, ArtifactCard.of(fallback(server, h)));
        }
        return stack;
    }

    /**
     * A realm heirloom as an item outside a delve's hoard (#1660): one lost in the open, or in its holder's keeping,
     * that an undertaking sends a player to recover or take. The same item a hoard would hold.
     */
    public static ItemStack heirloom(ServerLevel level, Artifact a) {
        ItemStack base = new ItemStack(com.cybersicilian.exile_legends.heirloom.HeirloomInit.HEIRLOOM.get());
        return dress(level, new Goods.Heirloom(com.cybersicilian.exile.rules.story.Ref.of(a.id()), a.form(), a.materialTag()), base, -1);
    }

    /** The realm artifact an item is, by its id; empty for anything else. */
    public static java.util.OptionalInt heirloomId(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (stack.isEmpty() || data == null || !data.contains(HEIRLOOM)) return java.util.OptionalInt.empty();
        var tag = data.copyTag();
        return tag.contains(HEIRLOOM, Tag.TAG_INT) ? java.util.OptionalInt.of(tag.getInt(HEIRLOOM))
                : java.util.OptionalInt.empty();
    }

    /** An account of a loss need not have a surviving, stocked heirloom. Never roll the loot to check. */
    static boolean plannedPrize(MinecraftServer server, DelvePlanned plan, Content.Lost lost, int retained) {
        // Missing stock on a legacy plan can be corrected. A removed table alone cannot forgive a lost item.
        return plan.goods().stream().anyMatch(g -> g.source().equals(lost)
                && g.heirloom().filter(h -> h.artifact().equals(lost.artifact())).isPresent()
                && (lost.artifact().id().v() == retained || table(server, g).isPresent()));
    }

    /** Same physical evidence for a journey and a site. Inspect personal slots, never a menu or a coffer. */
    public static boolean carries(ServerPlayer player, int artifact) {
        if (artifact < 0) return false;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (heirloomId(inventory.getItem(i)).orElse(-1) == artifact) return true;
        }
        return false;
    }

    private static ArtifactProfile synthesizeProfile(MinecraftServer server, Goods.Heirloom h) {
        return ArtifactProfile.of(fallback(server, h));
    }

    private static com.cybersicilian.exile.rules.artifact.Artifact fallback(MinecraftServer server, Goods.Heirloom h) {
        return Heirlooms.generate(physical(server, h), server.overworld().getSeed(),
                "a forgotten smith", "a fallen house", -100);
    }

    private static Artifact physical(MinecraftServer server, Goods.Heirloom h) {
        Artifact stub = new Artifact(h.artifact().id(), h.form(), h.material(),
                new Ids.PersonId(0), Optional.empty(), Optional.empty(), Optional.empty(), List.of());
        return Heirlooms.commissioned(stub, server.overworld().getSeed());
    }

    /**
     * What the heirloom's making generated (#1425): its trait and history as lore, and its sprite's parts library
     * ids ({@value #ART} in custom data, bottom layer first) for a renderer that assembles them (ArtSprite).
     */
    private static void carry(ItemStack s, ArtifactCard card) {
        boolean nativeArt = Artefacts.mark(s).isPresent();
        List<Component> lore = new ArrayList<>();
        if (nativeArt) lore.addAll(s.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines());
        else ArtifactCard.wrap(card.trait(), ArtifactCard.LORE_WIDTH)
                .forEach(l -> lore.add(Component.literal(l).withStyle(ChatFormatting.GOLD)));
        int traitLines = lore.size();
        card.history().forEach(h -> ArtifactCard.wrap(h, ArtifactCard.LORE_WIDTH)
                .forEach(l -> lore.add(Component.literal(l).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC))));
        s.set(DataComponents.LORE, new ItemLore(lore));
        ListTag art = new ListTag();
        if (!nativeArt) card.art().forEach(id -> art.add(StringTag.valueOf(id)));
        CustomData.update(DataComponents.CUSTOM_DATA, s, tag -> {
            if (!nativeArt) tag.put(ART, art);
            tag.putInt(HeirloomData.HISTORY, lore.size() - traitLines);
            card.power().ifPresent(p -> tag.putString(HeirloomData.POWER, p.encode()));
        });
    }
}
