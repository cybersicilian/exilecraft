package foundry.veil;

import net.minecraft.resources.ResourceLocation;

/** Only the two accesses made by the offline dynamic buffer manager. */
public final class Veil {
    public static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("Veil");
    public static boolean IRIS;
    public static ResourceLocation veilPath(String path) {
        return ResourceLocation.fromNamespaceAndPath("veil", path);
    }
}
