package net.saksolm.monsterexpansion.item;

import java.util.function.Consumer;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * Marks the items that supply client extensions through upstream's Item#initializeClient. NeoForge 21.1 still calls
 * that (deprecated) method for every item in ClientExtensionsManager.init, so nothing else may register them: a second
 * registration in RegisterClientExtensionsEvent crashed the client ("Duplicate client extensions registration").
 */
public interface ClientExtensionsProvider {
   void initializeClient(Consumer<IClientItemExtensions> consumer);
}
