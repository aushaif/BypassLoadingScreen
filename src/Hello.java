package dev.aushaif.bls.mixin;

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
        if (packet.payload() instanceof DiscardedPayload query && BLS_PRESENT.equals(query.id())) {
            ci.cancel();
            ((ClientCommonPacketListenerImpl)(Object)this).send(new ServerboundCustomPayloadPacket(new DiscardedPayload(BLS_PRESENT)));
        }
    }
}
