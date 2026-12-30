package com.cybersicilian.exile_core.ui.client.dusk;

import static com.cybersicilian.exile_core.ui.client.dusk.CardPages.fact;
import static com.cybersicilian.exile_core.ui.client.dusk.CardTopic.*;

import com.cybersicilian.exile.rules.CarryWeight;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile_core.ask.client.QuestTracker;
import com.cybersicilian.exile_core.carry.Carrying;
import com.cybersicilian.exile_core.fire.FuelTable;
import com.cybersicilian.exile_core.food.EatingPerks;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.client.KeepsTooltip;
import com.cybersicilian.exile_core.food.pickle.PickleRegistry;
import com.cybersicilian.exile_core.food.WildHarvest;
import com.cybersicilian.exile_core.hunt.pelt.Pelts;
import com.cybersicilian.exile_core.ledger.client.ItemResearch;
import com.cybersicilian.exile_core.process.client.Processes;
import com.cybersicilian.exile_core.rockhound.Assay;
import com.cybersicilian.exile_core.skills.FieldCraft;
import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.storage.PackedContents;
import com.cybersicilian.exile_core.vehicle.Loads;
import com.cybersicilian.exile_core.vehicle.VehicleKind;
import com.cybersicilian.exile_core.world.FieldWater;
import java.util.Locale;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.neoforge.client.event.RenderTooltipEvent.GatherComponents;

/** Read only the hovered stack, synced facts and the player's own discoveries. */
final class ItemTopics {
    private ItemTopics() {}

    static void gather(GatherComponents e) {
        var mc = Minecraft.getInstance();
        ItemStack stack = e.getItemStack();
        if (mc.player == null || mc.level == null || stack.isEmpty() || stack.has(DataComponents.HIDE_TOOLTIP)) return;
        String id = Assay.id(stack);
        if (Assay.hidden(id)) {
            fact(e, KNOWLEDGE, "Identify", "Hold the mineral in your other hand and use an assay kit.");
            return;
        }
        var result = Assay.line(id);
        if (result != null) fact(e, KNOWLEDGE, "Assay", result.getString());
        food(e, stack);
        requests(e, stack);
        block(e, stack);
        if (FuelTable.burnable(stack)) {
            double joules = FuelTable.joules(stack);
            if (joules > 0) {
                fact(e, ENERGY, "Per Item", EnergyUnits.format(joules, "J"));
                if (stack.getCount() > 1) fact(e, ENERGY, "Stack", EnergyUnits.format(joules * stack.getCount(), "J"));
                fact(e, ENERGY, "Burn Time", EnergyUnits.format(joules / EnergyUnits.BURNER_WATTS, "s")
                        + " each at " + EnergyUnits.burner());
            } else if (FuelTable.kindling(stack)) fact(e, ENERGY, "Kindling", "Starts a fire");
        }
        Processes.forItem(stack.getItem()).ifPresent(process -> {
            fact(e, CRAFTING, process.name().getString(), process.goal().getString());
            if (!process.skill().isEmpty()) fact(e, KNOWLEDGE, "Trains", process.skillName().getString());
        });
        GearTopics.gather(e, stack, mc.player);
        ItemResearch.gather(e, stack);
    }

    private static void requests(GatherComponents e, ItemStack stack) {
        var journal = QuestTracker.current();
        for (var held : journal.held()) {
            var ask = held.ask();
            if (!stack.is(held.icon().getItem())) continue;
            String text = request(ask, journal.today(), held.where().getString(), held.ready());
            if (!text.isEmpty()) fact(e, REQUESTS, held.giver().getString(), text);
        }
    }

    static String request(Ask ask, long today, String place, boolean ready) {
        if (!ask.stands(today)) return "";
        return switch (ask.kind()) {
            case RELIEF, DELIVERY, ERRAND, COMMISSION -> {
                long days = ask.due() - today;
                String due = ask.due() == Long.MAX_VALUE ? "" : days == 0 ? " · due today"
                        : days == 1 ? " · due tomorrow" : " · " + days + " days left";
                yield "×" + ask.remaining() + (place.isBlank() ? "" : " · " + place) + due + (ready ? " · Ready" : "");
            }
            default -> ""; // Hunt trophies and map pins are illustrations, not hand-ins.
        };
    }

    static String remaining(Spoilage.Shelf shelf, long age, boolean sniff) {
        if (!sniff || !shelf.rots() || shelf.neverSpoils()) return "";
        long days = Math.max(0, (long) Math.ceil(shelf.rotDays() - Math.max(0, age)));
        return days + (days == 1 ? " day" : " days") + " at normal speed";
    }

