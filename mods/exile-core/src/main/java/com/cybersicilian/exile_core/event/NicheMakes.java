package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile.rules.SkillGains;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.SmokerMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Niche skills trained by making, reading and trading (#1000): Masonry (a stonecutter result), Dyeing (a loom result, or
 * a crafted item made with a dye), Reading (a book opened for the first time: a held written or guide book,
 * {@code #exile_core:readables}, or one on a lectern), Bartering (gold handed or thrown to a piglin), Preserving (a
 * smoker's result; the drying rack credits it from {@code DryingRackTakes}) and Fermentation (a keg or barrel batch,
 * through {@code Vessels.batchDone}). Paid from
 * {@code exile/act_xp/niche.json} through {@link NicheActs#credit}.
 */
public final class NicheMakes {
    public static final ResourceLocation MASONRY = act("cut_stone"), DYE = act("dye"), READ = act("read"),
            BARTER = act("barter"), FERMENT = act("ferment"), PRESERVE = act("preserve");
    public static final TagKey<Item> READABLES = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "readables"));
    static final String READ_KEY = "read";
    static final int MAX_FIRSTS = 1024;
    static final long BARTER_GAP = 60;
    /** Smoking stations other mods add, whose result slot is vanilla's furnace slot (Let's Do Smoker). */
    static final java.util.Set<String> SMOKERS = java.util.Set.of("net.satisfy.smoker.core.world.inventory.ImprovedSmokerMenu");

    private static ResourceLocation act(String name) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name); }

    private static ResourceLocation item(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()); }

    public static boolean smoking(Player player) {
        return player.containerMenu instanceof SmokerMenu || SMOKERS.contains(player.containerMenu.getClass().getName());
    }

    /** From {@code mixin.CraftedByActMixin}: a result taken from a stonecutter (Masonry), a loom (Dyeing) or a smoker (Preserving). */
    public static void craftedBy(ItemStack made, Player player, int amount) {
        if (player.containerMenu instanceof StonecutterMenu menu) {
            // A shift-click has already emptied the slot. Price the selected recipe once per input.
            int index = menu.getSelectedRecipeIndex();
            if (player instanceof net.minecraft.server.level.ServerPlayer p && index >= 0 && index < menu.getNumRecipes()) {
                ItemStack result = menu.getRecipes().get(index).value().getResultItem(p.registryAccess());
                double yield = ExileSkills.bonus(p, "masonry.stonecutter_output");
                // Only finished shapes, never interchangeable full blocks that can be cycled for profit.
                if (yield > 0 && (result.is(net.minecraft.tags.ItemTags.STAIRS) || result.is(net.minecraft.tags.ItemTags.SLABS)
                        || result.is(net.minecraft.tags.ItemTags.WALLS))) {
                    int count = SkillGains.whole(result.getCount() * yield, p.getRandom().nextDouble());
                    if (count > 0) {
                        ItemStack extra = result.copyWithCount(Math.min(count, result.getMaxStackSize()));
                        if (!p.getInventory().add(extra)) p.drop(extra, false);
                    }
                }
            }
            mastery(player,made,MASONRY);
            NicheActs.credit(player, MASONRY, item(made), amount);
        }
        else if (player.containerMenu instanceof LoomMenu) {
            mastery(player,made,DYE);
            NicheActs.credit(player,DYE,item(made),0);
        }
        else if (smoking(player) && amount > 0) {
            if (player instanceof net.minecraft.server.level.ServerPlayer p)
                com.cybersicilian.exile_core.food.FoodStacks.preserved(p, made);
            mastery(player,made,PRESERVE);
            NicheActs.credit(player, PRESERVE, item(made), amount);
        }
    }

    private static void mastery(Player player, ItemStack result, ResourceLocation act) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer p) || result.isEmpty()) return;
        var rule = com.cybersicilian.exile_core.data.ActXpTable.of(act,item(result));
        if (rule != null) com.cybersicilian.exile_core.skills.Overachiever.made(p,result,rule.skill());
    }

    /** Dyeing: a crafting-grid result that isn't itself a dye, made with one (wool, glass, leather, beds, candles). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onCraft(PlayerEvent.ItemCraftedEvent e) {
        ItemStack made = e.getCrafting();
        if (made.isEmpty() || made.is(Tags.Items.DYES)) return;
        var grid = e.getInventory();
        for (int i = 0; i < grid.getContainerSize(); i++) {
            if (grid.getItem(i).is(Tags.Items.DYES)) {
                mastery(e.getEntity(),made,DYE);
                NicheActs.credit(e.getEntity(), DYE, item(made), 0);
                return;
            }
        }
    }

    /** Both accepted vanilla handoffs and paid bulk trades pass through here. */
    public static void bartered(Entity thrower, Piglin keeper) {
        if (!(thrower instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        com.cybersicilian.exile_core.skills.FieldPerks.bartered(p, keeper);
        if (NicheActs.rationed(p, "barter", BARTER_GAP)) NicheActs.credit(p, BARTER, null, 0);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onUseItem(PlayerInteractEvent.RightClickItem e) {
        if (e.isCanceled() || e.getLevel().isClientSide() || !e.getItemStack().is(READABLES)) return;
        read(e.getEntity(), e.getItemStack());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || e.getLevel().isClientSide()) return;
        if (e.getLevel().getBlockEntity(e.getPos()) instanceof LecternBlockEntity lectern && lectern.hasBook()) {
            read(e.getEntity(), lectern.getBook());
        }
    }

    /** Reading: pays the first time this player opens this book (a written book by its title, others by item). */
    public static void read(Player player, ItemStack book) {
        if (!NicheActs.real(player)) return;
        var written = book.get(DataComponents.WRITTEN_BOOK_CONTENT);
        String key = written != null ? "book:" + written.title().raw() + "/" + written.author() : item(book).toString();
        if (!firstTime(player, READ_KEY, key)) return;
        // In a library a first read pays twice (house/RoomUses, 2026-12-09).
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
            double scale = com.cybersicilian.exile_core.house.RoomUses.reading(sp);
            com.cybersicilian.exile_core.data.ActXpTable.award(sp, READ, item(book), 0, s -> scale);
        } else {
            NicheActs.credit(player, READ, item(book), 0);
        }
    }

    /**
     * True, and remembered, the first time {@code key} turns up in this player's {@code list} (books read, hats worn,
     * photo subjects, songs played). Each list keeps at most {@link #MAX_FIRSTS} keys; past that nothing is new.
     */
    public static boolean firstTime(Entity holder, String list, String key) {
        if (!NicheActs.real(holder)) return false;
        CompoundTag memo = NicheActs.memo(holder);
        ListTag seen = memo.getList(list, Tag.TAG_STRING);
        StringTag k = StringTag.valueOf(key);
        if (seen.size() >= MAX_FIRSTS || seen.contains(k)) return false;
        seen.add(k);
        memo.put(list, seen);
        return true;
    }
}
