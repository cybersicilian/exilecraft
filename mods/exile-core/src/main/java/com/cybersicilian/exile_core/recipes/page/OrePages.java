package com.cybersicilian.exile_core.recipes.page;

import static com.cybersicilian.exile_core.recipes.page.Paper.*;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile.rules.work.Dressing;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.chemistry.gaswash.GasWashPlant;
import com.cybersicilian.exile_core.dressing.DressingRegistry;
import com.cybersicilian.exile_core.dressing.SifterMesh;
import com.cybersicilian.exile_core.dressing.OreDressing;
import com.cybersicilian.exile_core.dressing.OreFlows;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.recipes.Known;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Things;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Hand and plant work outside RecipeManager. Native machines keep their own viewer entries. */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class OrePages {
    private OrePages() {}

    private static ItemStack item(ResourceLocation id) {
        return BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    @SubscribeEvent
    public static void tip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !Known.knowsItem(BuiltInRegistries.ITEM.getKey(stack.getItem()))) return;
        Component line = null;
        var mesh = SifterMesh.held(stack);
        if (mesh != null) line = tr("ore.mesh", mesh.ticks, mesh.sampleCount(9));
        for (var flow : OreFlows.all()) {
            if (flow.crush() != null && OreFlows.is(stack, flow.raw())) {
                line = tr(flow.gas() && Known.knowsItem(id("scrubber_drum")) ? "ore.raw" : "ore.crush");
            } else if (OreFlows.is(stack, flow.crushed())) {
                line = tr("ore.heavy", SifterMesh.FIBRE.sampleCount(flow.count()),
                        SifterMesh.COPPER.sampleCount(flow.count()), SifterMesh.IRON.sampleCount(flow.count()),
                        flow.count(), flow.count());
            }
        }
        if (line != null) event.getToolTip().add(line.copy().withStyle(ChatFormatting.GRAY));
    }

    static void write(RecipeBook.Writer book) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var cost = mc.getSingleplayerServer() != null ? GasWashPlant.cost() : OreFlows.remoteCharge();
        Things stone = Things.of(DressingRegistry.SPALLING_STONE_ITEM.get());
        Things mill = Things.of(DressingRegistry.CRANK_STAMP_MILL_ITEM.get());
        Things box = Things.of(DressingRegistry.ROCKER_BOX_ITEM.get());
        Things drum = Things.of(item(id("scrubber_drum")));
        PageKind hand = PageKind.of(id("ore_dressing"), box);
        PageKind gas = PageKind.of(id("ore_gas"), drum);
        for (var maker : new Things[]{stone, mill, box}) if (!maker.isEmpty()) book.maker(hand, maker);
        if (!drum.isEmpty()) book.maker(gas, drum);
        var screens = OreFlows.sifting(mc.getSingleplayerServer() != null);
        for (var grade : SifterMesh.values()) {
            var screen = Things.of(item(grade.id));
            if (screen.isEmpty()) continue;
            book.maker(hand, screen);
            for (var row : screens) {
                var feed = BuiltInRegistries.ITEM.getKey(row.feed().getItem());
                String path = "/ores/sift/" + grade.id.getPath() + "/" + feed.getNamespace() + "/" + feed.getPath();
                book.page(new Operation(hand, id(path), screen, Things.key("exile_tinkers:loose_stone", 1),
                        Things.of(row.feed()), Things.EMPTY, Things.of(row.product()), Things.EMPTY, tr("ore.sift", grade.ticks)));
            }
        }
        for (var f : OreFlows.all()) {
            ItemStack raw = item(f.raw()), crushed = item(f.crushed());
            ItemStack broken = f.breakOre(mc.level, raw);
            if (!broken.isEmpty()) {
                var spall = Dressing.SPALLING;
                var crank = Dressing.CRANK_STAMP_MILL;
                int batch = Dressing.ARRASTRA.batch();
                add(book, hand, f, "arrastra", stone, Things.of(ItemTags.WOODEN_FENCES), raw.copyWithCount(batch),
                        Things.EMPTY, broken.copyWithCount(batch * broken.getCount()),
                        OreDressing.gangue(batch * Dressing.ARRASTRA.byproducts()), tr("ore.arrastra", batch));
                add(book, hand, f, "formed_mill", stone, Things.of(ItemTags.WOODEN_FENCES), raw, Things.EMPTY,
                        broken, OreDressing.gangue(1), tr("ore.formed_mill"));
                add(book, hand, f, "spall", stone, Things.of(FormRegistry.FORMING_HAMMERS), raw, Things.EMPTY,
                        broken, OreDressing.gangue(spall.byproducts()), tr("ore.spall", spall.strokes()));
                add(book, hand, f, "crank", mill, Things.EMPTY, raw, Things.EMPTY, broken,
                        OreDressing.gangue(crank.byproducts()), tr("ore.crank", crank.strokes(), crank.batch()));
            }
            ItemStack heavy = f.separate(mc.level, crushed);
            if (!heavy.isEmpty()) {
                add(book, hand, f, "wash", box, Things.EMPTY, crushed, Things.EMPTY, heavy,
                        ItemStack.EMPTY, tr("ore.wash", Dressing.ROCKER_BOX.strokes()));
                int batch = Dressing.BANKED_ROCKER.batch();
                add(book, hand, f, "banked", box, Things.of(ItemTags.LOGS, 2), crushed.copyWithCount(batch),
                        Things.EMPTY, heavy.copyWithCount(batch * heavy.getCount()), ItemStack.EMPTY, tr("ore.banked", batch));
                add(book, hand, f, "formed_box", box, Things.of(ItemTags.LOGS, 2), crushed, Things.EMPTY, heavy,
                        ItemStack.EMPTY, tr("ore.formed_box"));
                for (var grade : SifterMesh.values())
                    add(book, hand, f, "pan/" + grade.id.getPath(), Things.of(item(grade.id)), Things.EMPTY, crushed,
                            Things.EMPTY, grade.sample(heavy), ItemStack.EMPTY, tr("ore.pan"));
            }
            if (cost == null || !f.gas()) continue;
            var ingot = OreFlows.gasMetal(mc.level, raw);
            if (ingot.isEmpty()) continue;
            for (boolean acid : new boolean[]{false, true}) {
                String mode = acid ? "acid" : "oxygen";
                var fluid = Things.ofFluid(acid ? GasWashPlant.ACID : GasWashPlant.OXYGEN, cost.mb());
                var pump = Things.key("oritech:pump_block", 1);
                if (fluid.isEmpty() || acid && pump.isEmpty()) continue;
                add(book, gas, f, mode, drum, acid ? pump : Things.EMPTY, raw, fluid,
                        ingot.copyWithCount(acid ? cost.acid() : cost.oxygen()), ItemStack.EMPTY,
                        tr("ore." + mode, EnergyUnits.joules(cost.fe())));
            }
        }
    }

    private static void add(RecipeBook.Writer book, PageKind kind, OreFlows.Flow flow, String route,
                            Things station, Things tool, ItemStack feed, Things fluid, ItemStack result,
                            ItemStack extra, Component text) {
        if (station.isEmpty() || result.isEmpty() || feed.isEmpty()) return;
        book.page(new Operation(kind, Paper.id("/ores/" + route + "/" + flow.metal()),
                station, tool, Things.of(feed), fluid, Things.of(result), Things.of(extra), text));
    }

    private static final class Operation extends Page {
        private final Component text;

        Operation(PageKind kind, ResourceLocation key, Things station, Things tool, Things feed,
                  Things fluid, Things result, Things extra, Component text) {
            super(kind, key, 148, 54 + textHeight(text, 140));
            this.text = text;
            inputs.add(feed);
            if (!fluid.isEmpty()) inputs.add(fluid);
            outputs.add(result);
            if (!extra.isEmpty()) outputs.add(extra);
            catalysts.add(station);
            if (!tool.isEmpty()) catalysts.add(tool);
        }

        @Override protected void draw(PageSheet w) {
            for (int i = 0; i < inputs.size(); ++i) w.addSlot(inputs.get(i), 4 + 21 * i, 4);
            w.addTexture(Plate.EMPTY_ARROW, 51, 5);
            for (int i = 0; i < outputs.size(); ++i) w.addSlot(outputs.get(i), 82 + 21 * i, 4);
            for (int i = 0; i < catalysts.size(); ++i) w.addSlot(catalysts.get(i), 4 + 21 * i, 27).catalyst(true);
            inkWrapped(w, text, 4, 50, 140, INK);
        }
    }
}
