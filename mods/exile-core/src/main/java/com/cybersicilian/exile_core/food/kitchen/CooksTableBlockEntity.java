package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile.rules.Kitchen;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.Cooking;
import com.cybersicilian.exile_core.food.ExileFood;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The Cook's Table's state: the dish shown, and the dish cooking (food tab: What a complex dish asks of the kitchen).
 * A dish needs its appliance kinds in the kitchen and a grid ring the cook's base Cooking level reaches; missing
 * pieces mean fewer dishes, and fewer kinds mean slower cooking. Cooking takes the ingredients from the cook's
 * inventory and the kitchen's cupboards, spends calories, and when done pops the dish out on top, stamped with the
 * cook's grade, and trains Cooking.
 */
public final class CooksTableBlockEntity extends BlockEntity implements KeepsState {
    @Nullable private ResourceLocation shown;
    @Nullable private ResourceLocation cooking;
    private int ticksLeft;
    private int grade;
    private int cookLevel;
    @Nullable private UUID cook;

    public CooksTableBlockEntity(BlockPos pos, BlockState state) { super(ExileFood.COOKS_TABLE_BE.get(), pos, state); }

    // ---- Interaction ---------------------------------------------------------------------------------------

    /** Steps to the next dish this kitchen can make, and shows it on the action bar. */
    void browse(ServerPlayer player) {
        if (busy(player)) return;
        Kitchen.Layout kitchen = KitchenScanner.scan(level, worldPosition);
        List<KitchenRecipes.Recipe> options = makeable(kitchen, Cooking.baseLevel(player));
        if (options.isEmpty()) {
            player.displayClientMessage(Component.translatable("exile_core.food.kitchen.nothing", kinds(kitchen)), true);
            return;
        }
        int at = -1;
        for (int i = 0; i < options.size(); i++) if (options.get(i).id().equals(shown)) at = i;
        KitchenRecipes.Recipe next = options.get((at + 1) % options.size());
        shown = next.id();
        setChanged();
        List<IItemHandler> sources = KitchenScanner.sources(level, kitchen, player);
        boolean ready = take(next, sources, true, rem -> {});
        double seconds = Kitchen.cookSeconds(next.seconds(), kitchen, ExileFood.CFG);
        player.displayClientMessage(Component.translatable(ready ? "exile_core.food.kitchen.option_ready" : "exile_core.food.kitchen.option",
                next.result().getHoverName(), ingredients(next), String.format("%.0f", seconds),
                (at + 1) % options.size() + 1, options.size()), true);
    }

