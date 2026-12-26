package dev.aushaif.bls.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.aushaif.bls.Options;
import dev.aushaif.bls.Session;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Overlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class Client {
    @Inject(method = "doWorldLoad", at = @At("HEAD"))
    private void bls$world(CallbackInfo ci) {
        ((Session)Minecraft.getInstance().getDownloadedPackSource()).bls$local();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void bls$batch(CallbackInfo ci) {
        var packs = Minecraft.getInstance().getDownloadedPackSource();
        if (packs != null) ((Session)packs).bls$pump();
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;overlay()Lnet/minecraft/client/gui/screens/Overlay;"))
    private Overlay bls$keys(Overlay current) {
        return Options.input(current);
    }
}
