package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.OddJobsWaveSixPerks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/** A finish carries the other variety by item id. The pack, never the item tag, supplies the effects. */
public final class CellarDrink {
    private CellarDrink() {}
    private static final String DAY="exile_ferment_bottled_day", MAKER="exile_cellar_maker",
            LABEL="exile_cellar_name", MIX="exile_ferment_blended", SEALED="exile_cellar_blend";

    private static String family(ItemStack s) {
        if (s.isEmpty()) return "";
        return switch (BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace()) {
            case "vinery" -> wine(s.getItem()).isEmpty() ? "" : "wine";
            case "brewinandchewin" -> s.is(NicheActs.ALCOHOL) ? "keg" : "";
            default -> "";
        };
    }

    /** The optional Vinery adapter reads its live configured effect, just as DrinkBlockItem does. */
    private static List<MobEffectInstance> wine(Item item) {
        try {
            var spec=Class.forName("net.satisfy.vinery.core.wine.WineEffects").getMethod("get",Item.class).invoke(null,item);
            if (spec==null) return List.of();
            var type=spec.getClass();
            if (!(type.getMethod("effect").invoke(spec) instanceof Holder<?> h) || !(h.value() instanceof MobEffect effect)) return List.of();
            int ticks=(int) type.getMethod("duration").invoke(spec);
            int amp=(int) type.getMethod("amplifier").invoke(spec);
            return List.of(new MobEffectInstance(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect),ticks,amp));
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return List.of();
        }
    }

    private static List<MobEffectInstance> effects(ItemStack s) {
        if (family(s).equals("wine")) return wine(s.getItem());
        var food=new ItemStack(s.getItem()).get(DataComponents.FOOD);
        return food==null ? List.of() : food.effects().stream().map(e -> e.effect()).toList();
    }

    private static boolean useful(MobEffectInstance e) {
        return e.getDuration()>0 && e.getEffect().value().isBeneficial() && !e.getEffect().value().isInstantenous();
    }

    private static boolean safe(ItemStack s) {
        return !s.has(com.cybersicilian.exile_core.food.ExileFood.TOXINS.get())
                && !com.cybersicilian.exile_core.shop.ShopPrice.marked(s);
    }

    public static boolean canBlend(ItemStack a,ItemStack b) {
        if (a.isEmpty() || b.isEmpty() || a.is(b.getItem()) || !safe(a) || !safe(b)
                || OddJobsWaveSixPerks.isBlended(a) || OddJobsWaveSixPerks.isBlended(b)) return false;
        String kind=family(a);
        if (kind.isEmpty() || !kind.equals(family(b))) return false;
        var first=effects(a).stream().filter(CellarDrink::useful).map(MobEffectInstance::getEffect).toList();
        return !first.isEmpty() && effects(b).stream().anyMatch(e -> useful(e) && !first.contains(e.getEffect()));
    }

    public static ItemStack blend(ItemStack a,ItemStack b) {
        if (!canBlend(a,b)) return ItemStack.EMPTY;
        var bottle=a.copyWithCount(1);
        OddJobsWaveSixPerks.markBlended(bottle,BuiltInRegistries.ITEM.getKey(b.getItem()).toString());
        CustomData.update(DataComponents.CUSTOM_DATA,bottle,t -> {
            t.putBoolean(SEALED,true);
            t.remove(MAKER);
            t.remove(LABEL);
            t.remove(DAY);
        });
        return bottle;
    }

    /** Called only on withdrawal from the bottom (finished goods), never on holding a bottle at a barrel. */
    public static void bottled(ServerPlayer p,BlockPos at,ItemStack stack) {
        boolean age=ExileSkills.has(p,OddJobsWaveSixPerks.BOTTLE_CONDITIONING);
        boolean label=ExileSkills.has(p,OddJobsWaveSixPerks.HOUSE_STYLE);
        if ((!age && !label) || !NicheActs.real(p) || !FermentCare.vessel(p.serverLevel(),at) || family(stack).isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA,stack,d -> {
            if (age && !d.contains(DAY)) d.putLong(DAY,FoodStacks.today(p.level()));
            if (label && !d.hasUUID(MAKER)) {
                d.putUUID(MAKER,Characters.id(p));
                d.putString(LABEL,Characters.name(p));
            }
        });
    }

    public static boolean own(ServerPlayer p,ItemStack s) {
        if (s.isEmpty() || !safe(s) || family(s).isEmpty()) return false;
        var d=s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        return d.hasUUID(MAKER) && Characters.is(p,d.getUUID(MAKER)) && !d.getString(LABEL).isBlank();
    }

    static int matured(long bottled,long today,int duration) {
        if (duration<=0 || today<=bottled || bottled<0) return duration;
        long days=Math.min(7,today-bottled);
        return (int)Math.min(Integer.MAX_VALUE,duration+(long)duration*days/10);
    }

    public static void drink(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        var stack=e.getItem();
        if (!stack.has(DataComponents.CUSTOM_DATA)) return;
        var tag=stack.get(DataComponents.CUSTOM_DATA).copyTag();
        if ((!tag.getBoolean(SEALED) && !tag.contains(DAY)) || family(stack).isEmpty()) return;
        if (tag.getBoolean(SEALED)) {
            ResourceLocation id=ResourceLocation.tryParse(tag.getString(MIX));
            if (id==null) return;
            var second=BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
            if (!canBlend(new ItemStack(stack.getItem()),second)) return;
            for (var effect:effects(second)) if (useful(effect)) p.addEffect(new MobEffectInstance(effect));
        }
        if (!tag.contains(DAY)) return;
        long today=FoodStacks.today(p.level());
        for (var base:effects(stack)) {
            if (!useful(base)) continue;
            var live=p.getEffect(base.getEffect());
            if (live==null || live.getAmplifier()!=base.getAmplifier()) continue;
            int ticks=matured(tag.getLong(DAY),today,base.getDuration());
            if (ticks>live.getDuration()) p.addEffect(new MobEffectInstance(base.getEffect(),ticks,base.getAmplifier()));
        }
    }
}
