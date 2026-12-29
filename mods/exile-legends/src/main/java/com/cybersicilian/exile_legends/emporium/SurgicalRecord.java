package com.cybersicilian.exile_legends.emporium;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/** The unredacted copy issued after settlement. Dimensions are in scaled GUI pixels. */
final class SurgicalRecord {
    private static final ResourceLocation PAPER=asset("surgical_record"), PLATES=asset("specimen_plates");
    private static final int INK=0xff452732, WINE=0xff892c39, GREEN=0xff164941, GOLD=0xffb57942, CREAM=0xffffeab9;
    private static ResourceLocation asset(String name) {
        return ResourceLocation.fromNamespaceAndPath("exile_legends","textures/gui/"+name+".png");
    }

    private final Font font;
    private final String number, title, payment;
    private final int size, width, height, left, top, plate, textX, textWidth;
    private final boolean complete;
    private final List<FormattedCharSequence> body=new ArrayList<>();
    private final int note;
    private final String footer;
    private final List<FormattedCharSequence> heading;
    private final int capacity;

    SurgicalRecord(BoulMarket.Page page,Font font,int x,int y,int width,int height) {
        this.font=font;
        this.width=width;
        this.height=height;
        left=x;
        top=y;
        number=page.ticket().toString().substring(0,6).toUpperCase(Locale.ROOT);
        complete=!page.cards().isEmpty();
        var card=complete ? page.cards().getFirst() : null;
        title=complete ? card.item().getHoverName().getString() : "Procedure Cancelled";
        payment=complete ? card.label() : "No Payment Taken";
        plate=complete ? index(card.snag()) : 15;
        size=Math.min(110,Math.min(width/4,height-142));
        textX=x+size+46;
        textWidth=width-size-76;
        body.addAll(font.split(Component.literal(complete ? card.consequence() : page.notice()),textWidth));
        var quip=complete
                ? font.split(Component.literal("“"+card.pitch()+"”").withStyle(net.minecraft.ChatFormatting.ITALIC),textWidth)
                : List.<FormattedCharSequence>of();
        heading=font.split(Component.literal(title).withStyle(net.minecraft.ChatFormatting.BOLD),textWidth);
        capacity=Math.max(1,(height-68-58-7-18-(heading.size()>1 ? 21 : 13))/11);
        int space=body.size()+quip.size()>capacity ? width/2-76 : width/2-5;
        String amount=payment.startsWith("Paid ") && font.width(payment)>space-12 ? payment.substring(5) : payment;
        boolean shortBill=payment.startsWith("Paid ") || !complete || font.width(amount)<=space-12;
        footer=shortBill ? amount : "Paid in Kind";
        if (!shortBill) body.addAll(font.split(Component.literal(payment),textWidth));

        // Keep the surgeon’s note together when there is room on a fresh page.
        if (quip.size()<=capacity && body.size()%capacity+quip.size()>capacity) {
            while (body.size()%capacity!=0) body.add(FormattedCharSequence.EMPTY);
        }
        note=body.size();
        body.addAll(quip);
    }

    static int index(String plate) {
        return switch (plate) {
            case "EYE" -> 0;
            case "CLAIM" -> 1;
            case "GRAVE" -> 2;
            case "HUNGER" -> 3;
            case "GALE" -> 4;
            case "ORBIT" -> 5;
            case "SPORE" -> 6;
            case "EMBER" -> 7;
            case "COIL" -> 8;
            case "RING" -> 9;
            case "KRAKENI" -> 10;
            case "CARCINI" -> 11;
            case "RANARI" -> 12;
            case "MERROW" -> 13;
            case "GEAR" -> 14;
            case "ARM" -> 16;
            case "LEG" -> 17;
            default -> 15;
        };
    }

    List<FormattedCharSequence> lines() { return List.copyOf(body); }
    int rows() { return capacity; }

    private void centre(GuiGraphics g,String text,int cx,int y,int color,float zoom) {
        var pose=g.pose();
        pose.pushPose();
        pose.translate(cx,y,0);
        pose.scale(zoom,zoom,1);
        g.drawString(font,text,-font.width(text)/2,0,color,false);
        pose.popPose();
    }

    void render(GuiGraphics g,int offset,int pages) {
        int cx=left+width/2, bottom=top+height, px=left+28, py=top+65;
        g.blit(PAPER,left,top,width,height,0,0,480,280,480,280);
        int hy=top+height*34/280;
        centre(g,"Surgical Record",cx,hy-5,CREAM,width>375 ? 1.35f : 1.12f);
        int head=top+height*49/280+4;
        centre(g,"Meatboy’s Meat Lab",cx,head,GREEN,1);
        int start=top+68;
        g.blit(PLATES,px,py,size,size,plate%4*96,plate/4*96,96,96,384,480);
        int col=px+size/2;
        centre(g,"No. "+number,col,py+size+6,WINE,1);
        int divider=bottom-58;
        g.fill(textX-9,start-2,textX-8,divider-6,0xffbd8650);

        for (int i=0;i<Math.min(2,heading.size());i++) g.drawString(font,heading.get(i),textX,start+i*10,WINE,false);
        int line=start+(heading.size()>1 ? 21 : 13);
        g.fill(textX,line,textX+textWidth,line+1,GOLD);
        g.fill(textX,line,textX+24,line+2,WINE);
        int y=line+7;
        for (int i=offset;i<Math.min(body.size(),offset+rows());i++) {
            if (i==note && complete) {
                int bottomOfNote=divider-9-11*(Math.min(body.size(),offset+rows())-i)-15;
                y=Math.max(y,Math.min(y+23,bottomOfNote));
                g.drawString(font,"Meatboy’s Note",textX,y+3,GREEN,false);
                int rule=textX+font.width("Meatboy’s Note")+6;
                g.fill(rule,y+6,textX+textWidth,y+7,0xffb79869);
                g.fill(rule,y+5,rule+3,y+8,GREEN);
                y+=15;
            }
            g.drawString(font,body.get(i),textX,y,i>=note ? GREEN : INK,false);
            y+=11;
        }
        g.fill(left+26,divider,left+width-26,divider+1,GOLD);
        g.fill(left+27,divider+2,left+width-27,divider+3,0xffe2b370);
        int by=bottom-45;
        String bill=footer;
        int bw=Math.min(width/2-5,font.width(bill)+12);
        if (pages>1) bw=Math.min(bw,width/2-76);
        if (!complete && font.width(bill)>bw-6) bill="No Fee";
        float scale=Math.min(1f,(bw-6f)/Math.max(1,font.width(bill)));
        g.fill(left+26,by,left+26+bw,by+20,INK);
        g.renderOutline(left+27,by+1,bw-2,18,0xffdda254);
        centre(g,bill,left+26+bw/2,by+6,0xffffffff,scale);
        if (pages>1) centre(g,(offset/rows()+1)+"/"+pages,cx,by+6,WINE,1);
        else if (width>385 && bw<width/2-79) centre(g,"Witnessed by the fish",cx,by+6,WINE,1);
    }
}
