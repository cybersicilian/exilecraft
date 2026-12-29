package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile.rules.body.Herbalism.Herb;
import com.cybersicilian.exile.rules.body.Herbalism.Preparation;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.alchemy.BrewItem;
import com.cybersicilian.exile_core.bestiary.Specimens;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlock;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.EnumMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/** Shift-use at a work surface. Leave unrelated interactions (including lighting and stoking) alone. */
final class HerbalMedicine {
    private static final EnumMap<Preparation, DeferredItem<RemedyItem>> FORMS = new EnumMap<>(Preparation.class);

    static void init() {
        for (Preparation f : Preparation.values()) {
            FORMS.put(f, BodyInit.ITEMS.registerItem("herbal_" + f.id(), p -> new RemedyItem(p, f),
                    new Item.Properties().stacksTo(16)));
        }
        NeoForge.EVENT_BUS.register(new HerbalMedicine());
        HerbalCare.init();
    }

    static Item[] items() { return FORMS.values().stream().map(DeferredItem::get).toArray(Item[]::new); }

    static void creative(BuildCreativeModeTabContentsEvent e) {
        for (Herb h : Herb.values()) {
            e.accept(stack(h, h.form));
            if (h.form != Preparation.FRESH) e.accept(stack(h, Preparation.DRIED));
        }
    }

    static ItemStack stack(Herb h, Preparation f) {
        ItemStack result = new ItemStack(FORMS.get(f).get());
        CustomData.update(DataComponents.CUSTOM_DATA, result, tag -> tag.putString("herb", h.id));
        return result;
    }

    @SubscribeEvent
    public void identify(ItemTooltipEvent e) {
        Herb herb = HerbalPlants.raw(e.getItemStack());
        if (herb != null) RemedyItem.recipe(e.getToolTip(), herb, false);
    }

    private static boolean tonic(ItemStack base) {
        if (!base.is(AlchemyRegistry.DRAUGHT.get())) return false;
        var brew = BrewItem.brew(base);
        return brew != null && !brew.sludge() && !brew.masterwork() && brew.finishes().isEmpty()
                && brew.effects().size() == 1 && brew.effects().getFirst().id().equals("fever_tonic");
    }

    static Preparation recipe(BlockState block, Herb h, boolean dried, ItemStack base) {
        if (block.getBlock() instanceof CraftingStumpBlock && CraftingStumpBlock.kind(block) == StationKind.STUMP) {
            if (!dried && h.form == Preparation.FRESH && base.isEmpty()) return h.form;
            if (h.form == Preparation.POULTICE && base.is(BodyInit.BANDAGE.get())) return h.form;
        } else if (CampfireBlock.isLitCampfire(block)) {
            if (!dried && h.form != Preparation.FRESH && base.isEmpty()) return Preparation.DRIED;
            if (h.form == Preparation.TEA && base.is(Items.POTION)
                    && base.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.WATER)) return h.form;
            if (h.form == Preparation.SALVE && base.is(Items.HONEYCOMB)) return h.form;
        } else if (dried && block.is(AlchemyRegistry.BENCH.get())) {
            if (h.form == Preparation.TINCTURE && base.is(Items.HONEY_BOTTLE)) return h.form;
            if (h.form == Preparation.DRAUGHT && tonic(base)) return h.form;
        }
        return null;
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
    public void prepare(PlayerInteractEvent.RightClickBlock e) {
        var p = e.getEntity();
        if (e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || p.isSpectator()) return;
        ItemStack main = p.getMainHandItem(), base = p.getOffhandItem();
        boolean dried = main.getItem() instanceof RemedyItem r && r.form == Preparation.DRIED;
        Herb h = dried ? RemedyItem.herb(main) : HerbalPlants.raw(main);
        if (h == null) return;
        Preparation f = recipe(e.getLevel().getBlockState(e.getPos()), h, dried, base);
        if (f == null) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide()));
        if (!(p instanceof ServerPlayer server)) return;
        if (FoodStacks.stage(main, FoodStacks.today(p.level())) == Spoilage.Stage.ROTTEN) {
            p.displayClientMessage(Component.translatable("exile_core.medicine.rot"), true);
            return;
        }
        if (h.hazardous() && f.concentrated() && ExileSkills.level(server, Skill.ALCHEMY) < 10) {
            p.displayClientMessage(Component.translatable("exile_core.medicine.specialist"), true);
            return;
        }
        ItemStack result = stack(h, f);
        main.consume(1, p);
        if (!base.isEmpty()) base.consume(1, p);
        p.getInventory().placeItemBackInInventory(result);
        p.level().playSound(null, e.getPos(), f.bottled() ? SoundEvents.BOTTLE_FILL : SoundEvents.GRASS_BREAK,
                SoundSource.PLAYERS, 0.6f, 1.15f);
        Skill skill = switch (f) {
            case DRIED, FRESH -> Skill.FORAGING;
            case POULTICE -> Skill.WARDING;
            case TEA, SALVE -> Skill.COOKING;
            case TINCTURE, DRAUGHT -> Skill.ALCHEMY;
        };
        String key = "medicine." + f.id() + "." + h.id;
        if (!ExileXp.of(server).progress().seen(key)) {
            Specimens.experiment(server, HerbalPlants.specimen(h));
            ExileXp.awardFirst(server, skill, f.concentrated() ? 5 : 2, key);
        }
    }
}
