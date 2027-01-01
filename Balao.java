package pt.aerion;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Balão de fala desenhado no mundo, por cima do NPC. */
public class Balao {
    private record Fala(List<String> linhas, long fim) {}

    private static final Map<Integer, Fala> FALAS = new HashMap<>();

    static void mostrar(int entidade, String texto) {
        List<String> linhas = new ArrayList<>();
        StringBuilder linha = new StringBuilder();
        for (String palavra : texto.split("\\s+")) {
            if (linha.length() + palavra.length() > 28 && !linha.isEmpty()) {
                linhas.add(linha.toString());
                linha.setLength(0);
            }
            if (!linha.isEmpty()) linha.append(' ');
            linha.append(palavra);
        }
        linhas.add(linha.toString());
        FALAS.put(entidade, new Fala(linhas, System.currentTimeMillis() + 30_000));
        // Voz do narrador do sistema operativo
        com.mojang.text2speech.Narrator narrador = com.mojang.text2speech.Narrator.getNarrator();
        if (narrador.active()) narrador.say(texto, true);
    }

    static void limpar(int entidade) {
        Fala f = FALAS.get(entidade);
        if (f != null) FALAS.put(entidade, new Fala(f.linhas(), Math.min(f.fim(), System.currentTimeMillis() + 2_000)));
    }

    static void desenhar(WorldRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || FALAS.isEmpty()) return;
        FALAS.values().removeIf(f -> System.currentTimeMillis() > f.fim());
        Vec3 camara = ctx.camera().getPosition();
        for (var e : FALAS.entrySet()) {
            Entity npc = mc.level.getEntity(e.getKey().intValue());
            PoseStack pose = ctx.matrixStack();
            if (npc == null || pose == null || ctx.consumers() == null) continue;
            List<String> linhas = e.getValue().linhas();
            pose.pushPose();
            pose.translate(npc.getX() - camara.x, npc.getY() + npc.getBbHeight() + 0.75 - camara.y,
                    npc.getZ() - camara.z);
            pose.mulPose(ctx.camera().rotation());
            pose.scale(0.025f, -0.025f, 0.025f);
            int largura = linhas.stream().mapToInt(mc.font::width).max().orElse(0);
            for (int i = 0; i < linhas.size(); i++) {
                String l = linhas.get(i);
                while (mc.font.width(l) < largura - 3) l = " " + l + " ";
                float x = -largura / 2f, y = (i - linhas.size()) * 10f;
                // 1.ª passagem: só o fundo branco
                mc.font.drawInBatch(Component.literal(l), x, y, 0xFFFFFFFF, false, pose.last().pose(),
                        ctx.consumers(), Font.DisplayMode.NORMAL, 0xF0FFFFFF, LightTexture.FULL_BRIGHT);
                // 2.ª passagem: as letras, um pouco mais perto da câmara para o fundo não as tapar
                pose.pushPose();
                pose.translate(0, 0, 1);
                mc.font.drawInBatch(Component.literal(l), x, y, 0xFF101010, false, pose.last().pose(),
                        ctx.consumers(), Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
                pose.popPose();
            }
            pose.popPose();
        }
    }
}
