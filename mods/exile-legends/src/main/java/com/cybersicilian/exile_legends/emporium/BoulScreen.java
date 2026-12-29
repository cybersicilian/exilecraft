package com.cybersicilian.exile_legends.emporium;

import java.util.List;
import com.cybersicilian.exile_core.purse.BeadText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/** One page per live quote. A new quote never inherits a pending confirmation. */
final class BoulScreen extends Screen {
    private static final int INK = 0xff372319, RED = 0xff832e28, GOLD = 0xffd3a66a;
    private BoulMarket.Page page;
    private boolean surgery() { return page.focus()==BoulMarket.SURGERY || page.focus()==BoulMarket.AFTERCARE; }
    private int chosen, left, top, w, h, offset, rows;
    private static final net.minecraft.resources.ResourceLocation PAPER =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_legends","textures/gui/boul_parchment.png");
    private boolean contract, confirming, waiting;
    private String receipt;
    private String tender;
    private Button previous, next;
    private int leaf, dwell;
    private int continuations() { return Math.max(0,(lines.size()-1)/rows); }
    private int lastPage() { return contract ? BoulContract.PAGES.size()-1 : continuations(); }
    private void openBook() {
        contract = true;
        leaf = BoulContract.complete(page.read()) ? 0 : page.read().nextClearBit(0);
        dwell = offset = 0;
    }

    private void composePage() {
        lines = font.split(BoulTag.written(page,chosen,true,BoulContract.PAGES.get(leaf)), w-48);
        offset = Math.min(offset,continuations()*rows);
    }
    private void pages(int y) {
        offset = Math.min(offset, lastPage()*rows);
        previous = addRenderableWidget(new InkButton(Button.builder(Component.literal("‹"),b -> scroll(-1))
                .bounds(width/2-44,y,20,20).createNarration(i -> Component.literal("Previous Page"))));
        next = addRenderableWidget(new InkButton(Button.builder(Component.literal("›"),b -> scroll(1))
                .bounds(width/2+24,y,20,20).createNarration(i -> Component.literal("Next Page"))));
        scroll(0);
    }

    /** Same focus, narration and activation behaviour as a native button. */
    private static final class InkButton extends Button {
        InkButton(Button.Builder builder) { super(builder); }
        @Override public void renderWidget(GuiGraphics g, int mx, int my, float dt) {
            int x=getX(), y=getY(), w=getWidth(), h=getHeight();
            boolean focus=active && isHoveredOrFocused();
            String text=getMessage().getString();
            boolean lot=text.isEmpty();
            boolean forward=text.startsWith("Read") || text.startsWith("Review") || text.endsWith("Buy") || text.endsWith("Pay");
            int fill = !active ? 0xffa57e5b : lot ? 0xff4d3232 : forward ? 0xff782231 : 0xff422336;
            int edge = focus ? 0xffffe591 : active ? 0xffd2a45d : 0xffb59870;
            if (focus) g.renderOutline(x-1,y-1,w+2,h+2,0xff592729);
            g.fill(x+2,y,x+w-2,y+h,INK);
            g.fill(x,y+2,x+w,y+h-2,INK);
            g.fill(x+1,y+2,x+w-1,y+h-2,edge);
            g.fill(x+2,y+1,x+w-2,y+h-1,edge);
            g.fill(x+2,y+3,x+w-2,y+h-3,focus ? 0xff9e4431 : fill);
            g.fill(x+3,y+2,x+w-3,y+h-2,focus ? 0xff9e4431 : fill);
            if (lot) return;
            var font=Minecraft.getInstance().font;
            if (w > font.width(text)+34) for (int pin : new int[]{x+8,x+w-9}) {
                g.fill(pin-2,y+9,pin+3,y+10,edge);
                g.fill(pin,y+7,pin+1,y+12,edge);
            }
            g.drawString(font,text,x+(w-font.width(text))/2,y+6,active ? 0xffffe9b9 : 0xff634635,false);
        }
    }

    private List<FormattedCharSequence> lines = List.of();
    private static BoulMarket.Page labels;

    static void receive(BoulMarket.Page incoming) {
        var mc = Minecraft.getInstance();
        if (incoming.focus()==BoulMarket.SURGERY || incoming.focus()==BoulMarket.AFTERCARE) {
            mc.setScreen(new BoulScreen(incoming));
            return;
        }
        labels = incoming;
        if (mc.screen instanceof BoulScreen screen) {
            if (incoming.focus() == BoulMarket.RECEIPT) screen.receipt = incoming.notice();
            boolean reading = screen.receipt != null || screen.contract && screen.chosen < incoming.cards().size()
                    && incoming.cards().get(screen.chosen).label().equals(screen.card().label())
                    && incoming.cards().get(screen.chosen).available();
            screen.page = incoming;
            if (reading) {
                if (screen.receipt != null) screen.reset();
                else screen.rebuildWidgets();
                return;
            }
            screen.reset();
        } else if (incoming.focus() >= -1 || incoming.focus() == BoulMarket.RECEIPT) mc.setScreen(new BoulScreen(incoming));
    }

