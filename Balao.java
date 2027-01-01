package pt.aerion;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.*;

/** Balão de fala no lado esquerdo do ecrã. */
public class Balao {
    private record Fala(String nome, String texto, long fim) {}

    private static final Map<Integer, Fala> FALAS = new LinkedHashMap<>();

    static void mostrar(int entidade, String nome, String texto, boolean voz) {
        FALAS.clear();
        FALAS.put(entidade, new Fala(nome, texto, System.currentTimeMillis() + 30_000));
        if (!voz) return;
        // Voz do narrador do sistema operativo
        com.mojang.text2speech.Narrator narrador = com.mojang.text2speech.Narrator.getNarrator();
        if (narrador.active()) narrador.say(texto, true);
    }

    static void limpar(int entidade) {
        Fala f = FALAS.get(entidade);
        if (f != null) FALAS.put(entidade,
                new Fala(f.nome(), f.texto(), Math.min(f.fim(), System.currentTimeMillis() + 2_000)));
    }

    static void desenhar(GuiGraphics g, DeltaTracker tempo) {
        Minecraft mc = Minecraft.getInstance();
        FALAS.values().removeIf(f -> System.currentTimeMillis() > f.fim());
        // Não desenhar por trás das lojas
        if (FALAS.isEmpty() || (mc.screen instanceof Menu && !(mc.screen instanceof EcrasJogador.Dialogo))) return;
        for (Fala f : FALAS.values()) {
            int largura = Math.max(90, Math.min(170, g.guiWidth() / 3));
            List<FormattedCharSequence> linhas = mc.font.split(Component.literal(f.texto()), largura - 12);
            int altura = linhas.size() * 10 + 22;
            int x = 10, y = (g.guiHeight() - altura) / 2;
            g.fill(x + 1, y, x + largura - 1, y + altura, 0xF5FFFFFF);
            g.fill(x, y + 1, x + largura, y + altura - 1, 0xF5FFFFFF);
            // Bico do balão, virado para o NPC
            for (int i = 0; i < 6; i++)
                g.fill(x + largura + i, y + altura / 2 - 5 + i, x + largura + i + 1, y + altura / 2 + 6 - i, 0xF5FFFFFF);
            g.drawString(mc.font, f.nome(), x + 6, y + 6, 0xFF8A5A00, false);
            for (int i = 0; i < linhas.size(); i++)
                g.drawString(mc.font, linhas.get(i), x + 6, y + 18 + i * 10, 0xFF101010, false);
        }
    }
}
