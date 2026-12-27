package ru.shtolnya;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class Config {
    public static class Waypoint { public String name, dim; public int x, y, z; }
    public static class Hint { public String item = "", text = "", price = ""; public int radius; }
    public static class Data {
        public Set<String> enabled = new HashSet<>();
        public List<Waypoint> waypoints = new ArrayList<>();
        public List<Hint> hints = new ArrayList<>();
        public String bindItem = "Эндер-жемчуг";
        public String stunTrigger = "";
        public int stunSeconds = 5;
        public String protectedName = "Игрок";
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("shtolnya.json");
    public static Data data = new Data();

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                data = GSON.fromJson(new String(Files.readAllBytes(FILE), StandardCharsets.UTF_8), Data.class);
            } else {
                Hint h = new Hint();
                h.item = "Динамит"; h.text = "пример, замените"; h.price = "?"; h.radius = 4;
                data.hints.add(h);
                save();
            }
        } catch (Exception e) {
            System.err.println("[shtolnya] config: " + e);
        }
    }

    public static void save() {
        try {
            Files.write(FILE, GSON.toJson(data).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.err.println("[shtolnya] save: " + e);
        }
    }
}
