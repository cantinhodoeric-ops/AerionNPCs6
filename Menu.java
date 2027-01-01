package pt.aerion;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Base (só no cliente) de todos os ecrãs: painel escuro, botões planos e caixas de texto. */
public abstract class Menu extends Screen {
    static final int FUNDO = 0xF0121216, PAINEL = 0xFF1D1D24, BOTAO = 0xFF2B2B36, SOBRE = 0xFF414154,
            ATIVO = 0xFF2F7D4F, PERIGO = 0xFF8A2F2F, BRANCO = 0xFFFFFFFF, CINZA = 0xFFA0A0AC, OURO = 0xFFFFD35A;

    private record Zona(int x, int y, int w, int h, Runnable acao) {
        boolean tem(double mx, double my) { return mx >= x && my >= y && mx < x + w && my < y + h; }
    }

    private final List<Zona> zonas = new ArrayList<>();
    protected JsonObject dados;
    protected int px, py, pw, ph, scroll;
    private float escala = 1;

    protected Menu(JsonObject dados) {
        super(Component.literal(dados.get("nome").getAsString()));
        this.dados = dados;
    }

    /** Novos dados do servidor sem perder o separador nem o scroll. */
    void atualizar(JsonObject novos) { dados = novos; rebuildWidgets(); }

    @Override protected void init() {
        escala = Math.min(1f, Math.min(width / 456f, height / 266f));
        int largura = Math.round(width / escala), altura = Math.round(height / escala);
        pw = Math.min(largura - 16, 440);
        ph = Math.min(altura - 16, 250);
        px = (largura - pw) / 2;
        py = (altura - ph) / 2;
        campos();
    }

    protected void campos() {}

    /** Para janelas pequenas que não precisam de encolher. */
    protected void semEscala() { escala = 1; }

    protected float escala() { return escala; }

    @Override public void render(GuiGraphics g, int mx, int my, float parcial) {
        g.pose().pushPose();
        g.pose().scale(escala, escala, 1);
        super.render(g, (int) (mx / escala), (int) (my / escala), parcial);
        g.pose().popPose();
    }
    protected abstract void desenhar(GuiGraphics g, int mx, int my);

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float parcial) {
        zonas.clear();
        g.fill(px, py, px + pw, py + ph, FUNDO);
        desenhar(g, mx, my);
    }

    protected EditBox caixa(int x, int y, int w, String valor, int max) {
        EditBox c = new EditBox(font, x, y, w, 16, Component.empty());
        c.setMaxLength(max);
        c.setValue(valor);
        addRenderableWidget(c);
        return c;
    }

    protected void zona(int x, int y, int w, int h, Runnable acao) { zonas.add(new Zona(x, y, w, h, acao)); }

    protected void botao(GuiGraphics g, int mx, int my, int x, int y, int w, Component texto, int cor, Runnable acao) {
        boolean sobre = mx >= x && my >= y && mx < x + w && my < y + 18;
        g.fill(x, y, x + w, y + 18, sobre ? SOBRE : cor);
        centro(g, texto, x + w / 2, y + 5, w - 4, BRANCO);
        zona(x, y, w, 18, acao);
    }

    protected void botao(GuiGraphics g, int mx, int my, int x, int y, int w, String texto, int cor, Runnable acao) {
        botao(g, mx, my, x, y, w, Component.literal(texto), cor, acao);
    }

    protected void texto(GuiGraphics g, String t, int x, int y, int cor) { g.drawString(font, t, x, y, cor, false); }

    protected void centro(GuiGraphics g, Component t, int cx, int y, int max, int cor) {
        String s = t.getString();
        if (font.width(s) > max) s = font.plainSubstrByWidth(s, max - 6) + "..";
        g.drawString(font, s, cx - font.width(s) / 2, y, cor, false);
    }

    protected ItemStack item(JsonElement json) {
        return ItemStack.CODEC.parse(minecraft.level.registryAccess().createSerializationContext(JsonOps.INSTANCE), json)
                .result().orElse(ItemStack.EMPTY);
    }

    protected void enviar(String a, Object... pares) {
        JsonObject o = new JsonObject();
        o.addProperty("a", a);
        o.addProperty("npc", dados.get("npc").getAsString());
        for (int i = 0; i < pares.length; i += 2) {
            Object v = pares[i + 1];
            if (v instanceof Boolean b) o.addProperty((String) pares[i], b);
            else if (v instanceof Number n) o.addProperty((String) pares[i], n);
            else o.addProperty((String) pares[i], v.toString());
        }
        ClientPlayNetworking.send(new Rede.Acao(o.toString()));
    }

    @Override public boolean mouseClicked(double ratoX, double ratoY, int botao) {
        double mx = ratoX / escala, my = ratoY / escala;
        if (botao == 0) for (Zona z : zonas) if (z.tem(mx, my)) { z.acao().run(); return true; }
        return super.mouseClicked(mx, my, botao);
    }

    @Override public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll = Math.max(0, scroll - (int) Math.signum(sy));
        return true;
    }

    @Override public boolean isPauseScreen() { return false; }
}
