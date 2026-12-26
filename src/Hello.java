package dev.aushaif.bls.mixin;

import dev.aushaif.bls.UpdateVersion;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
abstract class Hello {
    @Unique private static final Identifier BLS_PRESENT = Identifier.fromNamespaceAndPath("bypassloadingscreen", "present");

    // Unknown plugin messages are decoded as DiscardedPayload. Reply with the channel alone.
    @Inject(method = "handleCustomPayload(Lnet/minecraft/network/protocol/common/ClientboundCustomPayloadPacket;)V",
            at = @At("HEAD"), cancellable = true)
    private void bls$announce(ClientboundCustomPayloadPacket packet, CallbackInfo ci) {
        if (!(packet.payload() instanceof DiscardedPayload query)) return;
        var listener = (ClientCommonPacketListenerImpl)(Object)this;
        if (BLS_PRESENT.equals(query.id())) {
            ci.cancel();
            listener.send(new ServerboundCustomPayloadPacket(new DiscardedPayload(BLS_PRESENT)));
            listener.send(new ServerboundCustomPayloadPacket(new DiscardedPayload(
                    Identifier.fromNamespaceAndPath("bypassloadingscreen", "aware"))));
            return;
        }
        String prefix = "bypassloadingscreen:check/";
        String name = query.id().toString();
        if (!name.startsWith(prefix)) return;
        ci.cancel();
        if (UpdateVersion.older("@MOD_VERSION@", name.substring(prefix.length()))) {
            listener.send(new ServerboundCustomPayloadPacket(new DiscardedPayload(
                    Identifier.fromNamespaceAndPath("bypassloadingscreen", "outdated"))));
        }
    }
}
