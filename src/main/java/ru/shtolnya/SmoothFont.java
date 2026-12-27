package ru.shtolnya;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

public class SmoothFont {
    private static final String CHARS =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz" +
            "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯабвгдеёжзийклмнопрстуфхцчшщъыьэюя" +
            "0123456789 .,!?-+*/=()[]{}:;_<>|@#$%^&\"'~`\\";

    private final Map<Character, Glyph> glyphs = new HashMap<>();
    private Identifier texId;
    private int texW, texH;
    private final int fontHeight;

    private static class Glyph {
        final int x, y, w, h;
        Glyph(int x, int y, int w, int h) {
            this.x = x; this.y = y; this.w = w; this.h = h;
        }
    }

    public SmoothFont(int size, boolean bold) {
        int scale = 2;
        Font font = new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, size * scale);

        BufferedImage tmp = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gTmp = tmp.createGraphics();
        gTmp.setFont(font);
        FontMetrics fm = gTmp.getFontMetrics();
        int lineH = fm.getHeight() + 4;
        this.fontHeight = lineH / scale;

        int curX = 4, curY = 4, maxW = 1024;
        for (int i = 0; i < CHARS.length(); i++) {
            char c = CHARS.charAt(i);
            int cw = fm.charWidth(c) + 4;
            if (curX + cw >= maxW) {
                curX = 4;
                curY += lineH + 4;
            }
            glyphs.put(c, new Glyph(curX, curY, cw, lineH));
            curX += cw + 4;
        }
        gTmp.dispose();

        texW = maxW;
        texH = curY + lineH + 8;

        BufferedImage atlas = new BufferedImage(texW, texH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = atlas.createGraphics();
        g.setFont(font);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setColor(Color.WHITE);

        for (Map.Entry<Character, Glyph> entry : glyphs.entrySet()) {
            Glyph gl = entry.getValue();
            g.drawString(String.valueOf(entry.getKey()), gl.x + 2, gl.y + fm.getAscent() + 2);
        }
        g.dispose();

        NativeImage nativeImg = new NativeImage(NativeImage.Format.RGBA, texW, texH, false);
        for (int y = 0; y < texH; y++) {
            for (int x = 0; x < texW; x++) {
                int argb = atlas.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                int r = (argb >> 16) & 0xFF;
                int gr = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                nativeImg.setPixelColor(x, y, (a << 24) | (b << 16) | (gr << 8) | r);
            }
        }
        NativeImageBackedTexture tex = new NativeImageBackedTexture(nativeImg);
        texId = MinecraftClient.getInstance().getTextureManager().registerDynamicTexture("shtolnya_font", tex);
    }
    public int getWidth(String text) {
        if (text == null || text.isEmpty()) return 0;
        float w = 0;
        for (int i = 0; i < text.length(); i++) {
            Glyph g = glyphs.getOrDefault(text.charAt(i), glyphs.get(' '));
            if (g != null) w += (g.w - 4) / 2f;
        }
        return (int) Math.ceil(w);
    }

    public int getHeight() {
        return fontHeight;
    }

    public String trimToWidth(String text, int maxWidth) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (getWidth(sb.toString() + text.charAt(i)) > maxWidth) break;
            sb.append(text.charAt(i));
        }
        return sb.toString();
    }

    public void draw(MatrixStack ms, String text, float x, float y, int color) {
        if (text == null || text.isEmpty()) return;
        float a = ((color >>> 24) & 0xFF) / 255f;
        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >> 8) & 0xFF) / 255f;
        float b = (color & 0xFF) / 255f;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableTexture();
        MinecraftClient.getInstance().getTextureManager().bindTexture(texId);

        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        Matrix4f mat = ms.peek().getModel();

        buf.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR_TEXTURE);
        float curX = x;
        for (int i = 0; i < text.length(); i++) {
            Glyph gl = glyphs.getOrDefault(text.charAt(i), glyphs.get(' '));
            if (gl == null) continue;
            float w = gl.w / 2f;
            float h = gl.h / 2f;
            float u0 = gl.x / (float) texW;
            float v0 = gl.y / (float) texH;
            float u1 = (gl.x + gl.w) / (float) texW;
            float v1 = (gl.y + gl.h) / (float) texH;

            buf.vertex(mat, curX, y + h, 0).color(r, g, b, a).texture(u0, v1).next();
            buf.vertex(mat, curX + w, y + h, 0).color(r, g, b, a).texture(u1, v1).next();
            buf.vertex(mat, curX + w, y, 0).color(r, g, b, a).texture(u1, v0).next();
            buf.vertex(mat, curX, y, 0).color(r, g, b, a).texture(u0, v0).next();

            curX += (gl.w - 4) / 2f;
        }
        tess.draw();
        RenderSystem.disableBlend();
    }
}
