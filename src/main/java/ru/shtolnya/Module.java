package ru.shtolnya;

public enum Module {
    EFFECT_TIMERS("Таймеры эффектов"), TNT_TIMER("Таймер динамита"), STUN_TIMER("Таймер стана"),
    WAYPOINTS("Метки"), CHAT_SYNC("Метки из чата"), INVENTORY_BIND("Inventory Bind"),
    CANNON("TNT Cannon: прицел"), TOOLTIP("Tooltip Helper"), SPAWNERS("Spawners"),
    INVIS_INFO("Invis Info"), HP_HUD("HP/Armor HUD"), FREELOOK("FreeLook"), NO_FOG("No Fog"),
    DROPS("Drop Indicator"), NAME_PROTECT("Name Protect"), BRIGHTNESS("Brightness"),
    TNT_RADAR("TNT Radar"), HELPER("HolyWorld Helper");

    public final String title;
    Module(String title) { this.title = title; }
    public boolean on() { return Config.data.enabled.contains(name()); }
    public void toggle() {
        if (!Config.data.enabled.remove(name())) Config.data.enabled.add(name());
        Config.save();
    }
}
