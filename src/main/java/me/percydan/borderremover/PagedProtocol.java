package me.percydan.borderremover;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * 從來不會送出。封包裡的座標格式和原版不同，沒裝這個模組的一方會讀錯；
 * 登記一個必要的封包，就能讓 NeoForge 在連線時直接拒絕並說明原因。
 */
record PagedProtocol() implements CustomPacketPayload {
    private static final Type<PagedProtocol> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(BorderRemover.MOD_ID, "paged_coordinates"));
    private static final StreamCodec<ByteBuf, PagedProtocol> CODEC = StreamCodec.unit(new PagedProtocol());

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("2").playBidirectional(TYPE, CODEC, (payload, context) -> { });
    }

    @Override
    public Type<PagedProtocol> type() {
        return TYPE;
    }
}
