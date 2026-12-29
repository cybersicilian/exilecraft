package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.body.Hydration;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.body.BodyTemperature;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import static com.cybersicilian.exile_core.skills.FeatKit.*;

final class WaterReserve {
    private WaterReserve() {}
    private static long time(ServerPlayer p) {
        return p.server.overworld().getDayTime();
    }
    private static Hydration reserve(ServerPlayer p) {
        var data = state(p);
        return new Hydration(
                data.contains("water") ? data.getInt("water") : Hydration.CAPACITY, data.getLong("waterUntil"));
    }
    private static void save(ServerPlayer p, Hydration next) {
        var data = state(p);
        data.putInt("water", next.water());
        data.putLong("waterUntil", next.protectedUntil());
    }
    static void drink(ServerPlayer p) {
        save(p, reserve(p).drink(time(p), feat(p, "camel")));
        Cue.show(p, p.blockPosition(), new ItemStack(Items.POTION));
    }
    static void sip(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown() || p.isSpectator()
                || !e.getItemStack().isEmpty() || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND)
            return;
        var hit = (BlockHitResult) p.pick(p.blockInteractionRange(), 1, true);
        var b = hit.getBlockPos();
        if (hit.getType() != HitResult.Type.BLOCK || !allowed(p, b) || !p.level().getFluidState(b).is(FluidTags.WATER)
                || !ready(p, "sip", 30))
            return;
        if (FeatSenses.salt(p, b))
            salt(p);
        else
            drink(p);
        sound(p, SoundEvents.GENERIC_DRINK, 1);
        e.setCancellationResult(net.minecraft.world.InteractionResult.CONSUME);
        e.setCanceled(true);
    }
    static void salt(ServerPlayer p) {
        save(p, reserve(p).salt(time(p), feat(p, "camel"), feat(p, "dry_mouth")));
    }
    static void consumed(ServerPlayer p, ItemStack item) {
        if (is(item, ".*(salt|brine).*"))
            salt(p);
        else if (FeatMeals.water(item) || is(item, ".*(water|canteen|tea|milk_bucket|juice).*"))
            drink(p);
        else if (is(item, ".*(soup|melon|stew|apple|berries).*"))
            save(p, reserve(p).change(time(p), feat(p, "camel"), 2000));
    }
    static void tick(ServerPlayer p) {
        if (p.tickCount % 100 != 0 || p.isCreative() || p.isSpectator() || !p.isAlive())
            return;
        var old = reserve(p);
        boolean hot = BodyTemperature.strain(p) > 0;
        var next = old.change(time(p), feat(p, "camel"), -100 - (hot ? 100 : 0) - (p.isSprinting() ? 50 : 0));
        if (!next.equals(old))
            save(p, next);
        if (next.water() <= Hydration.LOW && (old.water() > Hydration.LOW || p.tickCount % 1200 == 0))
            Cue.show(p, p.blockPosition(), new ItemStack(Items.GLASS_BOTTLE));
        if (next.water() == 0 && (hot || p.isSprinting()))
            p.causeFoodExhaustion(.25f);
    }
}
