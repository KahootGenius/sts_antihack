package name.modid.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record ReportPayload(String json) implements CustomPayload {
    public static final CustomPayload.Id<ReportPayload> ID = new CustomPayload.Id<>(Identifier.of("sts_antihack", "report"));

    public static final PacketCodec<RegistryByteBuf, ReportPayload> CODEC = PacketCodec.ofStatic(
            (buf, payload) -> buf.writeString(payload.json()),
            (buf) -> new ReportPayload(buf.readString())
    );

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }

    // Helper to register this payload on the client side
    public static void registerClient() {
        try {
            // Register client-to-server payload type for play protocol
            PayloadTypeRegistry.playC2S().register(ID, CODEC);
        } catch (Throwable ignored) {
        }
    }
}