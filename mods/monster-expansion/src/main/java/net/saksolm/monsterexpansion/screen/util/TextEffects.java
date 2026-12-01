package net.saksolm.monsterexpansion.screen.util;

import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.saksolm.monsterexpansion.client.SplitTextShader;
import net.saksolm.monsterexpansion.client.TextFboRenderer;

public final class TextEffects {
   private static final ResourceLocation GUIDEBOOK_FONT = ResourceLocation.fromNamespaceAndPath("monsterexpansion", "guidebook_font");
   private static final Set<String> NON_LATIN_PREFIXES = Set.of(
      "ja",
      "zh",
      "ko",
      "ru",
      "uk",
      "be",
      "bg",
      "sr",
      "mk",
      "ar",
      "fa",
      "he",
      "hi",
      "bn",
      "ta",
      "te",
      "gu",
      "pa",
      "si",
      "th",
      "my",
      "km",
      "lo",
      "el",
      "ka",
      "hy",
      "am",
      "mn"
   );

   private TextEffects() {
   }

   public static boolean isLatinScript() {
      try {
         String lang = Minecraft.getInstance().options.languageCode;
         String prefix = lang.contains("_") ? lang.split("_")[0] : lang;
         return !NON_LATIN_PREFIXES.contains(prefix);
      } catch (Exception var2) {
         return true;
      }
   }

   public static Style guidebookFontStyle() {
      return isLatinScript() ? Style.EMPTY.withFont(GUIDEBOOK_FONT) : Style.EMPTY;
   }

   public static void drawSplitShadowText(GuiGraphics g, Font font, Component text, int x, int y, int topColor, int bottomColor, int brightColor, int dimColor) {
      drawSplitShadowTextInternal(g, font, text, font.width(text), 9, x, y, topColor, bottomColor, brightColor, dimColor);
   }

   public static void drawSplitShadowText(
      GuiGraphics g, Font font, FormattedCharSequence text, int x, int y, int topColor, int bottomColor, int brightColor, int dimColor
   ) {
      drawSplitShadowTextInternal(g, font, text, font.width(text), 9, x, y, topColor, bottomColor, brightColor, dimColor);
   }

   public static void drawSplitShadowText(GuiGraphics g, Font font, String text, int x, int y, int topColor, int bottomColor, int brightColor, int dimColor) {
      drawSplitShadowTextInternal(g, font, text, font.width(text), 9, x, y, topColor, bottomColor, brightColor, dimColor);
   }

   public static void drawBevelText(
      GuiGraphics g, Font font, String text, int x, int y, float splitY, int topColor, int bottomColor, int highlightColor, int shadowColor
   ) {
      drawBevelInternal(g, font, text, font.width(text), 9, x, y, splitY, topColor, bottomColor, highlightColor, shadowColor);
   }

   public static void drawBevelText(
      GuiGraphics g, Font font, Component text, int x, int y, float splitY, int topColor, int bottomColor, int highlightColor, int shadowColor
   ) {
      drawBevelInternal(g, font, text, font.width(text), 9, x, y, splitY, topColor, bottomColor, highlightColor, shadowColor);
   }

   public static void drawBevelText(
      GuiGraphics g, Font font, FormattedCharSequence text, int x, int y, float splitY, int topColor, int bottomColor, int highlightColor, int shadowColor
   ) {
      drawBevelInternal(g, font, text, font.width(text), 9, x, y, splitY, topColor, bottomColor, highlightColor, shadowColor);
   }

   public static void drawBevelText(GuiGraphics g, Font font, String text, int x, int y, int topColor, int bottomColor, int highlightColor, int shadowColor) {
      drawBevelText(g, font, text, x, y, 0.5F, topColor, bottomColor, highlightColor, shadowColor);
   }

   public static void drawBevelText(GuiGraphics g, Font font, Component text, int x, int y, int topColor, int bottomColor, int highlightColor, int shadowColor) {
      drawBevelText(g, font, text, x, y, 0.5F, topColor, bottomColor, highlightColor, shadowColor);
   }

