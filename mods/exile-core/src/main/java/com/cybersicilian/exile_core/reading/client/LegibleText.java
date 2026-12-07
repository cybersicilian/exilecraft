package com.cybersicilian.exile_core.reading.client;

import com.cybersicilian.exile.rules.sense.Legibility;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.reading.Reading;
import com.cybersicilian.exile_core.reading.ReadingPerks;
import com.cybersicilian.exile_core.skills.FightSync;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.phys.Vec3;

/**
 * Writes signs and books as the local player reads them ({@link Legibility}, docs/reading.md). Only writing that stands
 * in the world passes through here: a sign's face ({@code mixin/reading/SignLegibleMixin}) and a book opened from an
 * item or a lectern ({@code mixin/reading/BookLegibleMixin}). Menus, tooltips, the Ledger and spoken lines don't.
 * Creative and spectator read everything.
 */
public final class LegibleText {
    /** Steps a sign's clarity is rounded down to, so it is rewritten only when it reads noticeably differently. */
    static final int STEPS = 20;

    /** A sign side as last written: at which step, filtered or not, and its lines. Render thread only. */
    private record Written(int step, boolean filtered, FormattedCharSequence[] lines) {}

    /** Keyed by the side's text, which a sign replaces whenever its words or colour change. */
    private static final Map<SignText, Written> SIGNS = new WeakHashMap<>();

    private LegibleText() {}

    /** Whether the local player reads everything as written (creative, spectator, or no player). */
    private static boolean readsAll(LocalPlayer p) { return p == null || p.isCreative() || p.isSpectator(); }

    /**
     * A sign side's four lines as read from where the camera stands: {@code whole} (vanilla's own lines) when every word
     * reads, else its lines misread at the sign's clarity, split by {@code split} as vanilla would.
     */
    public static FormattedCharSequence[] sign(SignText text, boolean filtered, Function<Component, FormattedCharSequence> split,
                                               BlockPos pos, int packedLight, Supplier<FormattedCharSequence[]> whole) {
        Minecraft mc = Minecraft.getInstance();
        if (readsAll(mc.player) || mc.level == null) return whole.get();
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        int light = Math.max(LightTexture.block(packedLight), LightTexture.sky(packedLight) - mc.level.getSkyDarken());
        double distance = eye.distanceTo(Vec3.atCenterOf(pos));
        if (mc.player.isShiftKeyDown() && FightSync.clientHas(ReadingPerks.SQUINT)) distance /= 2;   // Squint
        int reading = Math.max(Reading.level(), ReadingPerks.lentLevel(pos));   // Read Aloud: a reader nearby lends theirs
        double clarity = Legibility.sign(reading, distance, light, text.hasGlowingText());
        int step = (int) Math.floor(clarity * STEPS);
        if (step >= STEPS) return whole.get();
        Written w = SIGNS.get(text);
        if (w != null && w.step == step && w.filtered == filtered) return w.lines;
        Component[] messages = text.getMessages(filtered);
        FormattedCharSequence[] lines = new FormattedCharSequence[messages.length];
        for (int i = 0; i < messages.length; i++) lines[i] = split.apply(read(messages[i], (double) step / STEPS));
        SIGNS.put(text, new Written(step, filtered, lines));
        return lines;
    }

    /** A book's pages as the local player reads them, in the light where they stand. {@code access} itself when whole. */
    public static BookViewScreen.BookAccess book(BookViewScreen.BookAccess access, ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (readsAll(p) || mc.level == null || ReadingPerks.fineHand(stack)) return access;   // Fine Hand: reads whole
        WrittenBookContent written = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        int generation = written != null ? written.generation() : Legibility.DRAFT;
        boolean own = written != null && (written.author().equals(Characters.name(p)) || written.author().equals(p.getGameProfile().getName()));
        int light = mc.level.getMaxLocalRawBrightness(BlockPos.containing(p.getEyePosition()));
        double clarity = Legibility.book(Math.max(Reading.level(), ReadingPerks.lentLevel(null)), light, generation, own);
        if (clarity >= 1) return access;
        List<Component> pages = new ArrayList<>(access.pages().size());
        for (Component page : access.pages()) pages.add(read(page, clarity));
        return new BookViewScreen.BookAccess(pages);
    }

    /** {@code line} with every styled run misread at {@code clarity}, its styles kept. */
    static Component read(Component line, double clarity) {
        MutableComponent out = Component.empty();
        line.visit((style, s) -> {
            out.append(Component.literal(Legibility.read(s, clarity)).withStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }
}
