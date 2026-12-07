package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * Hunting's perks on the kill (#2421):
 * <ul>
 *   <li><b>Field Dressing</b>: a pelted animal killed with a knife in hand ({@link #KNIVES}) is dressed on the spot, so
 *       its pelt always comes away instead of on the usual odds ({@code hunt.pelt.PeltModifier} asks {@link #dresses}).</li>
 * </ul>
 */
public final class HuntingPerks {
    public static final String FIELD_DRESSING = "hunting.field_dressing";
    /** Blades that dress a kill: {@code c:tools/knife} (Farmer's Delight's knives, Tinkers' dagger). */
    public static final TagKey<Item> KNIVES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/knife"));

    private HuntingPerks() {}

    /** Whether {@code hunter}'s kill is dressed on the spot: Field Dressing and a knife in the main hand. */
    public static boolean dresses(ServerPlayer hunter) {
        return NicheActs.real(hunter) && hunter.getMainHandItem().is(KNIVES) && ExileSkills.has(hunter, FIELD_DRESSING);
    }
}
