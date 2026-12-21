package com.github.noamm9.untitled.mixins;

import com.github.noamm9.untitled.etherwarp.EtherwarpPacketDiagnostics;
import io.netty.channel.ChannelFutureListener;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observe lower-level channel writes after cancellable sendPacket hooks; do not count replacements twice as writes. */
@Mixin(value=Connection.class,priority=2000)
public class PacketDiagnosticsMixin {
    @Inject(method="sendPacket",at=@At("HEAD"))
    private void crits$attempt(Packet<?> packet,ChannelFutureListener listener,boolean flush,CallbackInfo ci){
        EtherwarpPacketDiagnostics.record((Connection)(Object)this,packet,false);
    }
    // Past cancellable HEAD hooks, but before either inline writes or Netty scheduling.
    @Inject(method="sendPacket",at=@At(value="INVOKE",target="Lio/netty/channel/Channel;eventLoop()Lio/netty/channel/EventLoop;",ordinal=0))
    private void crits$queued(Packet<?> packet,ChannelFutureListener listener,boolean flush,CallbackInfo ci){
        EtherwarpPacketDiagnostics.queued((Connection)(Object)this,packet);
    }
    @Inject(method="doSendPacket",at=@At("TAIL"))
    private void crits$channelWrite(Packet<?> packet,ChannelFutureListener listener,boolean flush,CallbackInfo ci){
        EtherwarpPacketDiagnostics.record((Connection)(Object)this,packet,true);
    }
}
