package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity;
import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook.Look;
import com.cybersicilian.exile_core.recipes.Thing;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** The Ledger's recipe pages, opened from anywhere over whatever screen is open, and back to it when the Ledger closes. */
public final class LedgerRecipes {
    private LedgerRecipes() {}

    /** What makes a thing, or what it makes. */
    public static void show(Thing t, Look look) { ledger().recipes(t, look); }

    /** Every recipe of some kinds. */
    public static void show(List<PageKind> kinds) { if (!kinds.isEmpty()) ledger().recipes(kinds); }

    /** Some recipes of a kind. */
    public static void show(PageKind kind, List<Leaf> leaves) { if (!leaves.isEmpty()) ledger().recipes(kind, leaves); }

    /** A click that opens what makes a stack a page draws, so a thing shown is one click from its recipe (#2554); null for an empty stack. */
    @Nullable
    public static Runnable making(ItemStack stack) { return stack.isEmpty() ? null : () -> show(ItemThing.of(stack).times(1), Look.MAKING); }

    /** The tip line under such a thing that says what the click does. */
    public static Component makingTip() { return Component.translatable("exile_core.ledger.click_making").withStyle(ChatFormatting.GRAY); }

    public static void catalogue() { ledger().turnTo(LedgerScreen.Spread.CATALOGUE, null); }

    public static void plan() { ledger().turnTo(LedgerScreen.Spread.PLAN, null); }

    /** What the Catalogue is searched for. */
    public static String search() { return CataloguePage.search().typed(); }

    public static void search(String words) { CataloguePage.search().find(words); }

    /** Whether the recipe pages are open. */
    public static boolean open() { return Minecraft.getInstance().screen instanceof LedgerScreen s && s.things() != null; }

    /** The thing under the mouse on them, or null. */
    @Nullable
    public static Thing under() { return Minecraft.getInstance().screen instanceof LedgerScreen s ? s.thingUnder() : null; }

    /** The screen the Ledger was opened over, or null. */
    @Nullable
    public static Screen parent() { return Minecraft.getInstance().screen instanceof LedgerScreen s ? s.parent() : null; }

    /** Only the world Ledger follows a grid under the crosshair. Inventory pages follow hand autofill. */
    @Nullable
    public static CraftingStumpBlockEntity targetGrid() {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof LedgerScreen book) || book.parent() != null || mc.level == null
                || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        return mc.level.getBlockEntity(hit.getBlockPos()) instanceof CraftingStumpBlockEntity bench
                && bench.kind().general() && !bench.kind().tray() ? bench : null;
    }

    private static LedgerScreen ledger() {
        Screen now = Minecraft.getInstance().screen;
        return now instanceof LedgerScreen s ? s : LedgerClient.over(now);
    }
}
