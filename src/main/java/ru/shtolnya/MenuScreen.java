package ru.shtolnya;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;
import net.minecraft.util.math.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;

public class MenuScreen extends Screen {
    private static final int HEAD = 28, RADIUS = 9, MIN_W = 300, MIN_H = 180;
    private static final int BG = 0xF2121215, PANEL = 0xFF1B1B20, HOVER = 0xFF26262E,
            TEXT = 0xFFF2F2F5, MUTED = 0xFF8E8E9A, OFF = 0xFF383842;

    private static final String[] TABS = {"Модули", "Стиль"};
    private static final int[] PRESET_HUE = {0, 15, 40, 120, 190, 220, 280, 320};

    private static int tab = 0;
    private float scroll = 0f, targetScroll = 0f;
    private float openAnim = 0f, tabAnim = 0f, rainbowAnim = 0f;
    private long lastFrame = 0L;

    private final Map<Module, Float> toggleAnim = new HashMap<>();
    private final Map<Module, Float> hoverAnim = new HashMap<>();

    private boolean dragging, resizing;
    private double grabX, grabY;
    private int slider = -1;

    static {
        Style.load();
    }

    public MenuScreen() {
        super(new LiteralText(Style.NAME));
    }

    @Override
    protected void init() {
        Style.Data d = Style.data;
        d.w = Math.max(MIN_W, Math.min(d.w, width - 10));
        d.h = Math.max(MIN_H, Math.min(d.h, height - 10));
        if (d.x < 0 || d.y < 0) {
            d.x = (width - d.w) / 2;
            d.y = (height - d.h) / 2;
        }
        clamp();
        openAnim = 0f;
        tabAnim = tab;
        lastFrame = System.nanoTime();
        for (Module m : Module.values()) {
            toggleAnim.putIfAbsent(m, m.on() ? 1f : 0f);
            hoverAnim.putIfAbsent(m, 0f);
        }
    }

    private void clamp() {
        Style.Data d = Style.data;
        d.x = Math.max(0, Math.min(d.x, width - d.w));
        d.y = Math.max(0, Math.min(d.y, height - d.h));
    }

    private static boolean in(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * Math.min(1f, Math.max(0f, t));
    }

    private static int lerpColor(int c1, int c2, float t) {
        t = Math.min(1f, Math.max(0f, t));
        int a1 = (c1 >>> 24) & 0xFF, r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int a2 = (c2 >>> 24) & 0xFF, r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        return ((int) (a1 + (a2 - a1) * t) << 24)
                | ((int) (r1 + (r2 - r1) * t) << 16)
                | ((int) (g1 + (g2 - g1) * t) << 8)
                | (int) (b1 + (b2 - b1) * t);
    }

