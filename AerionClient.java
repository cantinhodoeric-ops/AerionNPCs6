package pt.aerion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class AerionClient implements ClientModInitializer {
    static class Desenho extends HumanoidMobRenderer<HumanNpc, PlayerModel<HumanNpc>> {
        private final PlayerModel<HumanNpc> larga, fina;

        Desenho(EntityRendererProvider.Context ctx) {
            super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
            larga = model;
            fina = new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        }

        @Override
        public void render(HumanNpc e, float yaw, float parcial, PoseStack pose, MultiBufferSource buffer, int luz) {
            model = Skins.obter(e.getSkin()).fina() ? fina : larga;
            super.render(e, yaw, parcial, pose, buffer, luz);
        }

        @Override public ResourceLocation getTextureLocation(HumanNpc e) {
            return Skins.obter(e.getSkin()).textura();
        }
    }

    private static void receber(Minecraft mc, JsonObject d) {
        String ecra = d.get("ecra").getAsString();
        if (ecra.equals("balao") || ecra.equals("dialogo")) {
            Balao.mostrar(d.get("entidade").getAsInt(), d.get("nome").getAsString(),
                    d.get("texto").getAsString(), d.get("voz").getAsBoolean());
            if (ecra.equals("balao")) return;
        }
        Menu novo = switch (ecra) {
            case "dialogo" -> new EcrasJogador.Dialogo(d);
            case "vender" -> new EcrasJogador.Vender(d);
            case "itens" -> new EcrasJogador.Itens(d);
            case "tms", "tmsAdmin" -> new EcrasJogador.Tms(d);
            case "config" -> new EcrasAdmin.Config(d);
            default -> null;
        };
        if (novo == null) return;
        // Atualiza o ecrã aberto em vez de o recriar, para manter o separador e o scroll
        if (mc.screen instanceof EcrasAdmin.Equipa equipa && ecra.equals("config")
                && d.get("npc").equals(equipa.dados.get("npc")) && equipa.atualizarEquipa(d)) return;
        if (mc.screen instanceof Menu atual && atual.getClass() == novo.getClass()
                && atual.dados.get("ecra").getAsString().equals(ecra)) atual.atualizar(d);
        else mc.setScreen(novo);
    }

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(AerionMod.HUMANO, Desenho::new);
        HudRenderCallback.EVENT.register(Balao::desenhar);
        ClientPlayNetworking.registerGlobalReceiver(Rede.Ecra.TIPO,
                (pacote, contexto) -> receber(contexto.client(), JsonParser.parseString(pacote.json()).getAsJsonObject()));
    }
}
