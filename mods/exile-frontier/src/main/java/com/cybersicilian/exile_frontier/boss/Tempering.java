package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.boss.Tempered;
import com.cybersicilian.exile_core.event.MobLevels;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.dissonance.SourSpread;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_frontier.registry.LoreItem;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Tempered reruns in the world (#3380; the rule is Exile Rules' {@link Tempered}): once the Seal is broken, a boss the
 * world has beaten wakes <b>Starborn</b> at its own summon. What every returned boss shares is here: the one part
 * their broken parts drop ({@link #STARBORN_PLATE}), when a boss returns ({@link #returns}), the level it returns at
 * ({@link #raise}) and the drop itself ({@link #partBroke}). A boss says which form it is in
 * {@link FrontierBoss#form}, which the fight log records, so a boss trial keeps the two forms apart.
 *
 * <p>The first to return is the Mossback Engine ({@code boss/mossback}, its new move the Lodestar). A later boss
 * joins by overriding {@code form}, calling {@link #raise} when it is tempered and {@link #partBroke} from its
 * {@code onPartBroken}, and adding its one new move.
 */
public final class Tempering {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);

    /**
     * The Starborn Plate: what a part broken off any returned boss leaves, one part for all of them (Ian, 2026-12-14).
     * It is star matter ({@code #exile_frontier:star_matter}), so one wakes a charger on the Stellar Cannon's crown.
     */
    public static final DeferredItem<Item> STARBORN_PLATE = ITEMS.registerItem("starborn_plate", LoreItem::new,
            new Item.Properties().rarity(Rarity.RARE));

    private Tempering() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(Tempering::tab);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() == FrontierRegistries.TAB.get()) event.accept(STARBORN_PLATE.get());
    }

    /** Whether the boss whose kill sets {@code flag} returns Starborn in this world: the Seal broken, and it beaten. */
    public static boolean returns(ServerLevel level, String flag) {
        return Tempered.returns(SourSpread.sealBroken(level), FoundryData.get(level.getServer()).hasFlag(flag));
    }

    /**
     * Writes a returned boss's level: its own moved up to the Seal's band, or the middle of that band for a boss no
     * band names ({@link Tempered#level}). Exile Core's level gap then weighs the fight against an Act 8 character.
     */
    public static void raise(FrontierBoss boss, int homeAct) {
        var data = boss.getPersistentData();
        int level = data.contains(MobLevels.TAG) ? Tempered.level(data.getInt(MobLevels.TAG), homeAct) : Tempered.level(homeAct);
        data.putInt(MobLevels.TAG, level);
    }

    /**
     * A part of {@code boss} broke at {@code at}: a returned form drops its Starborn Plate there, once a part
     * ({@code paid} is the boss's own record of the parts that have paid, which it saves). True when a plate dropped.
     */
    public static boolean partBroke(FrontierBoss boss, Set<String> paid, String zone, Vec3 at) {
        if (!(boss.level() instanceof ServerLevel level)) return false;
        int plates = Tempered.plates(boss.form(), paid.contains(zone), boss.getPersistentData().getBoolean(Recurrence.TAG));
        if (plates <= 0) return false;
        paid.add(zone);
        ItemEntity drop = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(STARBORN_PLATE.get(), plates));
        drop.setDefaultPickUpDelay();
        level.addFreshEntity(drop);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 16, 0.3, 0.3, 0.3, 0.06);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 1.5F, 0.6F);
        return true;
    }
}
