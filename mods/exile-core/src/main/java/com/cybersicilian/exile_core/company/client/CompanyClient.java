package com.cybersicilian.exile_core.company.client;

import com.cybersicilian.exile.rules.company.Company;
import com.cybersicilian.exile.rules.company.Company.Kind;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.company.CompanyNet;
import com.cybersicilian.exile_core.company.CompanyRegister;
import com.cybersicilian.exile_core.company.CompanyView;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.ui.client.dusk.DuskBanner;
import com.cybersicilian.exile_core.vanity.CloakItem;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Parties and houses on the client (docs/companies.md): what the server last said of the viewer's companies, where its
 * party stands, every player's house (its banner on a plain cloak, its name on the nameplate, #1848), the reach gesture
 * (the Ledger key, sneaking, at someone), and a banner for each note.
 */
public final class CompanyClient {
    private static final long NOTE_MS = 4500, FADE_MS = 350;
    private static final int TOP = 56;

    private static volatile CompanyView view = CompanyView.NONE;
    private static volatile List<CompanyNet.Mark> marks = List.of();
    private static volatile Map<UUID, House> houses = Map.of();
    private static final Deque<CompanyNet.Note> NOTES = new ArrayDeque<>();
    private static long noteAt;

    private CompanyClient() {}

    public static void init(IEventBus modBus) {
        CompanyNet.onView = v -> view = CompanyView.read(v.data());
        CompanyNet.onMarks = m -> marks = List.copyOf(m.marks());
        CompanyNet.onHouses = h -> houses = houses(h.data());
        NeoForge.EVENT_BUS.addListener(CompanyClient::onNameTag);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            houses = Map.of();
            marks = List.of();
            view = CompanyView.NONE;
        });
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> {
            if (e.getLevel().isClientSide()) marks = List.of();
        });
        CompanyNet.onNote = n -> {
            if (NOTES.size() < 6) NOTES.add(n);
        };
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "company_note"), (g, delta) -> renderNote(g)));
    }

    /** The viewer's party and house as the server last told it. */
    public static CompanyView view() { return view; }

    /** Where the viewer's party members stand, in its dimension (the compass bar and the minimap draw them). */
    public static List<CompanyNet.Mark> marks() { return marks; }

    /**
     * The Ledger key, sneaking, with another player under the crosshair: reach out to them instead of opening the
     * book. True when it did.
     */
    public static boolean reached(Minecraft mc) {
        if (mc.player == null || !mc.player.isShiftKeyDown() || !(mc.hitResult instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof Player other) || other == mc.player) return false;
        PacketDistributor.sendToServer(new CompanyNet.Reach(other.getId()));
        mc.player.swing(InteractionHand.MAIN_HAND);
        return true;
    }

    /** Asks the server to do {@code verb} in the viewer's company of {@code kind}. */
    public static void act(Kind kind, CompanyNet.Verb verb, @Nullable UUID target, String text) {
        PacketDistributor.sendToServer(new CompanyNet.Act(kind, verb, target, text == null ? "" : text));
    }

    /** A house's banner as an item to draw. */
    public static ItemStack banner(Company.Banner b) {
        ItemStack s = new ItemStack(BannerBlock.byColor(base(b)).asItem());
        if (!b.layers().isEmpty()) s.set(DataComponents.BANNER_PATTERNS, patterns(b));
        return s;
    }

    private static DyeColor base(Company.Banner b) { return DyeColor.byName(b.base(), DyeColor.WHITE); }

    /** A house banner's patterns, as the world's registry knows them (none before a level is loaded). */
    private static BannerPatternLayers patterns(Company.Banner b) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || b.layers().isEmpty()) return BannerPatternLayers.EMPTY;
        var patterns = mc.level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
        BannerPatternLayers.Builder layers = new BannerPatternLayers.Builder();
        for (Company.Banner.Layer l : b.layers()) {
            ResourceLocation id = ResourceLocation.tryParse(l.pattern());
            if (id != null) patterns.get(ResourceKey.create(Registries.BANNER_PATTERN, id))
                    .ifPresent(h -> layers.add(h, DyeColor.byName(l.dye(), DyeColor.WHITE)));
        }
        return layers.build();
    }

    // ---- Houses on members (#1848) ---------------------------------------------------------------------------------

    /** A house as others see it on a member: its name, and its banner's colour and patterns (base null without one). */
    public record House(String name, @Nullable DyeColor base, BannerPatternLayers patterns) {}

    /** {@code p}'s house as the server last said, or null. */
    public static @Nullable House house(Player p) { return houses.get(p.getUUID()); }

    /**
     * The cloak {@code p} shows: a plain cloak (no patterns of its own) wears the house's banner, colour and patterns;
     * a cloak with a design keeps it. The wearer chooses by the cloak they put on, with no switch to find.
     */
    public static ItemStack cloak(Player p, ItemStack cloak) {
        House h = houses.get(p.getUUID());
        if (h == null || h.base() == null || !CloakItem.patterns(cloak).layers().isEmpty()) return cloak;
        ItemStack out = cloak.copy();
        out.set(DataComponents.BASE_COLOR, h.base());
        out.set(DataComponents.BANNER_PATTERNS, h.patterns());
        return out;
    }

    private static Map<UUID, House> houses(CompoundTag data) {
        Map<UUID, House> out = new HashMap<>();
        for (Tag x : data.getList("houses", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) x;
            if (!t.hasUUID("id")) continue;
            Company.Banner b = t.contains("banner") ? CompanyRegister.banner(t.getCompound("banner")) : null;
            out.put(t.getUUID("id"), new House(t.getString("name"), b == null ? null : base(b),
                    b == null ? BannerPatternLayers.EMPTY : patterns(b)));
        }
        return Map.copyOf(out);
    }

    /** The house's name after a member's on their nameplate, in gold as in the tab list. */
    private static void onNameTag(RenderNameTagEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        House h = houses.get(p.getUUID());
        if (h != null && !h.name().isEmpty()) {
            e.setContent(e.getContent().copy().append(Component.literal(" «" + h.name() + "»").withStyle(ChatFormatting.GOLD)));
        }
    }

    // ---- Notes -----------------------------------------------------------------------------------------------------

    private static void renderNote(net.minecraft.client.gui.GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        long now = System.currentTimeMillis();
        CompanyNet.Note n = NOTES.peek();
        if (n == null) return;
        if (noteAt == 0) noteAt = now;
        long age = now - noteAt;
        if (age > NOTE_MS) {
            NOTES.poll();
            noteAt = 0;
            return;
        }
        float out = Mth.clamp((NOTE_MS - age) / (float) FADE_MS, 0f, 1f);
        Object[] names = n.names().toArray();
        String key = "exile_core.company.note." + n.key();
        DuskBanner.Banner b = new DuskBanner.Banner((gg, cx, cy, a) -> {
            DuskArt.diamond(gg, cx, cy, 9, DuskArt.argb(Dusk.EDGE, a));
            DuskArt.diamond(gg, cx, cy, 7, DuskArt.argb(0x6FB0E8, a));
        }, Component.translatable(key, names), List.of(DuskBanner.Line.plain(Component.translatable(key + ".line", names))), false);
        DuskBanner.draw(g, mc.font, b, g.guiWidth() / 2, DuskBanner.below(Math.max(TOP, g.guiHeight() / 5)), age, age, out);
    }
}
