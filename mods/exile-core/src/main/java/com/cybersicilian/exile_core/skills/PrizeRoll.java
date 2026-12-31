package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.data.SkillXpTable;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.shop.ShopValues;
import com.cybersicilian.exile.rules.crime.FenceRules;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntry;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.BinomialDistributionGenerator;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;

/** One real draw per roll. Leave pool predicates, entry conditions, stack splitting and global modifiers in place. */
public final class PrizeRoll {
    private PrizeRoll() {}
    private record Draw(ServerPlayer player,LootContext context) {}
    private static final ThreadLocal<Draw> CURRENT=new ThreadLocal<>();

    public static <T> T draw(ServerPlayer p,LootContext context,Supplier<T> run) {
        var previous=CURRENT.get();
        CURRENT.set(new Draw(p,context));
        try { return run.get(); }
        finally {
            if (previous==null) CURRENT.remove();
            else CURRENT.set(previous);
        }
    }

    public static boolean active(LootContext context) {
        var draw=CURRENT.get();
        return draw!=null && draw.context==context;
    }

    /** Run before stack splitting, once per top-level table, including fishing hooks owned by players. */
    public static boolean reward(LootTable table,LootContext context,Consumer<ItemStack> out) {
        var id=table.getLootTableId();
        if (id==null || CURRENT.get()!=null) return false;
        var path=id.getPath();
        boolean chest=path.startsWith("chests/");
        boolean catchFish=path.equals("gameplay/fishing") || path.startsWith("gameplay/fishing/");
        if (!chest && !catchFish) {
            var crop=context.getParamOrNull(LootContextParams.BLOCK_STATE);
            if (crop==null || !(crop.getBlock() instanceof CropBlock) || !SkillXpTable.fullyGrown(crop)) return false;
        }
        var who=context.getParamOrNull(LootContextParams.THIS_ENTITY);
        if (catchFish && who instanceof FishingHook hook) who=hook.getOwner();
        if (!(who instanceof ServerPlayer p) || !NicheActs.real(p)) return false;
        boolean jackpot=chest && ExileSkills.has(p,ChestFinds.JACKPOT) && ChestFinds.available(p);
        if (!jackpot && !StarWishes.available(p)) return false;
        var drops=new ArrayList<ItemStack>();
        draw(p,context,()->{
            table.getRandomItemsRaw(context,stack->{ if (!stack.isEmpty()) drops.add(stack); });
            return null;
        });
        if (!drops.isEmpty()) {
            if (jackpot) ChestFinds.claim(p);
            else StarWishes.spend(PerkAction.state(p));
            drops.forEach(out);
        }
        return true;
    }

    /** Maximize bounded quantities only. Conditional and custom providers retain their own rules. */
    public static int count(NumberProvider n,LootContext context) {
        if (n instanceof UniformGenerator range) return count(range.max(),context);
        if (n instanceof BinomialDistributionGenerator binomial)
            return binomial.p().getFloat(context)>0 ? count(binomial.n(),context) : 0;
        return n.getInt(context);
    }

    /** Evaluate every positive-weight, eligible entry once and deliver just the winning bundle. */
    public static void choose(List<LootPoolEntryContainer> entries,LootContext context,Consumer<ItemStack> out) {
        var player=CURRENT.get().player;
        var choices=new ArrayList<LootPoolEntry>();
        for (var e:entries) e.expand(context,choice->{ if (choice.getWeight(context.getLuck())>0) choices.add(choice); });
        List<ItemStack> winner=List.of();
        long best=0;
        int count=0;
        for (var choice:choices) {
            var bundle=new ArrayList<ItemStack>();
            choice.createItemStack(stack->{ if (!stack.isEmpty()) bundle.add(stack); },context);
            long value=0;
            int size=0;
            for (var stack:bundle) {
                size+=stack.getCount();
                long price=ShopValues.appraise(player,stack);
                value+=price>0 ? price : stack.getCount()*FenceRules.unlisted(stack.getRarity().ordinal());
            }
            if (better(value,size,best,count)) {
                winner=bundle;
                best=value;
                count=size;
            }
        }
        winner.forEach(out);
    }

    static boolean better(long value,int size,long best,int count) {
        return value>best || value==best && size>count;
    }
}