    static BoulMarket.Page labels() { return labels; }
    static void clear() { labels = null; }

    BoulScreen(BoulMarket.Page page) {
        super(Component.literal("Rhev Boul’s Emporium"));
        this.page = page;
        if (page.focus() == BoulMarket.RECEIPT || page.focus()==BoulMarket.AFTERCARE) receipt = page.notice();
        chosen = Math.max(0, page.focus());
        if (surgery() && receipt==null && !card().available() && page.cards().size()>1) chosen=1;
    }

    private BoulMarket.Card card() { return page.cards().get(chosen); }
    private void reset() {
        waiting = contract = confirming = false;
        offset = 0;
        chosen = Math.min(chosen, Math.max(0, page.cards().size()-1));
        rebuildWidgets();
    }

    private Button button(String text, int x, int y, int width, Runnable action) {
        return addRenderableWidget(new InkButton(Button.builder(Component.literal(text), b -> action.run())
                .bounds(x, y, width, 20)));
    }

    @Override protected void init() {
        w = Math.min(464, width - 12);
        h = Math.min(contract ? 322 : 241, height - 12);
        left = (width - w)/2;
        top = (height - h)/2;
        rows = Math.max(2, (h - 130) / 11);
        int y = top + h - 39;
        previous = next = null;
        if (receipt != null) {
            String body = receipt;
            tender = null;
            int paid = receipt.lastIndexOf("\n\nPaid ");
            if (surgery() && paid>=0 && receipt.endsWith(".")) {
                String line = receipt.substring(paid+2,receipt.length()-1);
                if (line.chars().anyMatch(ch -> BeadText.isIcon((char) ch)) && font.width(line)*1.5F < w-74) {
                    tender = line;
                    body = receipt.substring(0,paid);
                    rows = Math.max(1,rows-3);
                }
            }
            lines = font.split(Component.literal(body),w-46);
            if (!surgery()) button("Back to Cases",left+18,y,96,() -> { receipt=null; reset(); });
            button("Leave",left+w-99,y,81,this::onClose);
            if (lastPage()>0) pages(y);
            return;
        }
        if (page.cards().isEmpty()) {
            button("Close", left + 8, y, w - 16, this::onClose);
            return;
        }
        var c = card();
        int back = Math.min(93,(w-155)/2), proceed = Math.min(131,(w-136)/2);
        button(contract || confirming ? "Back" : "Leave",left+17,y,back,() -> {
            if (contract || confirming) reset(); else onClose();
        });
        int right = left+w-17-proceed;
        if (!contract && !confirming) {
            if (page.signed()) button("Contract",width/2-50,y,87,() -> {openBook(); rebuildWidgets();});
            button(page.signed() ? "Review Offer" : "Read Contract",right,y,proceed,() -> {
                if (!page.signed()) openBook(); else confirming=true; offset = 0; rebuildWidgets();
            }).active = c.available() || !page.signed();
        } else if (contract) {
            button(page.signed() ? "Return to Offer" : "Review Terms",right,y,proceed,() -> {
                contract = false; confirming = !page.signed(); offset = 0; rebuildWidgets();
            }).active = page.signed() || c.available();
        } else {
            button(surgery() ? (page.signed() ? "Confirm & Pay" : "Sign & Pay") : page.signed() ? "Accept & Buy" : "Sign & Buy",right,y,proceed,this::buy)
                    .active = c.available() && !waiting;
        }
        if (!contract && !confirming) {
            int size = Math.min(23,(w-36)/Math.max(1, Math.min(14,page.cards().size())));
            int start = chosen / 14 * 14;
            for (int i = start; i < Math.min(start+14, page.cards().size()); i++) {
                final int slot = i;
                var lot = page.cards().get(i);
                addRenderableWidget(new InkButton(new Button.Builder(Component.empty(), b -> { chosen=slot; reset(); })
                        .bounds(width/2 - size*Math.min(14,page.cards().size()-start)/2 + (i-start)*size,top+33,size-1,20)
                        .createNarration(ignored -> lot.item().getHoverName().copy().append(" " + BoulTag.read(page,slot,true).getString()))
                        ));
            }
        }
        String details = c.consequence() + "\n\n" + (c.snag().isEmpty() ? "No extra defect." : c.snag())
                + "\n\n“" + c.pitch() + "”";
        if (surgery()) details = c.consequence() + "\n\n“" + c.pitch() + "”";
        else if (confirming) details = "You receive " + c.item().getCount() + " × " + c.item().getHoverName().getString()
                + ". This deal cannot be undone.\n\n" + details;
        if (contract) composePage();
        else lines = confirming ? font.split(BoulTag.written(page,chosen,true,details), w-48) : List.of();
        if (lastPage()>0) pages(y);
    }

