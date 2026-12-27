package ru.shtolnya;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.options.KeyBinding;
import net.minecraft.client.options.Perspective;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.LiteralText;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Shtolnya implements ClientModInitializer {
    private static final Pattern SHARED = Pattern.compile("\\[SH] (-?\\d+) (-?\\d+) (-?\\d+)");
    private static KeyBinding menu, mark, share, bind, stun, look;
    private static long stunUntil;
    private static Double oldGamma;
    private static Perspective oldView;
    public static boolean freeLooking;
    public static float camYaw, camPitch;

    private static KeyBinding key(String id, int code) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding("key.shtolnya." + id, code, "Shtolnya"));
    }

    @Override
    public void onInitializeClient() {
        Config.load();
        menu = key("menu", 344);
        mark = key("mark", 66);
        share = key("share", 78);
        bind = key("bind", 71);
        stun = key("stun", 86);
        look = key("freelook", 342);
        ClientTickEvents.END_CLIENT_TICK.register(Shtolnya::tick);
        HudRenderCallback.EVENT.register(Shtolnya::hud);
        ItemTooltipCallback.EVENT.register((stack, ctx, lines) -> {
            if (Module.TOOLTIP.on() && stack.isDamageable()) {
                lines.add(new LiteralText("§7Прочность: " + (stack.getMaxDamage() - stack.getDamage()) + "/" + stack.getMaxDamage()));
            }
            if (Module.HELPER.on()) {
                Config.Hint h = hint(stack);
                if (h != null) lines.add(new LiteralText("§6" + h.text + " · радиус " + h.radius + " · цена " + h.price));
            }
        });
    }

    private static Config.Hint hint(ItemStack stack) {
        String name = stack.getName().getString().toLowerCase();
        for (Config.Hint h : Config.data.hints) {
            if (!h.item.isEmpty() && name.contains(h.item.toLowerCase())) return h;
        }
        return null;
    }

    private static String dim(MinecraftClient mc) {
        return mc.world.getRegistryKey().getValue().toString();
    }

    private static void addWaypoint(MinecraftClient mc, String name, int x, int y, int z) {
        Config.Waypoint w = new Config.Waypoint();
        w.name = name; w.dim = dim(mc); w.x = x; w.y = y; w.z = z;
        Config.data.waypoints.add(w);
        while (Config.data.waypoints.size() > 8) Config.data.waypoints.remove(0);
        Config.save();
    }

    public static void onChat(String text) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        if (Module.STUN_TIMER.on() && !Config.data.stunTrigger.isEmpty() && text.contains(Config.data.stunTrigger)) startStun();
        Matcher m = SHARED.matcher(text);
        if (Module.CHAT_SYNC.on() && m.find()) {
            try {
                addWaypoint(mc, "из чата", Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
            } catch (NumberFormatException ignored) { }
        }
    }

    private static void startStun() {
        stunUntil = System.currentTimeMillis() + Config.data.stunSeconds * 1000L;
    }

    private static void tick(MinecraftClient mc) {
        boolean bright = Module.BRIGHTNESS.on();
        if (bright) {
            if (oldGamma == null) oldGamma = mc.options.gamma;
            mc.options.gamma = 16.0;
        } else if (oldGamma != null) {
            mc.options.gamma = oldGamma;
            oldGamma = null;
        }
        if (mc.player == null || mc.world == null) return;

        while (menu.wasPressed()) mc.openScreen(new MenuScreen());
        while (stun.wasPressed()) if (Module.STUN_TIMER.on()) startStun();
        while (mark.wasPressed()) {
            if (Module.WAYPOINTS.on()) {
                addWaypoint(mc, "метка", MathHelper.floor(mc.player.getX()), MathHelper.floor(mc.player.getY()), MathHelper.floor(mc.player.getZ()));
            }
        }
        while (share.wasPressed()) {
            List<Config.Waypoint> list = Config.data.waypoints;
            if (Module.CHAT_SYNC.on() && !list.isEmpty()) {
                Config.Waypoint w = list.get(list.size() - 1);
                mc.player.sendChatMessage("[SH] " + w.x + " " + w.y + " " + w.z);
            }
        }
        // Одно нажатие — одна перестановка предмета в выбранный слот
        while (bind.wasPressed()) {
            if (!Module.INVENTORY_BIND.on() || mc.currentScreen != null) continue;
            String want = Config.data.bindItem.toLowerCase();
            for (int i = 0; i < 36; i++) {
                if (i != mc.player.inventory.selectedSlot
                        && mc.player.inventory.getStack(i).getName().getString().toLowerCase().contains(want)) {
                    int slot = i < 9 ? 36 + i : i;
                    mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slot,
                            mc.player.inventory.selectedSlot, SlotActionType.SWAP, mc.player);
                    break;
                }
            }
        }
        boolean want = Module.FREELOOK.on() && look.isPressed() && mc.currentScreen == null;
        if (want && !freeLooking) {
            oldView = mc.options.getPerspective();
            camYaw = mc.player.yaw;
            camPitch = mc.player.pitch;
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        } else if (!want && freeLooking) {
            mc.options.setPerspective(oldView);
        }
        freeLooking = want;
    }

    private static void hud(MatrixStack ms, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || mc.options.debugEnabled) return;
        List<String> out = new ArrayList<>();

        if (Module.HP_HUD.on()) {
            out.add(String.format("§cHP %.1f  §bБроня %d", mc.player.getHealth(), mc.player.getArmor()));
            if (mc.targetedEntity instanceof LivingEntity && !mc.targetedEntity.isInvisible()) {
                LivingEntity t = (LivingEntity) mc.targetedEntity;
                out.add(String.format("Цель: %.1f HP", t.getHealth()));
            }
        }
        if (Module.EFFECT_TIMERS.on()) {
            for (StatusEffectInstance e : mc.player.getStatusEffects()) {
                int s = e.getDuration() / 20;
                out.add(String.format("%s %d: %d:%02d", e.getEffectType().getName().getString(), e.getAmplifier() + 1, s / 60, s % 60));
            }
        }
        if (Module.INVIS_INFO.on()) {
            StatusEffectInstance e = mc.player.getStatusEffect(StatusEffects.INVISIBILITY);
            if (e != null) {
                out.add("Невидимость: " + e.getDuration() / 20 + " с" + (mc.player.getArmor() > 0 ? " §c(броня видна)" : ""));
            }
        }
        long left = stunUntil - System.currentTimeMillis();
        if (Module.STUN_TIMER.on() && left > 0) out.add(String.format("§eСтан: %.1f с", left / 1000.0));

        for (Entity e : mc.world.getEntities()) {
            double d = mc.player.distanceTo(e);
            if (e instanceof TntEntity && d < 48) {
                if (Module.TNT_TIMER.on() && mc.player.canSee(e)) {
                    out.add(String.format("§6Динамит: %.1f с", ((TntEntity) e).getFuseTimer() / 20.0));
                }
                if (Module.TNT_RADAR.on()) out.add(String.format("§cTNT %s %.0f м", arrow(mc, e.getX(), e.getZ()), d));
            } else if (Module.DROPS.on() && e instanceof ItemEntity && d < 8 && mc.player.canSee(e)) {
                ItemStack s = ((ItemEntity) e).getStack();
                out.add("§aДроп: " + s.getName().getString() + " x" + s.getCount());
            }
            if (out.size() > 24) break;
        }

        if (Module.WAYPOINTS.on()) {
            for (Config.Waypoint w : Config.data.waypoints) {
                if (!w.dim.equals(dim(mc))) continue;
                double dist = Math.sqrt(mc.player.squaredDistanceTo(w.x + 0.5, w.y, w.z + 0.5));
                out.add(String.format("§b%s %s %.0f м", arrow(mc, w.x + 0.5, w.z + 0.5), w.name, dist));
            }
        }
        if (Module.CANNON.on()) {
            HitResult hit = mc.player.raycast(256, delta, false);
            if (hit.getType() != HitResult.Type.MISS) {
                out.add(String.format("Прицел: %.1f м, yaw %.1f, pitch %.1f",
                        Math.sqrt(mc.player.squaredDistanceTo(hit.getPos().x, hit.getPos().y, hit.getPos().z)),
                        MathHelper.wrapDegrees(mc.player.yaw), mc.player.pitch));
            }
        }
        if (Module.SPAWNERS.on() && mc.crosshairTarget instanceof BlockHitResult) {
            BlockEntity be = mc.world.getBlockEntity(((BlockHitResult) mc.crosshairTarget).getBlockPos());
            if (be instanceof MobSpawnerBlockEntity) {
                Entity mob = ((MobSpawnerBlockEntity) be).getLogic().getRenderedEntity();
                out.add("Спавнер: " + (mob == null ? "?" : mob.getName().getString()) + ", активация 16 блоков");
            }
        }
        if (Module.HELPER.on()) {
            Config.Hint h = hint(mc.player.getMainHandStack());
            if (h != null) out.add("§6" + h.text + " · R=" + h.radius + " · " + h.price);
        }

        int y = 6;
        for (String line : out) {
            mc.textRenderer.drawWithShadow(ms, line, 6, y, 0xFFFFFF);
            y += 10;
        }
    }

    private static String arrow(MinecraftClient mc, double x, double z) {
        double angle = Math.toDegrees(Math.atan2(z - mc.player.getZ(), x - mc.player.getX())) - 90;
        float rel = MathHelper.wrapDegrees((float) angle - mc.player.yaw);
        String[] arrows = {"↑", "→", "↓", "←"};
        return arrows[Math.floorMod(Math.round(rel / 90), 4)];
    }
}
