package dev.aushaif.bls.mixin;

import dev.aushaif.bls.Options;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LoadingOverlay.class)
abstract class Bar implements Options.Compact {
    @Shadow @Final private boolean fadeIn;
    @Shadow @Final private ReloadInstance reload;
    @Shadow private long fadeInStart;
    @Shadow private long fadeOutStart;

    // Vanilla disables fade-in on initial startup and recovery reloads.
    public boolean bls$compact() {
        return Options.compact(fadeIn);
    }

    // Only replace drawing. Vanilla tick still checks exceptions and invokes the finish callback.
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void bls$render(GuiGraphicsExtractor gfx, int x, int y, float delta, CallbackInfo ci) {
        if (!bls$compact()) return;
        ci.cancel();
        long now = Util.getMillis();
        if (fadeInStart == -1) fadeInStart = Math.max(1, now - 1001);
        Minecraft mc = Minecraft.getInstance();
        // An overlay takes the screen's render slot. Draw the menu once underneath it.
        var menu = mc.gui.screen();
        if (menu != null) menu.extractRenderStateWithTooltipAndSubtitles(gfx, x, y, delta);
        else mc.gui.hud.extractDeferredSubtitles();
        if (fadeOutStart != -1 && now - fadeOutStart >= 150) {
            if (mc.gui.overlay() == (Object)this) mc.gui.setOverlay(null);
            return;
        }
        int width = Math.min(164, gfx.guiWidth() / 2);
        int left = (gfx.guiWidth() - width) / 2;
        int filled = Math.round(width * Math.clamp(reload.getActualProgress(), 0f, 1f));
        gfx.fill(left - 2, 4, left + width + 2, 11, 0xe0200005);
        gfx.fill(left, 6, left + width, 9, 0xff540013);
        if (filled > 0) gfx.fill(left, 6, left + filled, 9, 0xffdc143c);
    }
}
