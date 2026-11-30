package com.cybersicilian.exile_core.leads;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.hints.HintBook;
import com.cybersicilian.exile.rules.leads.Chapter;
import com.cybersicilian.exile.rules.leads.Lead;
import com.cybersicilian.exile.rules.leads.LeadBook;
import com.cybersicilian.exile.rules.leads.LeadProgress;
import com.cybersicilian.exile.rules.leads.Step;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.hints.HintsSeen;
import com.cybersicilian.exile_core.ledger.Ledger;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Leads: the pack's quests, written in the Ledger (its Leads spread) in the player's own voice, one chapter per
 * act. Not a separate quest book (one-mod rule: no second quest book) and nothing on screen: a quill scratch and
 * the HUD's quill mark when the book changes, the lead struck through when it closes. Closing a lead opens what
 * comes after, writes its notes into Notes, sets flags other systems read to allow a verb ({@link #knows}), and
 * rarely gives an item. Never XP or coins. Guide: {@code docs/leads.md}.
 *
 * <p>Steps are fed from the hint triggers ({@link ExileHints#fire} passes every trigger here, enabled or not), from
 * kills ({@link LeadEvents}) and from readings of the world every two seconds (items held, skill levels, biome,
 * dimension, advancements). The rules are {@link LeadBook} in the rules library; the data is {@link LeadTable}.
 */
public final class ExileLeads {
    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    /** A player's leads; kept through death. */
    public static final Supplier<AttachmentType<LeadsSaved>> LEADS =
            ATTACHMENTS.register("leads", () -> AttachmentType.serializable(LeadsSaved::new).copyOnDeath().build());

    /** Players within this many blocks of a kill share a {@code kill} step (bosses are fought together). */
    static final double SHARE_KILLS = 48;

    private ExileLeads() {}

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        ActCard.init(modBus);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(LeadTable.INSTANCE));
        NeoForge.EVENT_BUS.register(new LeadEvents());
    }

    public static LeadBook book() { return LeadTable.INSTANCE.book(); }

    public static LeadProgress of(ServerPlayer player) { return player.getData(LEADS).progress(); }

    /** The act the player is in: one past their latest closed chapter ({@link LeadBook#act}). */
    public static int act(ServerPlayer player) { return book().act(of(player)); }

    /** Whether the player has learned a flag by closing a lead (e.g. {@code exile_core:fire}). */
    public static boolean knows(ServerPlayer player, String flag) { return of(player).knows(flag); }

    // ---- feeding steps ----------------------------------------------------------------------------------------

    /** A hint trigger happened ({@link ExileHints#fire} calls this for every trigger). */
    public static void trigger(ServerPlayer player, String trigger, Predicate<String> matches, int amount) {
        if (player.isSpectator()) return;
        LeadBook book = book();
        LeadProgress p = of(player);
        if (!book.listens(p, Step.Kind.TRIGGER, trigger)) return;
        apply(player, book.tally(p, Step.Kind.TRIGGER, trigger, matches, amount));
    }

    /** Whether an unclosed lead of this player listens to this hint trigger (cheap check before polling the world). */
    public static boolean listens(ServerPlayer player, String trigger) {
        return book().listens(of(player), Step.Kind.TRIGGER, trigger);
    }

    /** A mob died near the player (or by their hand). */
    static void killed(ServerPlayer player, Entity dead) {
        LeadBook book = book();
        LeadProgress p = of(player);
        if (!book.listens(p, Step.Kind.KILL, null)) return;
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType()).toString();
        apply(player, book.tally(p, Step.Kind.KILL, null, m -> {
            if (!m.startsWith("#")) return HintBook.glob(m, id);
            ResourceLocation tag = ResourceLocation.tryParse(m.substring(1));
            return tag != null && dead.getType().is(TagKey.create(Registries.ENTITY_TYPE, tag));
        }, 1));
    }

    /** Reads the world for every state step this player still has to do; called every two seconds and on login. */
    static void read(ServerPlayer player) {
        if (player.isSpectator()) return;
        LeadBook book = book();
        LeadProgress p = of(player);
        apply(player, book.settle(p));
        if (!book.watching(p, Step.Kind.HAVE).isEmpty()) {
            apply(player, book.read(p, Step.Kind.HAVE, s -> held(player, s.match())));
        }
        if (!book.watching(p, Step.Kind.SKILL).isEmpty()) {
            apply(player, book.read(p, Step.Kind.SKILL, s -> Skill.byId(s.trigger())
                    .map(sk -> XpCurve.levelForXp(ExileXp.of(player).xp(sk))).orElse(0)));
        }
        if (!book.watching(p, Step.Kind.BIOME).isEmpty()) {
            Holder<Biome> biome = player.level().getBiome(player.blockPosition());
            String id = biome.unwrapKey().map(k -> k.location().toString()).orElse("");
            apply(player, book.read(p, Step.Kind.BIOME, s -> any(s.match(), m -> {
                if (!m.startsWith("#")) return HintBook.glob(m, id);
                ResourceLocation tag = ResourceLocation.tryParse(m.substring(1));
                return tag != null && biome.is(TagKey.create(Registries.BIOME, tag));
            }) ? s.count() : 0));
        }
        if (!book.watching(p, Step.Kind.DIMENSION).isEmpty()) {
            String dim = player.level().dimension().location().toString();
            apply(player, book.read(p, Step.Kind.DIMENSION, s -> any(s.match(), m -> HintBook.glob(m, dim)) ? s.count() : 0));
        }
        if (!book.watching(p, Step.Kind.ADVANCEMENT).isEmpty()) {
            apply(player, book.read(p, Step.Kind.ADVANCEMENT, s -> any(s.match(), m -> {
                ResourceLocation rl = ResourceLocation.tryParse(m);
                AdvancementHolder adv = rl == null ? null : player.server.getAdvancements().get(rl);
                return adv != null && player.getAdvancements().getOrStartProgress(adv).isDone();
            }) ? s.count() : 0));
        }
    }

    /** How many items matching a step's pattern the player carries. */
    static int held(ServerPlayer player, String match) {
        int n = 0;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (!st.isEmpty() && any(match, itemMatcher(st))) n += st.getCount();
        }
        return n;
    }

    /** Matches item ids, globs and {@code #item_tags} against a stack. */
    public static Predicate<String> itemMatcher(ItemStack stack) {
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return m -> {
            if (!m.startsWith("#")) return HintBook.glob(m, id);
            ResourceLocation tag = ResourceLocation.tryParse(m.substring(1));
            return tag != null && stack.is(TagKey.create(Registries.ITEM, tag));
        };
    }

    private static boolean any(@Nullable String match, Predicate<String> matches) {
        if (match == null) return true;
        for (String alt : match.split("\\|")) {
            String a = alt.trim();
            if (!a.isEmpty() && matches.test(a)) return true;
        }
        return false;
    }

    // ---- showing what changed ---------------------------------------------------------------------------------

    /**
     * Acts on what the book did: nothing on screen. Opening or ticking a step is a quill scratch and the HUD quill;
     * closing a lead is the cartographer's pen and its rewards; closing a chapter is a soft resonant chime.
     */
    static void apply(ServerPlayer player, List<LeadBook.Event> events) {
        if (events.isEmpty()) return;
        LeadBook book = book();
        LeadProgress p = of(player);
        boolean wrote = false, notesWritten = false, closed = false, chapter = false;
        int reached = -1;
        for (LeadBook.Event e : events) {
            switch (e.type()) {
                case OPENED, STEP -> wrote = true;
                case CLOSED -> {
                    closed = true;
                    Lead l = book.lead(e.lead());
                    if (l == null) break;
                    for (String flag : l.learn()) p.learn(flag);
                    notesWritten |= writeNotes(player, l.notes());
                    for (String g : l.give()) give(player, g);
                }
                case CHAPTER_CLOSED -> {
                    chapter = true;
                    Chapter ch = book.chapter(e.chapter());
                    if (ch != null) reached = Math.max(reached, ch.act() + 1);
                }
            }
        }
        player.setData(LEADS, player.getData(LEADS));
        if (chapter) {
            player.playNotifySound(SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.6f, 0.8f);
        } else if (closed) {
            player.playNotifySound(SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.PLAYERS, 0.5f, 1.1f);
        }
        if (wrote || closed || chapter) Ledger.led(player, !closed && !chapter);
        if (reached > 0) ActCard.reached(player, reached);
        if (notesWritten) Ledger.noted(player);
    }

    /** Writes hint ids into the player's Notes (as if met), returning whether any was new. */
    private static boolean writeNotes(ServerPlayer player, List<String> ids) {
        if (ids.isEmpty()) return false;
        HintsSeen seen = player.getData(ExileHints.SEEN);
        boolean any = false;
        for (String id : ids) {
            if (!seen.has(id)) {
                seen.add(id);
                any = true;
            }
        }
        if (any) player.setData(ExileHints.SEEN, seen);
        return any;
    }

    /** Gives {@code id} or {@code id*count}; dropped at the player's feet when the inventory is full. */
    private static void give(ServerPlayer player, String spec) {
        String[] parts = spec.split("\\*");
        ResourceLocation rl = ResourceLocation.tryParse(parts[0].trim());
        Item item = rl == null ? Items.AIR : BuiltInRegistries.ITEM.get(rl);
        if (item == Items.AIR) {
            ExileCore.LOGGER.warn("Lead gives unknown item {}", spec);
            return;
        }
        int count = 1;
        if (parts.length > 1) {
            try {
                count = Math.max(1, Integer.parseInt(parts[1].trim()));
            } catch (NumberFormatException ignored) {
                // keep 1
            }
        }
        ItemStack stack = new ItemStack(item, count);
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }
}
