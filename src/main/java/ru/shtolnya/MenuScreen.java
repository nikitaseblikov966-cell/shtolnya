package ru.shtolnya;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.LiteralText;

/** Меню «Штольня»: вкладки слева, карточки модулей с переключателями справа. */
public class MenuScreen extends Screen {
    private static final int W = 380, H = 160, SIDE = 80, GAP = 8, HEAD = 28, CARD_H = 34;

    // Палитра: тёмный камень и свет шахтёрской лампы
    private static final int BG = 0xF0191C22, SIDEBAR = 0xF0121419, CARD = 0xFF252A33,
            HOVER = 0xFF303743, AMBER = 0xFFF2A93B, OFF = 0xFF4A515E,
            TEXT = 0xFFE8EAF0, MUTED = 0xFF8A92A3;

    private static final String[] TABS = {"HUD", "Обзор", "Мир", "Разное"};
    private static final Module[][] GROUPS = {
            {Module.HP_HUD, Module.EFFECT_TIMERS, Module.TNT_TIMER,
                    Module.STUN_TIMER, Module.TOOLTIP, Module.HELPER},
            {Module.FREELOOK, Module.NO_FOG, Module.BRIGHTNESS, Module.CANNON},
            {Module.WAYPOINTS, Module.CHAT_SYNC, Module.SPAWNERS,
                    Module.DROPS, Module.TNT_RADAR, Module.INVIS_INFO},
            {Module.INVENTORY_BIND, Module.NAME_PROTECT}
    };

    private static int tab = 0; // открытая вкладка запоминается до выхода из игры

    public MenuScreen() {
        super(new LiteralText("Штольня"));
    }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }
    private int cardW() { return (W - SIDE - GAP * 3) / 2; }
    private int cardX(int i) { return left() + SIDE + GAP + (i % 2) * (cardW() + GAP); }
    private int cardY(int i) { return top() + HEAD + (i / 2) * (CARD_H + GAP); }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Прямоугольник со срезанными углами. */
    private void box(MatrixStack ms, int x, int y, int w, int h, int color) {
        fill(ms, x + 1, y, x + w - 1, y + 1, color);
        fill(ms, x, y + 1, x + w, y + h - 1, color);
        fill(ms, x + 1, y + h - 1, x + w - 1, y + h, color);
    }

    @Override
    public void render(MatrixStack ms, int mouseX, int mouseY, float delta) {
        renderBackground(ms);
        int x = left(), y = top();

        box(ms, x, y, W, H, BG);
        fill(ms, x, y + 1, x + SIDE, y + H - 1, SIDEBAR);
        textRenderer.drawWithShadow(ms, "Штольня", x + 10, y + 10, AMBER);

        for (int i = 0; i < TABS.length; i++) {
            int ty = y + HEAD + i * 22;
            boolean hover = inside(mouseX, mouseY, x + 4, ty, SIDE - 8, 18);
            if (i == tab || hover) box(ms, x + 4, ty, SIDE - 8, 18, i == tab ? CARD : HOVER);
            if (i == tab) fill(ms, x + 4, ty + 3, x + 6, ty + 15, AMBER);
            textRenderer.drawWithShadow(ms, TABS[i], x + 12, ty + 5, i == tab ? TEXT : MUTED);
        }

        int on = 0;
        for (Module m : Module.values()) if (m.on()) on++;
        String count = "Включено: " + on + " из " + Module.values().length;
        textRenderer.drawWithShadow(ms, count,
                x + W - GAP - textRenderer.getWidth(count), y + 10, MUTED);

        for (int i = 0; i < GROUPS[tab].length; i++) {
            Module m = GROUPS[tab][i];
            int cx = cardX(i), cy = cardY(i);
            boolean hover = inside(mouseX, mouseY, cx, cy, cardW(), CARD_H);
            box(ms, cx, cy, cardW(), CARD_H, hover ? HOVER : CARD);

            String name = textRenderer.trimToWidth(m.title, cardW() - 38);
            textRenderer.drawWithShadow(ms, name, cx + 7, cy + 13, m.on() ? TEXT : MUTED);

            int sx = cx + cardW() - 26, sy = cy + 12;
            box(ms, sx, sy, 20, 10, m.on() ? AMBER : OFF);
            int knob = m.on() ? sx + 11 : sx + 1;
            box(ms, knob, sy + 1, 8, 8, TEXT);
        }
        super.render(ms, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (int i = 0; i < TABS.length; i++) {
                if (inside(mouseX, mouseY, left() + 4, top() + HEAD + i * 22, SIDE - 8, 18)) {
                    tab = i;
                    click();
                    return true;
                }
            }
            for (int i = 0; i < GROUPS[tab].length; i++) {
                if (inside(mouseX, mouseY, cardX(i), cardY(i), cardW(), CARD_H)) {
                    GROUPS[tab][i].toggle();
                    click();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void click() {
        client.getSoundManager().play(
                PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
