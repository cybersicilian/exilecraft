package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.CreatureFeatVerbsGameTest;
import com.cybersicilian.exile_core.company.CompanyGameTest;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.List;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Use real party membership, character grants, hands and purse transactions on disposable players. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SharedBoonGameTest {
    private SharedBoonGameTest() {}

    private static ServerPlayer member(GameTestHelper h,String name,int x) {
        var p=CreatureFeatVerbsGameTest.player(h,name,new BlockPos(x,1,2),"trusted_hand","common_purse");
        p.getInventory().clearContent();
        p.setData(Purse.COPPER,0L);
        return p;
    }

    private static boolean use(ServerPlayer p,ServerPlayer partner,String key,boolean revoke) {
        p.setShiftKeyDown(revoke);
        try {
            p.lookAt(Anchor.EYES,partner==null ? p.getEyePosition().add(0,4,0) : partner.getEyePosition());
            PerkAction c = new PerkAction(p);
            if (c.target!=partner) return false;
            var action = PerkAction.actions.get("feat."+key);
            return action.matches().test(c) && action.run().test(c);
        } finally {
            p.setShiftKeyDown(false);
        }
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void commonPursePaysOnlyTheAgreedShortfall(GameTestHelper h) {
        var a=member(h,"purse_offer",1);
        var b=member(h,"purse_accept",3);
        MockPlayers.check(h,List.of(a,b),() -> {
            CompanyGameTest.party(a,b);
            try {
                String key="common_purse";
                Purse.add(a,2);
                Purse.add(b,5);
                if (!use(a,b,key,false) || Purse.pay(a,4)) return "Offer alone authorised a debit";
                if (!use(b,a,key,false) || Purse.pay(a,8) || Purse.balance(a)!=2 || Purse.balance(b)!=5)
                    return "Unaffordable purchase changed a balance";
                if (!Purse.pay(a,4) || Purse.balance(a)!=0 || Purse.balance(b)!=3)
                    return "Partner did not pay exactly two garnet beads";
                var close=b.position();
                b.setPos(a.position().add(16,0,0));
                if (Purse.spendable(a)!=3) return "Missing the inclusive sixteen-block endpoint";
                b.setPos(a.position().add(16.25,0,0));
                if (Purse.pay(a,1)) return "Distant purse was charged";
                if (!use(a,null,key,true)) return "Remote revocation failed";
                b.setPos(close);
                if (Purse.pay(a,1) || Purse.balance(b)!=3) return "Revoked payment succeeded";
                // Simulate the dormant side of an earlier link, untouched while its owner was offline.
                PerkAction.state(b).putUUID("share:"+key,Characters.id(a));
                if (!use(a,b,key,false) || Purse.pay(a,1)) return "Stale consent was reused";
                if (!use(b,a,key,false) || !Purse.pay(a,1) || Purse.balance(b)!=2) return "Renewed link failed";
            } finally {
                CompanyGameTest.part(a,b);
            }
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void trustedHandMovesOneItemAndRevokes(GameTestHelper h) {
        var a=member(h,"pack_offer",1);
        var b=member(h,"pack_accept",3);
        MockPlayers.check(h,List.of(a,b),() -> {
            CompanyGameTest.party(a,b);
            try {
                String key="trusted_hand";
                b.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.APPLE,3));
                if (!use(a,b,key,false) || !use(a,b,key,false) || b.getMainHandItem().getCount()!=3)
                    return "A repeated offer took something without consent";
                if (!use(b,a,key,false)) return "Party member could not accept";
                a.lookAt(Anchor.EYES,b.getEyePosition());
                PerkAction.use(a,"");
                var menu=PerkAction.offers.get(a);
                if (menu==null || !menu.valid(new PerkAction(a),"feat."+key)) return "No valid item request";
                b.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND));
                if (menu.valid(new PerkAction(a),"feat."+key)) return "A changed selection was still transferable";
                b.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.APPLE,3));
                if (!use(a,b,key,false) || b.getMainHandItem().getCount()!=2
                        || a.getInventory().countItem(Items.APPLE)!=1) return "One selected apple was not conserved";
                if (!use(b,null,key,true) || !use(a,b,key,false) || b.getMainHandItem().getCount()!=2
                        || a.getInventory().countItem(Items.APPLE)!=1) return "Revocation still permitted a transfer";
            } finally {
                CompanyGameTest.part(a,b);
            }
            return null;
        });
    }
}
