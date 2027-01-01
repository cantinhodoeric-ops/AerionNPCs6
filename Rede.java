package pt.aerion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/** Toda a comunicação cliente/servidor são mensagens JSON: ecrãs para baixo, ações para cima. */
public class Rede {
    public record Ecra(String json) implements CustomPacketPayload {
        public static final Type<Ecra> TIPO = new Type<>(ResourceLocation.fromNamespaceAndPath("aerion", "ecra"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ecra> CODEC = StreamCodec.of(
                (b, v) -> b.writeUtf(v.json, 1_000_000), b -> new Ecra(b.readUtf(1_000_000)));
        @Override public Type<Ecra> type() { return TIPO; }
    }

    public record Acao(String json) implements CustomPacketPayload {
        public static final Type<Acao> TIPO = new Type<>(ResourceLocation.fromNamespaceAndPath("aerion", "acao"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Acao> CODEC = StreamCodec.of(
                (b, v) -> b.writeUtf(v.json, 8_000), b -> new Acao(b.readUtf(8_000)));
        @Override public Type<Acao> type() { return TIPO; }
    }

    static void registar() {
        PayloadTypeRegistry.playS2C().register(Ecra.TIPO, Ecra.CODEC);
        PayloadTypeRegistry.playC2S().register(Acao.TIPO, Acao.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Acao.TIPO, (pacote, contexto) -> {
            ServerPlayer p = contexto.player();
            try {
                JsonObject o = JsonParser.parseString(pacote.json()).getAsJsonObject();
                UUID id = UUID.fromString(o.get("npc").getAsString());
                Dados.Npc n = Dados.get().npcs.get(id.toString());
                Entity e = p.serverLevel().getEntity(id);
                // Só vale junto do NPC
                if (n == null || e == null || e.distanceTo(p) > 12) return;
                String a = o.get("a").getAsString();
                if (a.startsWith("admin.")) {
                    if (p.hasPermissions(2)) Admin.acao(p, id, n, a.substring(6), o);
                } else Loja.acao(p, id, n, a, o);
            } catch (RuntimeException ex) {
                ex.printStackTrace();
            }
        });
    }

    static void enviar(ServerPlayer p, JsonObject o) {
        ServerPlayNetworking.send(p, new Ecra(o.toString()));
    }
}
