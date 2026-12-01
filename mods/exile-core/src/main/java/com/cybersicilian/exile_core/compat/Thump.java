package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Percussive Maintenance (#1275), the niche skill, on Create's own breaks ({@link CreateBreaks}, #1274): hit a block
 * next to the spot a machine popped from, with a fist or a blunt weapon, and with a chance the machine goes back as it
 * was, picking up its dropped parts as Field Repair's wrench does ({@link MachineWrench#putBack}), which always works.
 * The chance is one in ten, one in three from Good Thump (20), plus the skill's {@value #CHANCE} bonus. A bare fist
 * that misses hurts, less with {@value #HURT}. A thump that works pays {@code exile_core:thump}
 * ({@code act_xp/niche.json}), at most once per {@value #PAY_GAP} ticks.
 */
public final class Thump {
    public static final ResourceLocation ACT = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "thump");
    static final TagKey<Item> BLUNT = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "weapons/blunt"));
    static final String SKILL = "percussive_maintenance";
    static final String CHANCE = "percussive_maintenance.chance_thump_works", HURT = "percussive_maintenance.hurt_hand_thump";
    static final double BASE = 0.1, GOOD_THUMP = 1 / 3.0;
    static final int GOOD_THUMP_LEVEL = 20;
    static final long PAY_GAP = 600;
    static final float FIST_HURT = 1;

    private Thump() {}

    static void init(IEventBus game) {
        game.addListener((PlayerInteractEvent.LeftClickBlock e) -> {
            if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
            if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || !(e.getLevel() instanceof ServerLevel level)) return;
            ItemStack held = p.getMainHandItem();
            if (!held.isEmpty() && !held.is(BLUNT)) return;
            BlockPos spot = brokenBeside(level, e.getPos());
            if (spot != null) thump(p, level, spot, held.isEmpty());
        });
    }

    /** The spot beside {@code pos} that Create broke a machine from, or null. */
    static BlockPos brokenBeside(ServerLevel level, BlockPos pos) {
        CreateBreaks breaks = CreateBreaks.get(level);
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (breaks.broken(n, level.getGameTime()).isPresent()) return n;
        }
        return null;
    }

    /** One thump at the broken {@code spot}; whether it put the machine back. */
    public static boolean thump(ServerPlayer p, ServerLevel level, BlockPos spot, boolean fist) {
        var state = CreateBreaks.get(level).broken(spot, level.getGameTime()).map(CreateBreaks.Broken::state);
        if (state.isEmpty()) return false;
        Skill skill = Skill.require(SKILL);
        double chance = (ExileSkills.level(p, skill) >= GOOD_THUMP_LEVEL ? GOOD_THUMP : BASE) + ExileSkills.bonus(p, CHANCE);
        if (p.getRandom().nextDouble() >= chance) {
            float hurt = FIST_HURT * (float) (1 - Mth.clamp(ExileSkills.bonus(p, HURT), 0, 1));
            if (fist && hurt > 0) p.hurt(p.damageSources().generic(), hurt);
            return false;
        }
        if (MachineWrench.putBack(p, level, spot) != MachineWrench.PutBack.DONE) return false;
        if (NicheActs.rationed(p, "thump", PAY_GAP)) NicheActs.credit(p, ACT, BuiltInRegistries.BLOCK.getKey(state.get().getBlock()), 0);
        return true;
    }
}
