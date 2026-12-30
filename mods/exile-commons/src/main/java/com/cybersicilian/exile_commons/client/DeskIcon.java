package com.cybersicilian.exile_commons.client;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** The Ledger, its professions and existing perks supply all the artwork.
 * tools/finance/desk_art.py checks the Explorer's copy against these exact
 * sprites. Codes come from the public register or a local form, never prose. */
enum DeskIcon {
    STOCKS("perk/trade/investor","SHARES DIVIDEND"),
    OPTIONS("perk/trade/barter","CALL PUT SWAP EXCHANGE"),
    CONTRACTS("perk/forgery/trade_writ","BOND CONVERTIBLE MY_DEEDS"),
    PORTFOLIO("perk/trade/ledger_keeping","POSITIONS"),
    ORDERS("perk/middle_management/memo","OFFERS OFFICE"),
    DATE("ledger/diary/date","EXPIRY"),
    VAULT("perk/hoarding/jealous","DEPOSIT"),
    RECEIPTS("perk/tax_evasion/receipt","DEBT LOAN"),
    RISK("ledger/diary/ready","MARGIN RUN DEFAULT"),
    ESTATES("perk/tax_evasion/bankruptcy","LIQUIDATED RECEIVER"),
    NEWS("perk/caravaneering/road_news","DISPATCH"),
    RETURNS("perk/trade/tally_stick","SHORT"),
    QUILL("ledger/diary/quill","SIGN"),
    POST("perk/trade/patron","CREDIT INVITE"),
    HIRED("perk/middle_management/team_building","RECRUIT STAFF WAGES COOP"),
    GOODS("perk/trade/job_lot","INDEX STOCK DELIVER"),
    SHOP("perk/trade/pitch_a_stall","SPONSOR"),
    WORKSHOP("background/smith_s_apprentice","INGOTS EVENING"),
    FACTORY("background/field_engineer","TOOLS EXPANSION EXPAND"),
    TRADER("perk/trade/caravans","TRADE FORWARD FUTURE FREIGHT"),
    VENTURE("ledger/harm/blades","WRIT SALVAGE HUNT"),
    HOARD("perk/hoarding/hoard_glare","SOVEREIGN"),
    BANK("background/cloistered","BRANCH BRIDGE"),
    FUND("perk/hoarding/just_in_case","SAVINGS WITHDRAW"),
    INSURER("perk/trade/guild_ties","COVER POLICY CALAMITY CLAIM"),
    BROKER("perk/trade/hard_bargain","BOND_SALES"),
    CORPORATION("perk/middle_management/hostile_takeover","MERGER ELECTION"),
    GROUND("ledger/skill/property","MORTGAGE"),
    ORE("ledger/skill/mining","STONE"),
    TIMBER("ledger/skill/logging","LOGS PLANKS WOOD"),
    GRAIN("ledger/skill/farming",""),
    MEALS("ledger/skill/cooking",""),
    PRODUCE("ledger/skill/gardening",""),
    FISH("ledger/skill/fishing",""),
    CLOTH("ledger/skill/tailoring","WOOL"),
    GEMS("ledger/skill/gemcutting","GEM");

    private final ResourceLocation sprite;
    private final String codes;
    DeskIcon(String path,String codes) {
        sprite=ResourceLocation.fromNamespaceAndPath("exile_core",path);
        this.codes=codes;
    }
    private static final Map<String,DeskIcon> LOOKUP=new HashMap<>();
    static {
        for(var icon:values()) {
            if(LOOKUP.put(icon.name(),icon)!=null) throw new IllegalStateException(icon.name());
            for(String code:icon.codes.split(" ")) if(!code.isEmpty() && LOOKUP.put(code,icon)!=null) throw new IllegalStateException(code);
        }
    }
    static DeskIcon of(String code,DeskIcon fallback) {
        return LOOKUP.getOrDefault(code.toUpperCase(Locale.ROOT),fallback);
    }
    static DeskIcon ticket(String verb) {
        String[] words=verb.split(" ",3);
        String key=words[0].equals("offer")?words[1]:words[0];
        return of(key,CONTRACTS);
    }
    void paint(GuiGraphics page,int x,int y) { paint(page,x,y,16); }
    void paint(GuiGraphics page,int x,int y,int size) { page.blitSprite(sprite,x,y,size,size); }
}
