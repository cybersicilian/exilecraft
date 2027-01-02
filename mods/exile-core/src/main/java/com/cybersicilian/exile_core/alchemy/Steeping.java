package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.AlchemyBrew;
import com.cybersicilian.exile.rules.alchemy.AlchemyCauldron;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

/**
 * Steeping (#3060): an item used on a cauldron that holds plain water, or a finished brew with a given effect, soaks
 * in it and comes out as something else (garlic in holy water is purified garlic; wool in a Wolfsbane draught is a
 * diffuser core). It is the cauldron's item recipe, beside its brews. Data: {@code data/<ns>/exile_core/steeping/<id>.json},
 * a server-side datapack registry. Item ids are strings read at use, so a recipe naming a mod that is absent is skipped,
 * not a load error.
 *
 * @param input    what is steeped: an item id, or {@code #tag}
 * @param pot      {@code water} (plain water, nothing added) or a brew effect id the pot's finished brew must have
 * @param minGrade the least grade (I to V) of that effect; ignored for water
 * @param result   the item id each steeped item becomes
 * @param count    how many of {@code result} each steeped item gives
 * @param most     how many items one pot steeps: a brew is spent by it; plain water loses a third
 * @param level    training rating for a half-sized extra batch in the same pot
 */
public record Steeping(String input, String pot, int minGrade, String result, int count, int most, int level) {
    public static final ResourceKey<Registry<Steeping>> REGISTRY =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("exile_core", "steeping"));
    public static final String WATER = "water";

    public static final Codec<Steeping> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("input").forGetter(Steeping::input),
            Codec.STRING.fieldOf("pot").forGetter(Steeping::pot),
            Codec.intRange(1, 5).optionalFieldOf("min_grade", 1).forGetter(Steeping::minGrade),
            Codec.STRING.fieldOf("result").forGetter(Steeping::result),
            Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(Steeping::count),
            Codec.intRange(1, 64).optionalFieldOf("most", 8).forGetter(Steeping::most),
            Codec.intRange(0, 100).optionalFieldOf("level", 0).forGetter(Steeping::level)
    ).apply(i, Steeping::new));

    static void register(IEventBus modBus) {
        modBus.addListener((DataPackRegistryEvent.NewRegistry e) -> e.dataPackRegistry(REGISTRY, CODEC));
    }

    /** Whether {@code stack} is what this steeps. */
    boolean takes(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (input.startsWith("#")) {
            ResourceLocation tag = ResourceLocation.tryParse(input.substring(1));
            return tag != null && stack.is(TagKey.create(Registries.ITEM, tag));
        }
        ResourceLocation id = ResourceLocation.tryParse(input);
        return id != null && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(id);
    }

    /** Whether the cauldron holds this recipe's pot: plain water, or a finished brew with its effect at its grade. */
    boolean fits(AlchemistCauldronBlockEntity be) {
        if (WATER.equals(pot)) return be.plainWater();
        AlchemyCauldron c = be.cauldron();
        if (c == null) return false;
        Optional<AlchemyBrew> brew = c.result();
        return brew.isPresent() && !brew.get().sludge()
                && brew.get().effects().stream().anyMatch(e -> e.id().equals(pot) && e.grade() >= minGrade);
    }

    /**
     * Steeps what {@code stack} holds in the cauldron, if a recipe takes it and fits the pot: up to the batch capacity in items go
     * in and their results come out to the player; a brew is spent, plain water loses a third. Returns whether the use
     * was a steeping one, so the cauldron's other uses are skipped.
     */
    static boolean steep(ServerPlayer player, AlchemistCauldronBlockEntity be, ItemStack stack, BlockPos pos) {
        if (stack.isEmpty()) return false;
        Registry<Steeping> all = player.level().registryAccess().registry(REGISTRY).orElse(null);
        if (all == null) return false;
        for (Steeping s : all) {
            if (!s.takes(stack) || !s.fits(be)) continue;
            Item out = BuiltInRegistries.ITEM.getOptional(ResourceLocation.tryParse(s.result())).orElse(null);
            if (out == null) continue;
            int capacity = s.most();
            if (s.level() > 0 && AlchemyPlayers.level(player) >= s.level()) capacity += (capacity + 1) / 2;
            int n = Math.min(stack.getCount(), capacity);
            if (!player.getAbilities().instabuild) stack.shrink(n);
            ItemStack made = new ItemStack(out, n * s.count());
            while (!made.isEmpty()) {
                ItemStack part = made.split(made.getMaxStackSize());
                if (!player.getInventory().add(part)) player.drop(part, false);
            }
            if (WATER.equals(s.pot())) be.drawWater();
            else be.reset();
            player.level().playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.5f, 0.8f);
            player.level().playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.4f, 0.7f);
            if (!player.getAbilities().instabuild) {
                ExileXp.awardFirst(player, Skill.ALCHEMY, n * (WATER.equals(s.pot()) ? 2 : 5 * s.minGrade()),
                        "steep:" + s.pot() + ":" + s.result());
            }
            return true;
        }
        return false;
    }
}
