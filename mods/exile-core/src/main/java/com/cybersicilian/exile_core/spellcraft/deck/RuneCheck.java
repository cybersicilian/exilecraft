package com.cybersicilian.exile_core.spellcraft.deck;
import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
public final class RuneCheck {
    private RuneCheck() {}
    public static boolean passes(LogicCard card,net.minecraft.server.level.ServerPlayer p,net.minecraft.world.entity.LivingEntity e){return card.passes(Logic.read(p,e));}
    public static boolean passes(LogicCard card, ServerLevel level, BlockPos pos) {
        return card.passes(Logic.read(level,pos));
    }
}
