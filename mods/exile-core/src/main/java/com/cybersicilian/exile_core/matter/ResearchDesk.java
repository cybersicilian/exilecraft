package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.matter.ResearchAgreements.*;
import com.cybersicilian.exile_core.character.Characters;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.*;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Each command authenticates the current character, including commands on old chat lines. */
final class ResearchDesk {
    private ResearchDesk() {}
    private static final String TERMS="Both share future trial reports for 24,000 game ticks, even offline. Either can end it. Copies remain readable.";
    static void commands(RegisterCommandsEvent event) {
        var root=Commands.literal("research").executes(ctx->list(ctx.getSource().getPlayerOrException()));
        root.then(Commands.literal("offer").then(Commands.argument("player",EntityArgument.player())
                .executes(ctx->offer(ctx.getSource().getPlayerOrException(),EntityArgument.getPlayer(ctx,"player")))));
        for (String action:List.of("accept","end"))
            root.then(Commands.literal(action).then(Commands.argument("id",StringArgumentType.word())
                    .executes(ctx->answer(ctx.getSource().getPlayerOrException(),action,ctx.getArgument("id",String.class)))));
        event.getDispatcher().register(Commands.literal("exile").then(root));
    }
    static MutableComponent action(String verb,String label) {
        return Component.literal(" ["+label+"]").withStyle(s->s.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/exile research"+verb)));
    }
    private static Member member(ServerPlayer p) { return new Member(Characters.id(p),Characters.name(p)); }
    private static boolean eligible(ServerPlayer p) { return p.isAlive() && !p.isSpectator() && !p.isRemoved(); }
    private static int tell(ServerPlayer p,String line) { p.sendSystemMessage(Component.literal(line)); return 0; }

    private static void row(ServerPlayer p,Agreement a,long now) {
        UUID who=Characters.id(p);
        boolean invite=!a.active() && a.guest().id().equals(who);
        var text=Component.literal((a.active()?"● Active":invite?"◇ Invitation":"◇ Offered")+" · "+a.other(who).name()
                +" · "+(a.until()-now)+" ticks");
        if (invite) text.append(action(" accept "+a.id(),"Accept"));
        p.sendSystemMessage(text.append(action(" end "+a.id(),invite?"Decline":a.active()?"End Agreement":"Withdraw")));
    }

    static Set<UUID> agreementsAtStart(ServerPlayer author) {
        var book=MaterialArchive.get(author.server).register.agreements;
        long now=author.server.overworld().getGameTime();
        return book==null?Set.of():book.active(Characters.id(author),now);
    }

    static void shareReport(ServerPlayer author,Set<UUID> atStart,String report) {
        var archive=MaterialArchive.get(author.server);
        var book=archive.register.agreements;
        if (book==null) return;
        long now=author.server.overworld().getGameTime();
        for (var person:book.recipients(Characters.id(author),atStart,now)) {
            archive.receive(person.id(),Characters.name(author)+" · "+report);
            var partner=Characters.awake(author.server,person.id());
            if (partner!=null) tell(partner,"New research report from "+Characters.name(author)+" in Diary → History.");
        }
    }

    static int list(ServerPlayer p) {
        var archive=MaterialArchive.get(p.server);
        var book=archive.register.agreements;
        if (!eligible(p) || book==null || archive.research()==null) return tell(p,"Research agreements unavailable.");
        long now=p.server.overworld().getGameTime();
        tell(p,"Research Agreements · "+TERMS);
        tell(p,"Use /exile research offer <player> near a colleague. Read reports in Ledger → Diary → History.");
        for (var a:book.list(Characters.id(p),now)) row(p,a,now);
        return 1;
    }
    private static int offer(ServerPlayer p,ServerPlayer other) {
        var archive=MaterialArchive.get(p.server);
        var book=archive.register.agreements;
        if (archive.research()==null || book==null || !eligible(p) || !eligible(other) || p.level()!=other.level()
                || p.distanceToSqr(other)>64 || !p.hasLineOfSight(other) || p==other)
            return tell(p,"Choose another visible researcher within eight blocks.");
        long now=p.server.overworld().getGameTime();
        var offer=book.offer(member(p),member(other),now);
        if (offer.isEmpty()) return tell(p,"Check existing agreements or invitation limits.");
        for (var party:List.of(p,other)) {
            tell(party,TERMS);
            row(party,offer.get(),now);
        }
        return 1;
    }
    private static int answer(ServerPlayer p,String action,String token) {
        var archive=MaterialArchive.get(p.server);
        var book=archive.register.agreements;
        if (!eligible(p) || book==null || archive.research()==null) return tell(p,"Research agreements unavailable.");
        UUID who=Characters.id(p),id;
        try { id=UUID.fromString(token); }
        catch (IllegalArgumentException invalid) { return tell(p,"Use /exile research to check invitations."); }
        long now=p.server.overworld().getGameTime();
        boolean sign=action.equals("accept");
        var result=sign?book.sign(who,id,now):book.end(who,id,now);
        if (result.isEmpty()) return tell(p,"Check the invitation, active character and four-agreement limit.");
        String status=sign?"Research agreement signed. "+TERMS:"Research agreement closed.";
        tell(p,result.get().other(who).name()+" · "+status);
        var partner=Characters.awake(p.server,result.get().other(who).id());
        if (partner!=null) tell(partner,Characters.name(p)+" · "+status);
        return 1;
    }
}
