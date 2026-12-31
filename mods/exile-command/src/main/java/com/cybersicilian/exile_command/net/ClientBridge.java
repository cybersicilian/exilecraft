package com.cybersicilian.exile_command.net;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

/** Keeps client classes out of the common payload handlers: they are only touched on a client. */
final class ClientBridge {
    private ClientBridge() {
    }

    static void open(CommandNetwork.OpenView msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.TacticalScreen.open(msg.post(), msg.range(), msg.land(), msg.planning());
    }

    static void units(CommandNetwork.Units msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.UnitBook.units(msg);
    }

    static void town(CommandNetwork.Town msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.UnitBook.town(msg);
    }

    static void alert(CommandNetwork.Alert msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.UnitBook.alert(msg);
    }

    static void squads(CommandNetwork.SquadList msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.UnitBook.squads(msg);
    }

    static void districts(DistrictNetwork.Book msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.DistrictBridge.received(msg);
    }

    static void spots(CommandNetwork.PlanSpots msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.UnitBook.spots(msg);
    }

    static void defence(DefenceView msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.UnitBook.defence(msg);
    }

    static void trade(TradeNetwork.Book msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.TradeBridge.received(msg);
    }

    static void skills(SkillNetwork.Book msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.JobsTab.received(msg);
    }

    static void catalog(WorkDirectory.Catalog msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.JobsTab.received(msg);
    }

    static void jobs(JobNetwork.Book msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.JobsTab.received(msg);
    }

    static void reading(PostingNetwork.Reading msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.CampTab.reading(msg);
    }

    static void roll(WorkDirectory.Roll msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.CampTab.roll(msg);
    }

    static void camp(CampNetwork.Book msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.CampTab.received(msg);
    }

    static void works(BuildNetwork.Works msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.WorksTab.received(msg);
    }

    static void costs(PlanCosts msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.StampTray.costs(msg);
    }

    static void stamps(StampNetwork.Book msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.StampTray.received(msg);
    }

    static void townView(TownView msg) {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.TownLayer.received(msg);
    }

    static void close() {
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_command.client.TacticalScreen.closeFromServer();
    }
}
