package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.GridShapedRecipe;
import com.cybersicilian.exile_core.crafting.StationAssignments;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.crafting.ToolShapelessRecipe;
import java.util.ArrayList;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercise the actual loaded shaped recipes. A pack run requires every material and station. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FrameCraftGameTest {
    private static void make(GameTestHelper h,String name,String product,int count,boolean reusable) {
        var level=h.getLevel();
        var key=ResourceLocation.parse("exile_core:"+name);
        var holder=level.getRecipeManager().byKey(key).orElseThrow(()->new IllegalStateException("Missing "+key));
        var recipe=(CraftingRecipe)holder.value();
        var inputs=new ArrayList<ItemStack>();
        for (var ingredient:recipe.getIngredients()) {
            if (ingredient.isEmpty()) inputs.add(ItemStack.EMPTY);
            else {
                var items=ingredient.getItems();
                h.assertTrue(items.length>0 && !items[0].is(Items.BARRIER),"empty material "+key+" "+inputs.size());
                inputs.add(items[0].copyWithCount(1));
            }
        }
        int width=recipe instanceof GridShapedRecipe shaped ? shaped.getWidth() : Math.min(3,inputs.size());
        var grid=CraftingInput.of(width,inputs.size()/width,inputs);
        h.assertTrue(recipe.matches(grid,level),"cannot craft "+key+" from "+inputs);
        var output=recipe.assemble(grid,level.registryAccess());
        h.assertTrue(output.getCount()==count && output.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse(product))),
                "unexpected yield "+output+" for "+key);
        if (reusable) {
            int tool=inputs.size()-1;
            var kept=recipe.getRemainingItems(grid);
            h.assertTrue(recipe instanceof ToolShapelessRecipe && kept.get(tool).is(inputs.get(tool).getItem()),
                    "lost hand tool "+key);
            for (int i=0;i<tool;i++) h.assertTrue(kept.get(i).isEmpty(),"duplicated stock "+key);
        }
        System.out.println("EXILE_FRAME_PART "+name+" "+inputs+" -> "+output);
    }

    @GameTest(template="empty",batch="exile_frame_stock")
    public static void stockAndModules(GameTestHelper h) {
        var mods=ModList.get();
        if (mods.isLoaded("exile_tinkers") && mods.isLoaded("oritech") && mods.isLoaded("createaddition")) {
            for (String grade:MachineFrame.GRADES) if (!grade.equals("primitive")) {
                String prefix="exile_core:"+grade;
                make(h,"frame_stock/"+grade+"_screw",prefix+"_screw",8,true);
                boolean late=grade.equals("cobalt") || grade.equals("duratium");
                if (late || h.getLevel().getRecipeManager().byKey(ResourceLocation.parse("exile_core:stock/hand/rod/"+grade)).isPresent()) {
                    make(h,late?"frame_stock/"+grade+"_rod":"stock/hand/rod/"+grade,
                            grade.equals("brass")?"createaddition:brass_rod":prefix+"_rod",1,true);
                }
            }
            for (String name:java.util.List.of("wooden_input_hatch","wooden_output_hatch","wooden_operator_panel"))
                make(h,name,"exile_core:"+name,1,false);
            make(h,"frame_stock/duratium_plate","exile_core:duratium_plate",1,true);
            for (var role:FrameSocket.Role.values()) if (role!=FrameSocket.Role.FRAME && role!=FrameSocket.Role.UPGRADE) {
                for (var grade:PanelGrade.values()) {
                    var part=FacadeItem.stack(role,grade);
                    var key=BuiltInRegistries.ITEM.getKey(part.getItem());
                    var recipes=h.getLevel().getRecipeManager();
                    if (role.legacy()) {
                        h.assertTrue(recipes.byKey(key).isEmpty() && FacadeItem.recovered(part).is(
                                FacadeItem.stack(FrameSocket.Role.PANEL,grade).getItem()),"legacy conversion "+key);
                        continue;
                    }
                    var panel=recipes.byKey(key).orElseThrow();
                    var frame=recipes.byKey(ResourceLocation.parse("exile_core:"+grade.id()+"_machine_frame")).orElseThrow();
                    var shape=(GridShapedRecipe)frame.value();
                    var access=h.getLevel().registryAccess();
                    h.assertTrue(panel.value() instanceof GridShapedRecipe grid && grid.getWidth()==shape.getWidth()
                            && grid.getHeight()==shape.getHeight()
                            && StationAssignments.INSTANCE.assign(panel,access).station().equals(
                                    StationAssignments.INSTANCE.assign(frame,access).station()),"wrong bench "+key);
                    make(h,key.getPath(),key.toString(),1,false);
                }
            }
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="exile_frame_recipes")
    public static void construction(GameTestHelper h) {
        boolean pack=ModList.get().isLoaded("oritech") && ModList.get().isLoaded("createaddition");
        var level=h.getLevel();
        var access=level.registryAccess();
        int[] width={3,3,4,4,5,6}, height={2,3,3,4,5,6}, counts={2,4,4,6,8,12};
        int tested=0;
        for (int i=0;i<(pack?6:1);i++) {
            var id=ResourceLocation.parse("exile_core:"+MachineFrame.GRADES[i]+"_machine_frame");
            var holder=level.getRecipeManager().byKey(id).orElseThrow(()->new IllegalStateException("Missing recipe "+id));
            h.assertTrue(holder.value() instanceof GridShapedRecipe,"not a grid recipe "+id);
            var recipe=(GridShapedRecipe)holder.value();
            h.assertTrue(recipe.getWidth()==width[i] && recipe.getHeight()==height[i],"wrong dimensions "+id);
            var station=StationAssignments.INSTANCE.assign(holder,access).station();
            var expected=i<4?StationKind.WORKBENCH:i==4?StationKind.ENGINEERING_BENCH:StationKind.GRAND_ASSEMBLY_TABLE;
            h.assertTrue(station.equals(expected.id()),"wrong station "+station+" for "+id);
            var inputs=new ArrayList<ItemStack>();
            int cell=0;
            for (var ingredient:recipe.getIngredients()) {
                if (ingredient.isEmpty()) inputs.add(ItemStack.EMPTY);
                else {
                    var options=ingredient.getItems();
                    h.assertTrue(options.length>0 && !options[0].is(Items.BARRIER),"unreachable stock "+id+" "+cell);
                    inputs.add(options[0].copyWithCount(1));
                }
                cell++;
            }
            var grid=CraftingInput.of(width[i],height[i],inputs);
            h.assertTrue(recipe.matches(grid,level),"pattern failed "+id);
            var made=recipe.assemble(grid,access);
            h.assertTrue(made.getCount()==counts[i] && made.is(BuiltInRegistries.ITEM.get(id)),"wrong result "+id);
            var invalid=new ArrayList<>(inputs);
            invalid.set(0,new ItemStack(Items.DIAMOND));
            h.assertTrue(!recipe.matches(CraftingInput.of(width[i],height[i],invalid),level),"accepted unrelated component");
            if (i>0) {
                var wrong=new ArrayList<>(inputs);
                int screw=i==1?3:0;
                var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse("exile_core:"+(i==1?"bronze":"brass")+"_screw"));
                wrong.set(screw,new ItemStack(item));
                h.assertTrue(!recipe.matches(CraftingInput.of(width[i],height[i],wrong),level),"accepted mixed fasteners "+id);
            }
            System.out.println("EXILE_FRAME_CRAFT "+id+" "+width[i]+"x"+height[i]+" "+made+" "+station);
            tested++;
        }
        h.assertTrue(tested==(pack?6:1),"tier coverage");
        h.succeed();
    }
}
