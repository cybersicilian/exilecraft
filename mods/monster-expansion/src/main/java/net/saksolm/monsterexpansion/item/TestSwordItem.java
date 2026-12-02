package net.saksolm.monsterexpansion.item;

import java.util.function.Consumer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.Item.Properties;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.saksolm.monsterexpansion.item.client.TestSwordRenderer;

public class TestSwordItem extends SwordItem implements ClientExtensionsProvider {
   public TestSwordItem() {
      super(Tiers.DIAMOND, new Properties().attributes(SwordItem.createAttributes(Tiers.DIAMOND, 3, -2.4F)));
   }

   @Override
   public void initializeClient(Consumer<IClientItemExtensions> consumer) {
      consumer.accept(new IClientItemExtensions() {
         private TestSwordRenderer renderer;

         public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (this.renderer == null) {
               this.renderer = new TestSwordRenderer();
            }

            return this.renderer;
         }
      });
   }
}
