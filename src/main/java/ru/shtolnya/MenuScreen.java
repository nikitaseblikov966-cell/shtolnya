package ru.shtolnya;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;

public class MenuScreen extends Screen {
    private static final int HEAD = 26, RADIUS = 6, MIN_W = 300, MIN_H = 180;
    private static final int BG = 0xF0101012, PANEL = 0xFF1A1A1E, HOVER = 0xFF25252B,
            TEXT = 0xFFF0F0F2, MUTED = 0xFF8C8C96, OFF = 0xFF3A3A42;

    private static final String[] TABS = {"Модули", "Стиль"};
    private static final int[] PRESET_HUE = {0, 15, 40, 120, 190, 220, 280, 320};

    private static int tab = 0;
    private int scroll = 0;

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
    }

    private void clamp() {
        Style.Data d = Style.data;
        d.x = Math.max(0, Math.min(d.x, width - d.w));
        d.y = Math.max(0, Math.min(d.y, height - d.h));
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Прямоугольник со скруглёнными углами. */
    private void round(MatrixStack ms, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
            fill(ms, x + inset, y + i, x + w - inset, y + i + 1, color);
            fill(ms, x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
        fill(ms, x, y + r, x + w, y + h - r, color);
    }

    /** Включает OpenGL Scissor с учётом масштаба интерфейса. */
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
    private int cardY(int i) { return bodyY() + (i / cols()) * 36 - scroll; }

    private int maxScroll() {
        int rows = (Module.values().length + cols() - 1) / cols();
        return Math.max(0, rows * 36 - bodyH());
    }

    @Override
    public void render(MatrixStack ms, int mouseX, int mouseY, float delta) {
        renderBackground(ms);
        Style.Data d = Style.data;
        int accent = Style.accent();

        round(ms, d.x - 1, d.y - 1, d.w + 2, d.h + 2, RADIUS + 1, Style.withAlpha(accent, 0x40));
        round(ms, d.x, d.y, d.w, d.h, RADIUS, BG);

        textRenderer.drawWithShadow(ms, Style.NAME, d.x + 12, d.y + 9, accent);
        for (int i = 0; i < TABS.length; i++) {
            int tw = textRenderer.getWidth(TABS[i]) + 16;
            int tx = d.x + 70 + i * 66;
            boolean sel = i == tab, hv = in(mouseX, mouseY, tx, d.y + 5, tw, 16);
            if (sel) round(ms, tx, d.y + 5, tw, 16, 5, Style.withAlpha(accent, 0x55));
            else if (hv) round(ms, tx, d.y + 5, tw, 16, 5, HOVER);
            textRenderer.drawWithShadow(ms, TABS[i], tx + 8, d.y + 9, sel ? TEXT : MUTED);
        }
        fill(ms, d.x + 10, d.y + HEAD, d.x + d.w - 10, d.y + HEAD + 1, 0xFF26262C);

        if (tab == 0) renderModules(ms, mouseX, mouseY, accent);
        else renderStyle(ms, mouseX, mouseY, accent);

        int gx = d.x + d.w - 10, gy = d.y + d.h - 10;
        for (int i = 0; i < 3; i++) {
            fill(ms, gx + 5 - i * 3, gy + 8, gx + 7 - i * 3, gy + 9, MUTED);
            fill(ms, gx + 7, gy + 5 - i * 3, gx + 8, gy + 7 - i * 3, MUTED);
        }
        super.render(ms, mouseX, mouseY, delta);
    }

    private void renderModules(MatrixStack ms, int mx, int my, int accent) {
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
            int cx = cardX(i), cy = cardY(i);
            if (cy + 32 < top || cy > bottom) continue;
            Module m = all[i];
            boolean hv = mouseInBody && in(mx, my, cx, cy, cardW(), 32);
            round(ms, cx, cy, cardW(), 32, 5, hv ? HOVER : PANEL);
            String name = textRenderer.trimToWidth(m.title, cardW() - 46);
            textRenderer.drawWithShadow(ms, name, cx + 9, cy + 12, m.on() ? TEXT : MUTED);
            int sx = cx + cardW() - 30, sy = cy + 11;
            round(ms, sx, sy, 22, 11, 5, m.on() ? accent : OFF);
            round(ms, m.on() ? sx + 12 : sx + 2, sy + 2, 8, 7, 3, TEXT);
        }
        disableScissor();
    }
    private void renderStyle(MatrixStack ms, int mx, int my, int accent) {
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
            int kx = bx + (int) (vals[i] * (bw - 1));
            round(ms, kx - 2, sy - 1, 5, 11, 2, TEXT);
        }

        int ry = y + 3 * 24 + 2;
        boolean hv = in(mx, my, x, ry, 130, 18);
        round(ms, x, ry, 130, 18, 5, hv ? HOVER : PANEL);
        textRenderer.drawWithShadow(ms, "Режим радуга", x + 8, ry + 5, d.rainbow ? TEXT : MUTED);
        round(ms, x + 102, ry + 4, 22, 11, 5, d.rainbow ? accent : OFF);
        round(ms, d.rainbow ? x + 114 : x + 104, ry + 6, 8, 7, 3, TEXT);

        int py = ry + 28;
        textRenderer.drawWithShadow(ms, "Быстрый выбор", x, py, MUTED);
        int px = x;
        for (int i = 0; i < PRESET_HUE.length; i++) {
            int c = java.awt.Color.HSBtoRGB(PRESET_HUE[i] / 360.0F, 0.85F, 0.95F) | 0xFF000000;
            round(ms, px, py + 12, 22, 22, 6, c);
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
            if (in(mx, my, d.x + 70 + i * 66, d.y + 5, tw, 16)) {
                tab = i;
                scroll = 0;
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
                int cx = cardX(i), cy = cardY(i);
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
            scroll = (int) Math.max(0, Math.min(maxScroll(), scroll - amount * 18));
            return true;
        }
        return super.mouseScrolled(mx, my, amount);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
