package com.cybersicilian.exile_core.company.client;

import com.cybersicilian.exile.rules.company.Company;
import com.cybersicilian.exile.rules.company.Company.Kind;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.company.CompanyNet;
import com.cybersicilian.exile_core.company.CompanyView;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.cybersicilian.exile_core.ui.client.dusk.DuskBanner;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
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
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Parties and houses on the client (docs/companies.md): what the server last said of the viewer's companies, where its
 * party stands, the reach gesture (the Ledger key, sneaking, at someone), and a banner for each note.
 */
public final class CompanyClient {
    private static final long NOTE_MS = 4500, FADE_MS = 350;
    private static final int TOP = 56;

    private static volatile CompanyView view = CompanyView.NONE;
    private static volatile List<CompanyNet.Mark> marks = List.of();
    private static final Deque<CompanyNet.Note> NOTES = new ArrayDeque<>();
    private static long noteAt;

    private CompanyClient() {}

    public static void init(IEventBus modBus) {
        CompanyNet.onView = v -> view = CompanyView.read(v.data());
        CompanyNet.onMarks = m -> marks = List.copyOf(m.marks());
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
        ItemStack s = new ItemStack(BannerBlock.byColor(DyeColor.byName(b.base(), DyeColor.WHITE)).asItem());
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || b.layers().isEmpty()) return s;
        var patterns = mc.level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
        BannerPatternLayers.Builder layers = new BannerPatternLayers.Builder();
        for (Company.Banner.Layer l : b.layers()) {
            ResourceLocation id = ResourceLocation.tryParse(l.pattern());
            if (id != null) patterns.get(ResourceKey.create(Registries.BANNER_PATTERN, id))
                    .ifPresent(h -> layers.add(h, DyeColor.byName(l.dye(), DyeColor.WHITE)));
        }
        s.set(DataComponents.BANNER_PATTERNS, layers.build());
        return s;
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