    private void buy() {
        if (waiting || !card().available() || !confirming) return;
        waiting = true;
        PacketDistributor.sendToServer(new BoulMarket.Buy(page.ticket(), chosen, !page.signed()));
        rebuildWidgets();
    }

    @Override public void render(GuiGraphics g, int mx, int my, float dt) {
        g.fill(0,0,width,height,0x800f0b15);
        g.blit(PAPER,left-5,top-5,w+10,h+10,0,0,256,192,256,192);
        String heading = receipt != null ? (surgery() ? "Surgical Record" : "Receipt of Sale") : contract ? "Release of Liability"
                : confirming ? "Final Terms" : surgery() ? "Meatboy’s Meat Lab" : title.getString();
        g.drawString(font,heading,(width-font.width(heading))/2,top+16,INK,false);
        for (var widget : renderables) widget.render(g,mx,my,dt);
        if (page.cards().isEmpty()) return;
        var c = card();
        int hovered = -1;
        if (receipt != null) {
            String note = surgery() ? "Meatboy  •  Outpatients" : "Paid in Full  •  All Sales Final";
            g.drawString(font,note,(width-font.width(note))/2,top+41,RED,false);
            if (tender!=null) drawPayment(g);
        } else if (!contract && !confirming) {
            int size = Math.min(23,(w-36)/Math.max(1, Math.min(14,page.cards().size())));
            int start = chosen / 14 * 14;
            for (int i=start; i<Math.min(start+14,page.cards().size()); i++) {
                int x=width/2 - size*Math.min(14,page.cards().size()-start)/2 + (i-start)*size, y=top+33;
                var lot=page.cards().get(i);
                g.renderItem(lot.item(),x+(size-16)/2,y+2);
                if (!lot.available()) g.fill(x,y,x+size,y+20,0xad332526);
                if (i==chosen) g.renderOutline(x,y,size,20,0xffffc040);
                if (mx>=x && mx<x+size && my>=y && my<y+20) hovered=i;
            }
        } else {
            String subtitle = contract ? "Boul & Boul · Solicitors to Themselves" : "Read Before Signing";
            g.drawString(font,subtitle,(width-font.width(subtitle))/2,top+30,RED,false);
        }
        if (receipt == null && !contract && !confirming) {
            inspect(g,c);
            if (hovered>=0) g.renderTooltip(font,page.cards().get(hovered).item().getHoverName(),mx,my);
            return;
        }
        if (receipt == null) {
            String item = (c.item().getCount()>1 ? c.item().getCount()+" × " : "") + c.item().getHoverName().getString();
            g.drawString(font,font.plainSubstrByWidth(item,w-68),left+20,top+44,INK,false);
            var ink = BoulTag.read(page,chosen,true);
            var price = font.split(ink,w-54);
            for (int i=0; i<Math.min(2,price.size()); i++) g.drawString(font,beads(price.get(i)),left+20,top+54+10*i,RED,false);
        }
        g.fill(left+10,top+71,left+w-10,top+72,0xffbb8d57);
        for(int i=0; i<rows && i+offset<lines.size(); i++)
            g.drawString(font,beads(lines.get(i+offset)),left+20,top+80+i*11,INK,false);
        if (contract) {
            int ink = page.read().get(leaf) ? 36 : Math.min(36,dwell*36/20);
            g.fill(width/2-18,top+h-22,width/2+18,top+h-21,0xffb78c5c);
            g.fill(width/2-18,top+h-22,width/2-18+ink,top+h-21,RED);
        }
        String foot = waiting ? "…" : lastPage()>0 ? ((contract ? leaf : offset/rows)+1) + "/" + (lastPage()+1)
                : receipt != null && w>370 ? "Witnessed by the fish." : "";
        g.drawString(font,foot,(width-font.width(foot))/2,top+h-33,RED,false);
    }

    // Glyphs in the default bitmap font are multiplied by the text colour. Give only the beads white ink.
    private static FormattedCharSequence beads(FormattedCharSequence line) {
        return sink -> line.accept((index, style, code) -> sink.accept(index,
                code<=Character.MAX_VALUE && BeadText.isIcon((char) code) ? style.withColor(0xffffff) : style,code));
    }

