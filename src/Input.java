package dev.aushaif.bls.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.aushaif.bls.Options;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.Overlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({KeyboardHandler.class, MouseHandler.class})
abstract class Input {
    @ModifyExpressionValue(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;overlay()Lnet/minecraft/client/gui/screens/Overlay;"))
    private Overlay bls$input(Overlay current) {
        return Options.input(current);
    }
}
