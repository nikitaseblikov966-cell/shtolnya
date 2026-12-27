package ru.shtolnya;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;

public class MenuScreen extends Screen {
    public MenuScreen() { super(new LiteralText("Штольня")); }

    @Override
    protected void init() {
        Module[] all = Module.values();
        for (int i = 0; i < all.length; i++) {
            Module m = all[i];
            int x = width / 2 - 155 + (i % 2) * 160;
            int y = 30 + (i / 2) * 22;
            addButton(new ButtonWidget(x, y, 150, 20, label(m), b -> {
                m.toggle();
                b.setMessage(label(m));
            }));
        }
    }

    private static LiteralText label(Module m) {
        return new LiteralText((m.on() ? "§a" : "§7") + m.title);
    }

    @Override
    public void render(MatrixStack ms, int mouseX, int mouseY, float delta) {
        renderBackground(ms);
        drawCenteredText(ms, textRenderer, title, width / 2, 12, 0xFFB347);
        super.render(ms, mouseX, mouseY, delta);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