    /** Cooks the dish shown. */
    void cook(ServerPlayer player) {
        if (busy(player)) return;
        KitchenRecipes.Recipe r = shown == null ? null : KitchenRecipes.INSTANCE.get(shown);
        if (r == null) {
            browse(player);
            return;
        }
        Kitchen.Layout kitchen = KitchenScanner.scan(level, worldPosition);
        Kitchen.Verdict v = Kitchen.check(kitchen, r.needs(), r.ring(), Cooking.baseLevel(player));
        if (v == Kitchen.Verdict.MISSING_APPLIANCE) {
            player.displayClientMessage(Component.translatable("exile_core.food.kitchen.missing",
                    String.join(", ", Kitchen.missing(kitchen, r.needs()))), true);
            return;
        }
        if (v == Kitchen.Verdict.RING_TOO_SMALL) {
            player.displayClientMessage(Component.translatable("exile_core.food.kitchen.ring", r.ring()), true);
            return;
        }
        List<IItemHandler> sources = KitchenScanner.sources(level, kitchen, player);
        if (!take(r, sources, true, rem -> {})) {
            player.displayClientMessage(Component.translatable("exile_core.food.kitchen.short", ingredients(r)), true);
            return;
        }
        if (!ExileXp.of(player).calories().trySpend(r.calories())) {
            player.displayClientMessage(Component.translatable("exile_core.food.kitchen.hungry"), true);
            return;
        }
        take(r, sources, false, rem -> player.getInventory().placeItemBackInInventory(rem));
        cooking = r.id();
        ticksLeft = (int) Math.ceil(Kitchen.cookSeconds(r.seconds(), kitchen, ExileFood.CFG) * 20);
        grade = Cooking.rollGrade(player);
        cookLevel = Cooking.baseLevel(player);
        cook = player.getUUID();
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.6f, 1.0f);
        player.displayClientMessage(Component.translatable("exile_core.food.kitchen.started", r.result().getHoverName(),
                ticksLeft / 20), true);
    }

    private boolean busy(ServerPlayer player) {
        if (cooking == null) return false;
        KitchenRecipes.Recipe r = KitchenRecipes.INSTANCE.get(cooking);
        Component name = r == null ? Component.literal(cooking.toString()) : r.result().getHoverName();
        player.displayClientMessage(Component.translatable("exile_core.food.kitchen.cooking", name, Math.max(1, ticksLeft / 20)), true);
        return true;
    }

    // ---- Ticking -------------------------------------------------------------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState state, CooksTableBlockEntity be) {
        if (be.cooking == null) return;
        if (be.ticksLeft % 20 == 0 && level instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 2, 0.2, 0.05, 0.2, 0.01);
        }
        if (--be.ticksLeft > 0) return;
        KitchenRecipes.Recipe r = KitchenRecipes.INSTANCE.get(be.cooking);
        if (r != null) {
            ServerPlayer cook = be.cook == null || level.getServer() == null ? null : level.getServer().getPlayerList().getPlayer(be.cook);
            ItemStack dish = r.result();
            if (cook != null) {
                Cooking.dishCooked(cook, dish, level, r.xp(), be.grade, be.cookLevel);
                cook.displayClientMessage(Component.translatable("exile_core.food.kitchen.done", dish.getHoverName()), true);
            } else {
                Cooking.dishCooked(null, dish, level, null);   // the cook left: the dish still comes out, no XP
            }
            Block.popResourceFromFace(level, pos, Direction.UP, dish);
            level.playSound(null, pos, SoundEvents.PLAYER_BURP, SoundSource.BLOCKS, 0.5f, 1.2f);
        }
        be.cooking = null;
        be.cook = null;
        be.ticksLeft = 0;
        be.setChanged();
    }

    // ---- Recipes and ingredients ---------------------------------------------------------------------------

    static List<KitchenRecipes.Recipe> makeable(Kitchen.Layout kitchen, int baseCookingLevel) {
        List<KitchenRecipes.Recipe> out = new ArrayList<>();
        for (KitchenRecipes.Recipe r : KitchenRecipes.INSTANCE.all()) {
            if (Kitchen.check(kitchen, r.needs(), r.ring(), baseCookingLevel) == Kitchen.Verdict.OK) out.add(r);
        }
        return out;
    }

    /**
     * Takes a recipe's ingredients from the sources, in order; with {@code simulate}, only checks they are all
     * there, counting each slot once across ingredients. Containers left behind (a milk bucket's bucket, a honey
     * bottle's bottle) go to {@code remainders}.
     */
    static boolean take(KitchenRecipes.Recipe r, List<IItemHandler> sources, boolean simulate, Consumer<ItemStack> remainders) {
        List<int[]> used = new ArrayList<>();   // {source, slot, count} already promised to an earlier ingredient
        for (KitchenRecipes.Ingredient ing : r.ingredients()) {
            int need = ing.count();
            for (int h = 0; h < sources.size() && need > 0; h++) {
                IItemHandler handler = sources.get(h);
                for (int slot = 0; slot < handler.getSlots() && need > 0; slot++) {
                    ItemStack s = handler.getStackInSlot(slot);
                    if (s.isEmpty() || !ing.test().test(s)) continue;
                    int promised = 0;
                    for (int[] u : used) if (u[0] == h && u[1] == slot) promised += u[2];
                    int n = Math.min(need, s.getCount() - promised);
                    if (n <= 0) continue;
                    if (simulate) used.add(new int[] {h, slot, n});
                    else {
                        ItemStack got = handler.extractItem(slot, n, false);
                        if (got.hasCraftingRemainingItem()) {
                            ItemStack rem = got.getCraftingRemainingItem();
                            for (int k = 0; k < got.getCount(); k++) remainders.accept(rem.copy());
                        }
                    }
                    need -= n;
                }
            }
            if (need > 0) return false;
        }
        return true;
    }

    static Component ingredients(KitchenRecipes.Recipe r) {
        MutableComponent c = Component.empty();
        for (int i = 0; i < r.ingredients().size(); i++) {
            KitchenRecipes.Ingredient ing = r.ingredients().get(i);
            if (i > 0) c.append(", ");
            c.append(ing.count() + "x ");
            c.append(ing.label().startsWith("#") ? Component.literal(ing.label()) : Component.translatable(ing.label()));
        }
        return c;
    }

    static Component kinds(Kitchen.Layout kitchen) {
        if (kitchen.kinds().isEmpty()) return Component.translatable("exile_core.food.kitchen.bare").withStyle(ChatFormatting.GRAY);
        return Component.literal(String.join(", ", new java.util.TreeSet<>(kitchen.kinds())));
    }

    // ---- Saving --------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        if (shown != null) tag.putString("shown", shown.toString());
        if (cooking != null) {
            tag.putString("cooking", cooking.toString());
            tag.putInt("ticks", ticksLeft);
            tag.putInt("grade", grade);
            tag.putInt("cookLevel", cookLevel);
            if (cook != null) tag.putUUID("cook", cook);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        shown = tag.contains("shown") ? ResourceLocation.tryParse(tag.getString("shown")) : null;
        cooking = tag.contains("cooking") ? ResourceLocation.tryParse(tag.getString("cooking")) : null;
        ticksLeft = tag.getInt("ticks");
        grade = tag.getInt("grade");
        cookLevel = tag.getInt("cookLevel");
        cook = tag.hasUUID("cook") ? tag.getUUID("cook") : null;
    }
}
