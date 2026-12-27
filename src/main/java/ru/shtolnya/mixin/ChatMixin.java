package ru.shtolnya.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.shtolnya.*;

@Mixin(ChatHud.class)
public class ChatMixin {
    @Inject(method = "addMessage(Lnet/minecraft/text/Text;)V", at = @At("HEAD"))
    private void shtolnya$read(Text message, CallbackInfo ci) {
        Shtolnya.onChat(message.getString());
    }

    @ModifyVariable(method = "addMessage(Lnet/minecraft/text/Text;)V", at = @At("HEAD"), argsOnly = true)
    private Text shtolnya$protect(Text message) {
        String name = MinecraftClient.getInstance().getSession().getUsername();
        String text = message.getString();
        if (!Module.NAME_PROTECT.on() || !text.contains(name)) return message;
        return new LiteralText(text.replace(name, Config.data.protectedName));
    }
}
