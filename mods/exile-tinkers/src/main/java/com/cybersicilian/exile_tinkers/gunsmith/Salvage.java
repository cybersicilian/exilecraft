package com.cybersicilian.exile_tinkers.gunsmith;

import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.cybersicilian.exile_tinkers.forge.Craft;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.Forged;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Salvaged gun parts, the pack's gun loot (docs/gun-forms.md): whole guns never drop, parts do. Loot function
 * {@code exile_tinkers:salvage} turns its entry into a random gun part (barrel, lock or stock) of one of
 * {@code materials}, made to a random form of that part, at a random grade; with {@code relic} true it is instead a
 * relic part of the killed boss ({@link GunForms.Spec#relicFrom}), or nothing if that boss has none. Added to mob
 * loot by {@code mantle:add_entry} loot modifiers.
 */
public final class Salvage extends LootItemConditionalFunction {
    private static final DeferredRegister<LootItemFunctionType<?>> FUNCTIONS =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, ExileTinkers.MODID);
    public static final MapCodec<Salvage> CODEC = RecordCodecBuilder.mapCodec(i -> commonFields(i).and(i.group(
            Codec.STRING.listOf().fieldOf("materials").forGetter(s -> s.materials),
            Codec.BOOL.optionalFieldOf("relic", false).forGetter(s -> s.relic)
    )).apply(i, Salvage::new));
    public static final Supplier<LootItemFunctionType<Salvage>> TYPE =
            FUNCTIONS.register("salvage", () -> new LootItemFunctionType<>(CODEC));

    /** Weights of Rough to Masterwork for made parts; relics are Superior or better. */
    private static final int[] GRADE_WEIGHTS = {30, 40, 20, 9, 1};

    private final List<String> materials;
    private final boolean relic;

    private Salvage(List<LootItemCondition> conditions, List<String> materials, boolean relic) {
        super(conditions);
        this.materials = List.copyOf(materials);
        this.relic = relic;
    }

    static void register(IEventBus modBus) {
        FUNCTIONS.register(modBus);
    }

    @Override
    public LootItemFunctionType<Salvage> getType() {
        return TYPE.get();
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext ctx) {
        RandomSource random = ctx.getRandom();
        Optional<EntityType<?>> boss = Optional.empty();
        if (relic) {
            Entity killed = ctx.getParamOrNull(LootContextParams.THIS_ENTITY);
            if (killed == null) {
                return ItemStack.EMPTY;
            }
            boss = Optional.of(killed.getType());
        }
        List<GunForms.Spec> forms = new ArrayList<>();
        for (GunForms.Part part : GunForms.Part.values()) {
            forms.addAll(GunForms.salvage(part, boss));
        }
        if (forms.isEmpty()) {
            return relic ? ItemStack.EMPTY : stack;
        }
        GunForms.Spec form = forms.get(random.nextInt(forms.size()));
        List<String> fit = materials.stream().filter(m -> TinkersParts.canMake(form.part().item(), m)).toList();
        if (fit.isEmpty()) {
            return relic ? ItemStack.EMPTY : stack;
        }
        String material = fit.get(random.nextInt(fit.size()));
        ItemStack part = TinkersParts.part(form.part().item(), material);
        if (part.isEmpty()) {
            return stack;
        }
        ForgeQuality grade = relic ? (random.nextInt(4) == 0 ? ForgeQuality.MASTERWORK : ForgeQuality.SUPERIOR)
                : grade(random);
        Craft craft = form.part() == GunForms.Part.STOCK ? Craft.CARVED : Craft.FORGED;
        part.set(Forge.FORGED.get(), Forged.byHand(grade, "", ResourceLocation.parse(material.split("#")[0]), craft));
        part.set(Gunsmith.GUN_FORM.get(), form.id());
        return part;
    }

    private static ForgeQuality grade(RandomSource random) {
        int total = 0;
        for (int w : GRADE_WEIGHTS) {
            total += w;
        }
        int roll = random.nextInt(total);
        for (int i = 0; i < GRADE_WEIGHTS.length; i++) {
            roll -= GRADE_WEIGHTS[i];
            if (roll < 0) {
                return ForgeQuality.values()[i];
            }
        }
        return ForgeQuality.PLAIN;
    }
}