    /** Гладкий скруглённый прямоугольник через OpenGL. */
    private void round(MatrixStack ms, float x, float y, float w, float h, float r, int color) {
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) / 2f);
        float a = ((color >>> 24) & 0xFF) / 255f;
        float red = ((color >> 16) & 0xFF) / 255f;
        float green = ((color >> 8) & 0xFF) / 255f;
        float blue = (color & 0xFF) / 255f;

        RenderSystem.enableBlend();
        RenderSystem.disableTexture();
        RenderSystem.defaultBlendFunc();
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);

        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        Matrix4f mat = ms.peek().getModel();

        buf.begin(GL11.GL_TRIANGLE_FAN, VertexFormats.POSITION_COLOR);
        buf.vertex(mat, x + w / 2f, y + h / 2f, 0).color(red, green, blue, a).next();

        float[][] corners = {
            {x + w - r, y + r, 0},
            {x + r, y + r, 90},
            {x + r, y + h - r, 180},
            {x + w - r, y + h - r, 270}
        };
        for (float[] c : corners) {
            for (int i = 0; i <= 14; i++) {
                double ang = Math.toRadians(c[2] + i * (90.0 / 14.0));
                float px = (float) (c[0] + Math.cos(ang) * r);
                float py = (float) (c[1] - Math.sin(ang) * r);
                buf.vertex(mat, px, py, 0).color(red, green, blue, a).next();
            }
        }
        buf.vertex(mat, x + w, y + r, 0).color(red, green, blue, a).next();
        tess.draw();

        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
    }

    /** Мягкая тень вокруг окна. */
    private void shadow(MatrixStack ms, float x, float y, float w, float h, float r, int spread, int color) {
        for (int i = 1; i <= spread; i++) {
            int alpha = (int) (((color >>> 24) & 0xFF) * (1f - (float) i / (spread + 1)) * 0.28f);
            round(ms, x - i, y - i, w + i * 2, h + i * 2, r + i, (alpha << 24) | (color & 0x00FFFFFF));
        }
    }

    private void enableScissor(int x, int y, int w, int h) {
        Window win = MinecraftClient.getInstance().getWindow();
        double scale = win.getScaleFactor();
        int sx = (int) (x * scale);
        int sy = (int) (win.getFramebufferHeight() - (y + h) * scale);
        int sw = (int) Math.max(0, w * scale);
        int sh = (int) Math.max(0, h * scale);
        RenderSystem.enableScissor(sx, sy, sw, sh);
    }

    private void disableScissor() {
        RenderSystem.disableScissor();
    }

    private int cols() { return Style.data.w >= 520 ? 3 : 2; }
    private int bodyX() { return Style.data.x + 12; }
    private int bodyY() { return Style.data.y + HEAD + 26; }
    private int bodyW() { return Style.data.w - 24; }
    private int bodyH() { return Style.data.h - HEAD - 26 - 12; }
    private int cardW() { return (bodyW() - 8 * (cols() - 1)) / cols(); }
    private int cardX(int i) { return bodyX() + (i % cols()) * (cardW() + 8); }
    private float cardY(int i) { return bodyY() + (i / cols()) * 36 - scroll; }

    private int maxScroll() {
        int rows = (Module.values().length + cols() - 1) / cols();
        return Math.max(0, rows * 36 - bodyH());
    }
    @Override
    public void render(MatrixStack ms, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float dt = Math.min(0.05f, (now - lastFrame) / 1_000_000_000f);
        lastFrame = now;
        float speed = 14f * dt;

        openAnim = lerp(openAnim, 1f, 16f * dt);
        tabAnim = lerp(tabAnim, tab, speed);
        scroll = lerp(scroll, targetScroll, 18f * dt);

        renderBackground(ms);
        Style.Data d = Style.data;
        int accent = Style.accent();

        ms.push();
        float cx = d.x + d.w / 2f, cy = d.y + d.h / 2f;
        float sc = 0.94f + 0.06f * openAnim;
        ms.translate(cx, cy, 0);
        ms.scale(sc, sc, 1f);
        ms.translate(-cx, -cy, 0);

        shadow(ms, d.x, d.y, d.w, d.h, RADIUS, 8, 0xFF000000);
        round(ms, d.x - 1, d.y - 1, d.w + 2, d.h + 2, RADIUS + 1, Style.withAlpha(accent, 0x55));
        round(ms, d.x, d.y, d.w, d.h, RADIUS, BG);

        textRenderer.drawWithShadow(ms, Style.NAME, d.x + 12, d.y + 10, accent);

        int tw0 = textRenderer.getWidth(TABS[0]) + 16;
        int tw1 = textRenderer.getWidth(TABS[1]) + 16;
        float indX = lerp(d.x + 70, d.x + 70 + 66, tabAnim);
        float indW = lerp(tw0, tw1, tabAnim);
        round(ms, indX, d.y + 6, indW, 16, 6, Style.withAlpha(accent, 0x55));

        for (int i = 0; i < TABS.length; i++) {
            int tw = textRenderer.getWidth(TABS[i]) + 16;
            int tx = d.x + 70 + i * 66;
            boolean sel = i == tab, hv = in(mouseX, mouseY, tx, d.y + 6, tw, 16);
            if (!sel && hv) round(ms, tx, d.y + 6, tw, 16, 6, HOVER);
            textRenderer.drawWithShadow(ms, TABS[i], tx + 8, d.y + 10, sel ? TEXT : MUTED);
        }
        fill(ms, d.x + 10, d.y + HEAD, d.x + d.w - 10, d.y + HEAD + 1, 0xFF26262C);

        if (tab == 0) renderModules(ms, mouseX, mouseY, accent, speed);
        else renderStyle(ms, mouseX, mouseY, accent, speed);

        int gx = d.x + d.w - 10, gy = d.y + d.h - 10;
        for (int i = 0; i < 3; i++) {
            fill(ms, gx + 5 - i * 3, gy + 8, gx + 7 - i * 3, gy + 9, MUTED);
            fill(ms, gx + 7, gy + 5 - i * 3, gx + 8, gy + 7 - i * 3, MUTED);
        }
        ms.pop();
        super.render(ms, mouseX, mouseY, delta);
    }

    private void renderModules(MatrixStack ms, int mx, int my, int accent, float speed) {
        Style.Data d = Style.data;
        Module[] all = Module.values();
        int on = 0;
        for (Module m : all) if (m.on()) on++;
        String cnt = "Включено: " + on + " из " + all.length;
        textRenderer.drawWithShadow(ms, cnt, d.x + 14, d.y + HEAD + 10, MUTED);

        int top = bodyY(), bottom = bodyY() + bodyH();
        boolean mouseInBody = in(mx, my, bodyX(), top, bodyW(), bodyH());

        enableScissor(bodyX(), top, bodyW(), bodyH());
        for (int i = 0; i < all.length; i++) {
            int cx = cardX(i);
            float cy = cardY(i);
            if (cy + 32 < top || cy > bottom) continue;
            Module m = all[i];

            boolean hv = mouseInBody && in(mx, my, cx, cy, cardW(), 32);
            float hAnim = lerp(hoverAnim.getOrDefault(m, 0f), hv ? 1f : 0f, speed);
            float tAnim = lerp(toggleAnim.getOrDefault(m, m.on() ? 1f : 0f), m.on() ? 1f : 0f, speed);
            hoverAnim.put(m, hAnim);
            toggleAnim.put(m, tAnim);

            round(ms, cx, cy, cardW(), 32, 7, lerpColor(PANEL, HOVER, hAnim));
            String name = textRenderer.trimToWidth(m.title, cardW() - 46);
            textRenderer.drawWithShadow(ms, name, cx + 9, cy + 12, lerpColor(MUTED, TEXT, tAnim));

            int sx = cx + cardW() - 30;
            float sy = cy + 10.5f;
            round(ms, sx, sy, 22, 11, 5.5f, lerpColor(OFF, accent, tAnim));
            round(ms, sx + 2 + 10 * tAnim, sy + 2, 7, 7, 3.5f, TEXT);
        }
        disableScissor();
    }

    private void renderStyle(MatrixStack ms, int mx, int my, int accent, float speed) {
        Style.Data d = Style.data;
        int x = bodyX(), y = d.y + HEAD + 12, w = bodyW();
        String[] names = {"Оттенок", "Насыщенность", "Яркость"};
        float[] vals = {d.hue, d.sat, d.bri};
        for (int i = 0; i < 3; i++) {
            int sy = y + i * 24;
            textRenderer.drawWithShadow(ms, names[i], x, sy, MUTED);
            int bx = x + 100, bw = w - 100;
            for (int k = 0; k < bw; k++) {
                float t = k / (float) bw;
                int c;
                if (i == 0) c = java.awt.Color.HSBtoRGB(t, d.sat, d.bri);
                else if (i == 1) c = java.awt.Color.HSBtoRGB(d.hue, t, d.bri);
                else c = java.awt.Color.HSBtoRGB(d.hue, d.sat, t);
                fill(ms, bx + k, sy + 1, bx + k + 1, sy + 8, 0xFF000000 | (c & 0xFFFFFF));
            }
            float kx = bx + vals[i] * (bw - 1);
            round(ms, kx - 3, sy - 1, 6, 11, 3f, TEXT);
        }

        int ry = y + 3 * 24 + 2;
        rainbowAnim = lerp(rainbowAnim, d.rainbow ? 1f : 0f, speed);
        boolean hv = in(mx, my, x, ry, 130, 18);
        round(ms, x, ry, 130, 18, 6, hv ? HOVER : PANEL);
        textRenderer.drawWithShadow(ms, "Режим радуга", x + 8, ry + 5, lerpColor(MUTED, TEXT, rainbowAnim));
        round(ms, x + 102, ry + 3.5f, 22, 11, 5.5f, lerpColor(OFF, accent, rainbowAnim));
        round(ms, x + 104 + 10 * rainbowAnim, ry + 5.5f, 7, 7, 3.5f, TEXT);

        int py = ry + 28;
        textRenderer.drawWithShadow(ms, "Быстрый выбор", x, py, MUTED);
        int px = x;
        for (int i = 0; i < PRESET_HUE.length; i++) {
            int c = java.awt.Color.HSBtoRGB(PRESET_HUE[i] / 360.0F, 0.85F, 0.95F) | 0xFF000000;
            round(ms, px, py + 12, 22, 22, 7, c);
            if (in(mx, my, px, py + 12, 22, 22)) round(ms, px + 8, py + 20, 6, 6, 3, TEXT);
            px += 28;
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return super.mouseClicked(mx, my, button);
        Style.Data d = Style.data;

        if (in(mx, my, d.x + d.w - 14, d.y + d.h - 14, 14, 14)) {
            resizing = true;
            return true;
        }
        for (int i = 0; i < TABS.length; i++) {
            int tw = textRenderer.getWidth(TABS[i]) + 16;
            if (in(mx, my, d.x + 70 + i * 66, d.y + 6, tw, 16)) {
                tab = i;
                scroll = targetScroll = 0f;
                return true;
            }
        }
        if (in(mx, my, d.x, d.y, d.w, HEAD)) {
            dragging = true;
            grabX = mx - d.x;
            grabY = my - d.y;
            return true;
        }

        if (tab == 0) {
            int top = bodyY(), bottom = bodyY() + bodyH();
            if (!in(mx, my, bodyX(), top, bodyW(), bodyH())) {
                return super.mouseClicked(mx, my, button);
            }
            Module[] all = Module.values();
            for (int i = 0; i < all.length; i++) {
                int cx = cardX(i);
                float cy = cardY(i);
                if (cy + 32 < top || cy > bottom) continue;
                if (in(mx, my, cx, cy, cardW(), 32)) {
                    all[i].toggle();
                    return true;
                }
            }
        } else {
            int x = bodyX(), y = d.y + HEAD + 12;
            int bx = x + 100, bw = bodyW() - 100;
            for (int i = 0; i < 3; i++) {
                if (in(mx, my, bx - 3, y + i * 24 - 3, bw + 6, 14)) {
                    slider = i;
                    setSlider(mx);
                    return true;
                }
            }
            int ry = y + 3 * 24 + 2;
            if (in(mx, my, x, ry, 130, 18)) {
                d.rainbow = !d.rainbow;
                Style.save();
                return true;
            }
            int py = ry + 28, px = x;
            for (int i = 0; i < PRESET_HUE.length; i++) {
                if (in(mx, my, px, py + 12, 22, 22)) {
                    d.hue = PRESET_HUE[i] / 360.0F;
                    d.sat = 0.85F;
                    d.bri = 0.95F;
                    d.rainbow = false;
                    Style.save();
                    return true;
                }
                px += 28;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private void setSlider(double mx) {
        Style.Data d = Style.data;
        int bx = bodyX() + 100, bw = bodyW() - 100;
        float v = (float) Math.max(0, Math.min(1, (mx - bx) / (double) (bw - 1)));
        if (slider == 0) d.hue = v;
        else if (slider == 1) d.sat = v;
        else if (slider == 2) d.bri = v;
        d.rainbow = false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        Style.Data d = Style.data;
        if (dragging) {
            d.x = (int) (mx - grabX);
            d.y = (int) (my - grabY);
            clamp();
            return true;
        }
        if (resizing) {
            d.w = (int) Math.max(MIN_W, Math.min(mx - d.x, width - d.x));
            d.h = (int) Math.max(MIN_H, Math.min(my - d.y, height - d.y));
            clamp();
            targetScroll = Math.min(targetScroll, maxScroll());
            scroll = Math.min(scroll, maxScroll());
            return true;
        }
        if (slider >= 0) {
            setSlider(mx);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging || resizing || slider >= 0) Style.save();
        dragging = false;
        resizing = false;
        slider = -1;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double amount) {
        if (tab == 0) {
            targetScroll = Math.max(0f, Math.min(maxScroll(), targetScroll - (float) amount * 24f));
return true;
}
return super.mouseScrolled(mx, my, amount);
}
@Override
public boolean isPauseScreen() {
return false;
}
}