   public static void drawBevelText(
      GuiGraphics g, Font font, FormattedCharSequence text, int x, int y, int topColor, int bottomColor, int highlightColor, int shadowColor
   ) {
      drawBevelText(g, font, text, x, y, 0.5F, topColor, bottomColor, highlightColor, shadowColor);
   }

   public static void drawSplitText(GuiGraphics g, Font font, String text, int x, int y, int topColor, int bottomColor) {
      drawSplitTextScissor(g, font, text, font.width(text), 9, x, y, topColor, bottomColor);
   }

   public static void drawSplitText(GuiGraphics g, Font font, Component text, int x, int y, int topColor, int bottomColor) {
      drawSplitTextScissor(g, font, text, font.width(text), 9, x, y, topColor, bottomColor);
   }

   public static void drawSplitText(GuiGraphics g, Font font, FormattedCharSequence text, int x, int y, int topColor, int bottomColor) {
      drawSplitTextScissor(g, font, text, font.width(text), 9, x, y, topColor, bottomColor);
   }

   private static void drawSplitShadowTextInternal(
      GuiGraphics g, Font font, Object text, int textWidth, int lineHeight, int x, int y, int topColor, int bottomColor, int brightColor, int dimColor
   ) {
      drawText(g, font, text, x, y - 1, brightColor);
      drawText(g, font, text, x, y + 1, dimColor);
      drawSplitTextScissor(g, font, text, textWidth, lineHeight, x, y, topColor, bottomColor);
   }

   private static void drawSplitTextScissor(GuiGraphics g, Font font, Object text, int textWidth, int lineHeight, int x, int y, int topColor, int bottomColor) {
      int halfY = y + lineHeight / 2;
      g.enableScissor(x - 2, y - 8, x + textWidth + 2, halfY);
      drawText(g, font, text, x, y, topColor);
      g.disableScissor();
      g.enableScissor(x - 2, halfY, x + textWidth + 2, y + lineHeight + 1);
      drawText(g, font, text, x, y, bottomColor);
      g.disableScissor();
   }

   private static void drawText(GuiGraphics g, Font font, Object text, int x, int y, int color) {
      if (text instanceof Component c) {
         g.drawString(font, c, x, y, color, false);
      } else if (text instanceof FormattedCharSequence s) {
         g.drawString(font, s, x, y, color, false);
      } else if (text instanceof String s) {
         g.drawString(font, s, x, y, color, false);
      }
   }

   private static void drawBevelInternal(
      GuiGraphics g,
      Font font,
      Object text,
      int textWidth,
      int lineHeight,
      int x,
      int y,
      float splitY,
      int topColor,
      int bottomColor,
      int highlightColor,
      int shadowColor
   ) {
      if (SplitTextShader.BEVEL_INSTANCE == null) {
         drawSplitShadowTextInternal(g, font, text, textWidth, lineHeight, x, y, topColor, bottomColor, highlightColor, shadowColor);
      } else if (!isLatinScript()) {
         drawSplitShadowTextInternal(g, font, text, textWidth, lineHeight, x, y, topColor, bottomColor, highlightColor, shadowColor);
      } else {
         int fboW = textWidth + 2;
         int fboH = lineHeight + 10;
         float adjustedSplit = (8.0F + splitY * (float)lineHeight) / (float)fboH;
         int texId = renderToFboForType(font, text, fboW, fboH, 8);
         SplitTextShader.setBevelUniforms(adjustedSplit, topColor, bottomColor, highlightColor, shadowColor);
         TextFboRenderer.blitWithBevelShader(texId, (float)(x - 1), (float)(y - 8), (float)fboW, (float)fboH, g.pose());
      }
   }

   private static int renderToFboForType(Font font, Object text, int fboW, int fboH, int textY) {
      if (text instanceof Component c) {
         return TextFboRenderer.renderToFbo(font, c.getVisualOrderText(), -1, fboW, fboH, 1, textY);
      } else {
         return text instanceof FormattedCharSequence seq
            ? TextFboRenderer.renderToFbo(font, seq, -1, fboW, fboH, 1, textY)
            : TextFboRenderer.renderToFbo(font, (String)text, -1, fboW, fboH, 1, textY);
      }
   }
}