    private void drawPayment(GuiGraphics g) {
        int half=(int)(font.width(tender)*.75F)+17, cx=width/2, cy=top+h-69;
        g.fill(cx-half-2,cy-14,cx+half+2,cy+14,INK);
        g.fill(cx-half,cy-12,cx+half,cy+12,0xff422336);
        g.renderOutline(cx-half,cy-12,half*2,24,GOLD);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(cx,cy,0);
        pose.scale(1.5F,1.5F,1);
        g.drawString(font,tender,-font.width(tender)/2,-4,0xffffffff,false);
        pose.popPose();
    }

    private void inspect(GuiGraphics g, BoulMarket.Card c) {
        int x = left+20, y = top+58, rw = w-40, rh = h-106;
        int tag = x + rw/3;
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x + rw/6, y + rh/2, 0);
        float size = Math.min(5,Math.min(rw/64f,rh/22f));
        pose.scale(size,size,1);
        g.renderItem(c.item(),-8,-8);
        pose.popPose();
        String name = (c.item().getCount()>1 ? c.item().getCount()+" × " : "") + c.item().getHoverName().getString();
        int centre = (x+rw+tag)/2;
        int tw = x+rw-tag;
        g.fill(tag,y+5,x+rw,y+rh-5,0xff402132);
        g.renderOutline(tag+2,y+7,tw-4,rh-14,GOLD);
        g.fill(tag+5,y+rh/2-4,tag+13,y+rh/2+4,GOLD);
        g.fill(tag+7,y+rh/2-2,tag+11,y+rh/2+2,INK);
        g.fill(tag-rw/13,y+rh/2-1,tag+9,y+rh/2+1,0xffbb894a);
        g.drawCenteredString(font,font.plainSubstrByWidth(name,tw-26),centre,y+14,0xffffe6ad);
        Component ink = BoulTag.read(page,chosen,true);
        float zoom = tw > 245 && rh > 108 ? 1.7f : 1;
        var written = font.split(ink,(int)((tw-38)/zoom));
        pose.pushPose();
        pose.translate(centre,y+rh/2+5,0);
        pose.scale(zoom,zoom,1);
        for (int i=0; i<written.size(); i++) {
            var line = written.get(i);
            g.drawString(font,line,-font.width(line)/2,10*i-5*written.size(),0xffffefc2,false);
        }
        pose.popPose();
        if (page.focus()!=BoulMarket.RECEIPT && !page.notice().isBlank())
            g.drawString(font,font.plainSubstrByWidth(page.notice(),w-42),left+20,top+h-50,RED,false);
    }

    @Override public Component getNarrationMessage() {
        return receipt == null ? super.getNarrationMessage()
                : Component.literal(BeadText.readable(receipt));
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() {
        if (minecraft.level == null || minecraft.level.dimension() != EmporiumRoom.DIMENSION) { onClose(); return; }
        if (contract && minecraft.isWindowActive() && offset/rows == continuations()
                && !page.read().get(leaf) && ++dwell >= 20 && BoulContract.record(page.read(),leaf)) {
            PacketDistributor.sendToServer(new FinePrint.Read(page.ticket(),leaf));
        }
    }
    private void scroll(int pages) {
        if (previous == null) return;
        int target = offset/rows + pages;
        if (contract && (target < 0 && leaf > 0 || target > continuations() && leaf < lastPage())) {
            leaf += Integer.signum(pages);
            dwell = offset = 0;
            composePage();
            if (target<0) offset = continuations()*rows;
        } else offset = rows*Math.max(0,Math.min(target,continuations()));
        previous.active = offset > 0 || contract && leaf > 0;
        next.active = offset/rows < continuations() || contract && leaf < lastPage();
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        scroll(-(int)Math.signum(vertical)); return true;
    }
    @Override public boolean keyPressed(int key,int code,int mods) {
        if (contract && (key==268 || key==269)) {
            leaf = key==268 ? 0 : lastPage();
            dwell = offset = 0;
            composePage();
            scroll(0);
            return true;
        }
        if (key==266 || key==267) { scroll(key==266 ? -1 : 1); return true; }
        if ((key==263 || key==262) && previous!=null) { scroll(key==263 ? -1 : 1); return true; }
        if ((key==263 || key==262) && receipt == null && !contract && !confirming && !page.cards().isEmpty()) {
            chosen=Math.floorMod(chosen+(key==263?-1:1),page.cards().size()); reset(); return true;
        }
        if(key==256 && (contract||confirming)) { reset(); return true; }
        return super.keyPressed(key,code,mods);
    }
}
