package ru.shtolnya;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class Style {
    public static final String NAME = "Vanta";

    public static class Data {
        public float hue = 0.0F;
        public float sat = 0.85F;
        public float bri = 0.95F;
        public boolean rainbow = false;
        public int x = -1, y = -1;
        public int w = 400, h = 230;
    }

    public static Data data = new Data();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE =
            FabricLoader.getInstance().getConfigDir().resolve("vanta-style.json");

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                Data d = GSON.fromJson(new String(Files.readAllBytes(FILE), StandardCharsets.UTF_8), Data.class);
                if (d != null) data = d;
            }
        } catch (Exception e) {
            System.err.println("[vanta] style: " + e);
        }
    }

    public static void save() {
        try {
            Files.write(FILE, GSON.toJson(data).getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            System.err.println("[vanta] save style: " + e);
        }
    }

    public static int accent() {
        float h = data.rainbow ? (System.currentTimeMillis() % 6000L) / 6000.0F : data.hue;
        return 0xFF000000 | (java.awt.Color.HSBtoRGB(h, data.sat, data.bri) & 0xFFFFFF);
    }

    public static int withAlpha(int argb, int alpha) {
        return (alpha << 24) | (argb & 0xFFFFFF);
    }

    public static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}