    private static void food(GatherComponents e, ItemStack stack) {
        var load = stack.get(ExileFood.TOXINS.get());
        if (load != null && !load.clean()) {
            fact(e, HAZARDS, "Tainted", Screen.hasShiftDown()
                    ? Component.translatable("exile_core.food.tainted.figures", load.mercury(), load.arsenic()).getString()
                    : "Hold Shift to check for mercury and arsenic.");
        }
        var potion = stack.get(DataComponents.POTION_CONTENTS);
        if (potion != null && !stack.has(DataComponents.HIDE_ADDITIONAL_TOOLTIP)) {
            for (var effect : potion.getAllEffects()) {
                if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
                    fact(e, HAZARDS, "Harmful", effect.getEffect().value().getDisplayName().getString());
            }
        }
        var stamp = stack.get(ExileFood.STAMP.get());
        var food = FoodStacks.food(stack);
        if (stamp == null && food == null) return;
        var shelf = stamp == null ? FoodStacks.shelf(stack, food) : stamp.shelf();
        if (stamp != null && !shelf.neverSpoils()) {
            long today = FoodStacks.today(Minecraft.getInstance().level);
            var stage = stamp.stage(today);
            fact(e, STORAGE, "Condition", words(stage.name()));
            if (stage == Spoilage.Stage.ROTTEN || stage == Spoilage.Stage.SPOILING)
                fact(e, HAZARDS, words(stage.name()), "Food value ×" + stage.quality());
            fact(e, STORAGE, "Until Rot", remaining(shelf, today - stamp.batchDay(), FightSync.clientHas(EatingPerks.SNIFF)));
        }
        if (FieldCraft.sealed(stack)) fact(e, STORAGE, "Sealed", "Aging stopped");
        else if (shelf.neverSpoils()) fact(e, STORAGE, "Shelf Life", "Keeps indefinitely");
        else {
            var room = KeepsTooltip.keeps(stack);
            if (room != null) fact(e, STORAGE, "Here", words(room.name()) + " · aging ×" + room.rate());
            if (!shelf.rots()) fact(e, STORAGE, "Shelf Life", "Goes stale without rotting");
            fact(e, STORAGE, "Aging", "Cellar ×" + Spoilage.Storage.CELLAR.rate() + " · Icebox ×" + Spoilage.Storage.ICEBOX.rate());
        }
        if (stack.has(PickleRegistry.PICKLED.get())) fact(e, STORAGE, "Preserved", "Pickled");
        else if (stack.has(ExileFood.CURED.get())) fact(e, STORAGE, "Preserved", "Cured");
        else if (FoodStacks.smoked(stack)) fact(e, STORAGE, "Preserved", "Smoked");
        else if (stack.has(Pelts.SALTED.get())) fact(e, STORAGE, "Preserved", "Salted");
    }

    private static void block(GatherComponents e, ItemStack stack) {
        var contents = PackedContents.parcel(stack);
        if (contents == null) contents = stack.get(DataComponents.CONTAINER);
        int used = contents == null ? 0 : (int) contents.nonEmptyStream().count();
        if (used > 0) fact(e, LOGISTICS, "Packed", used + (used == 1 ? " stack" : " stacks"));
        if (used > 0 || stack.getCount() >= 16 || stack.is(Loads.HEAVY) || stack.has(DataComponents.BUNDLE_CONTENTS))
            haul(e, stack);
        if (!(stack.getItem() instanceof BlockItem item)) return;
        var block = item.getBlock();
        var state = block.defaultBlockState();
        var weight = Carrying.weigh(state, block.defaultDestroyTime(), used);
        if (weight != CarryWeight.LIGHT || used > 0 || Carrying.TAGS.values().stream().anyMatch(state::is)) {
            fact(e, LOGISTICS, "Placed Load", words(weight.id()));
            fact(e, LOGISTICS, "Lift", "Construction " + weight.level);
        }
        if (block instanceof CropBlock crop) {
            fact(e, CULTIVATION, "Crop", block.getName().getString());
            fact(e, CULTIVATION, "Maturity", "Growth stage " + crop.getMaxAge());
        } else if (state.is(BlockTags.SAPLINGS)) fact(e, CULTIVATION, "Sapling", block.getName().getString());
        String seasons = state.getTags().map(tag -> tag.location())
                .filter(id -> id.getNamespace().equals("sereneseasons") && id.getPath().endsWith("_crops"))
                .map(id -> words(id.getPath().replace("_crops", ""))).sorted().collect(Collectors.joining(", "));
        if (!seasons.isEmpty()) {
            fact(e, CULTIVATION, "In Season", seasons);
            var mc = Minecraft.getInstance();
            fact(e, CULTIVATION, "Here", WildHarvest.inSeason(mc.level, mc.player.blockPosition(), state)
                    ? "In season now" : "Out of season");
        }
        if (state.is(FieldWater.DRY_CROPS)) fact(e, CULTIVATION, "Water", "Drought hardy");
        if (state.is(FieldWater.FROST_HARDY)) fact(e, CULTIVATION, "Cold", "Frost hardy");
    }

    private static void haul(GatherComponents e, ItemStack stack) {
        float each = Loads.each(stack), total = each * stack.getCount();
        fact(e, LOGISTICS, "Stack Weight", weight(total) + " stone blocks");
        for (var kind : VehicleKind.values()) {
            if (!kind.carriesGoods() || !BuiltInRegistries.ENTITY_TYPE.containsKey(kind.entity)) continue;
            int fits = kind.fits(each, stack.getMaxStackSize());
            String detail = fits == 0 ? "Too heavy" : "Fits " + fits;
            if (fits >= stack.getCount() && kind.byHand) {
                detail += " · " + weight(kind.haulCost(total / kind.capacity, 100)) + " Cal per 100 blocks with this stack";
            }
            fact(e, LOGISTICS, Component.translatable(kind.entity.toLanguageKey("entity")).getString(), detail);
        }
    }

    private static String weight(double amount) {
        return java.math.BigDecimal.valueOf(amount).setScale(2, java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString();
    }

    static String words(String id) {
        String text = id.toLowerCase(Locale.ROOT).replace('_', ' ');
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
