package pt.aerion;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.*;

/** Ecrãs do jogador (só no cliente). */
public class EcrasJogador {
    static Component t(String chave, Object... args) { return Component.translatable("aerion." + chave, args); }

    /** O mundo continua visível: o balão está por cima do NPC e as opções à direita. */
    static class Dialogo extends Menu {
        Dialogo(JsonObject d) { super(d); }

        @Override public void renderBackground(GuiGraphics g, int mx, int my, float parcial) {
            super.renderBackground(g, mx, my, parcial);
        }

        @Override protected void init() {
            super.init();
            semEscala();
            pw = 140;
            int n = 1;
            for (String k : new String[]{"vender", "tms", "itens", "batalha"}) if (dados.get(k).getAsBoolean()) n++;
            ph = n * 22 + 22;
            px = width - pw - 10;
            py = (height - ph) / 2;
        }

        @Override protected void desenhar(GuiGraphics g, int mx, int my) {
            centro(g, title, px + pw / 2, py + 7, pw - 8, OURO);
            int y = py + 20;
            for (String k : new String[]{"vender", "tms", "itens"}) {
                if (!dados.get(k).getAsBoolean()) continue;
                botao(g, mx, my, px + 6, y, pw - 12, t(k), BOTAO, () -> enviar(k));
                y += 22;
            }
            if (dados.get("batalha").getAsBoolean()) {
                botao(g, mx, my, px + 6, y, pw - 12, t("batalhar"), BOTAO, () -> { enviar("batalhar"); onClose(); });
                y += 22;
            }
            botao(g, mx, my, px + 6, y, pw - 12, t("sair"), PERIGO, this::onClose);
        }

        @Override public void removed() { Balao.limpar(dados.get("entidade").getAsInt()); }
    }

    /** Grelha de cartões escuros: imagem, nome por baixo, preço por baixo do nome. */
    abstract static class Grelha extends Menu {
        static final int CW = 78, CH = 58;
        protected EditBox procura;
        private String filtro = "";

        Grelha(JsonObject d) { super(d); }

        protected int esquerda() { return 8; }

        @Override protected void campos() {
            procura = caixa(px + pw - 128, py + 6, 120, filtro, 40);
            procura.setHint(t("procurar"));
            procura.setResponder(s -> { filtro = s.toLowerCase(Locale.ROOT); scroll = 0; });
        }

        protected abstract boolean mostra(JsonObject x);
        protected abstract Component nome(JsonObject x);
        protected abstract Component preco(JsonObject x);
        protected String extra(JsonObject x) { return ""; }
        protected abstract void clicar(JsonObject x);
        protected int cor(JsonObject x) { return BOTAO; }

        @Override protected void desenhar(GuiGraphics g, int mx, int my) {
            texto(g, title.getString(), px + 8, py + 6, BRANCO);
            texto(g, t("saldo", dados.get("saldo").getAsString()).getString(), px + 8, py + 17, OURO);
            List<JsonObject> lista = new ArrayList<>();
            for (JsonElement e : dados.getAsJsonArray("lista")) {
                JsonObject x = e.getAsJsonObject();
                if (mostra(x) && nome(x).getString().toLowerCase(Locale.ROOT).contains(filtro)) lista.add(x);
            }
            int x0 = px + esquerda(), y0 = py + 30;
            int colunas = Math.max(1, (px + pw - 6 - x0) / CW), linhas = Math.max(1, (ph - 56) / CH);
            scroll = Math.min(scroll, Math.max(0, (lista.size() + colunas - 1) / colunas - linhas));
            if (lista.isEmpty()) texto(g, t("vazio").getString(), x0 + 4, y0 + 8, CINZA);
            for (int i = scroll * colunas, k = 0; i < lista.size() && k < colunas * linhas; i++, k++) {
                JsonObject x = lista.get(i);
                int cx = x0 + (k % colunas) * CW, cy = y0 + (k / colunas) * CH;
                boolean sobre = mx >= cx && my >= cy && mx < cx + CW - 4 && my < cy + CH - 4;
                g.fill(cx, cy, cx + CW - 4, cy + CH - 4, sobre ? SOBRE : cor(x));
                g.renderItem(item(x.get("item")), cx + (CW - 4) / 2 - 8, cy + 4);
                centro(g, nome(x), cx + (CW - 4) / 2, cy + 23, CW - 6, BRANCO);
                centro(g, preco(x), cx + (CW - 4) / 2, cy + 33, CW - 6, OURO);
                centro(g, Component.literal(extra(x)), cx + (CW - 4) / 2, cy + 43, CW - 6, CINZA);
                zona(cx, cy, CW - 4, CH - 4, () -> clicar(x));
            }
            botao(g, mx, my, px + 8, py + ph - 22, 70, t("voltar"), BOTAO, this::voltar);
        }

        protected void voltar() { enviar("dialogo"); onClose(); }
    }

    static class Itens extends Grelha {
        Itens(JsonObject d) { super(d); }
        @Override protected boolean mostra(JsonObject x) { return true; }
        @Override protected Component nome(JsonObject x) { return item(x.get("item")).getHoverName(); }
        @Override protected Component preco(JsonObject x) { return Component.literal(x.get("preco").getAsString()); }
        @Override protected String extra(JsonObject x) {
            int r = x.get("resta").getAsInt();
            return (r < 0 ? t("ilimitado") : t("restam", r)).getString();
        }
        @Override protected void clicar(JsonObject x) { enviar("comprarItem", "item", x.get("id").getAsString()); }
    }

    static class Vender extends Grelha {
        private String escolhido = "";
        Vender(JsonObject d) { super(d); }
        @Override protected boolean mostra(JsonObject x) { return true; }
        @Override protected Component nome(JsonObject x) {
            return Component.translatable("cobblemon.species." + x.get("esp").getAsString() + ".name")
                    .append(x.get("shiny").getAsBoolean() ? " ★" : "");
        }
        @Override protected Component preco(JsonObject x) { return Component.literal(x.get("preco").getAsString()); }
        @Override protected String extra(JsonObject x) {
            return "Lv." + x.get("nivel").getAsInt() + " " + x.get("onde").getAsString();
        }
        @Override protected int cor(JsonObject x) { return x.get("u").getAsString().equals(escolhido) ? PERIGO : BOTAO; }
        @Override protected void clicar(JsonObject x) {
            String u = x.get("u").getAsString();
            if (u.equals(escolhido)) { escolhido = ""; enviar("venderPokemon", "pk", u); }
            else escolhido = u;
        }
        @Override protected void desenhar(GuiGraphics g, int mx, int my) {
            super.desenhar(g, mx, my);
            for (JsonElement e : dados.getAsJsonArray("lista")) {
                JsonObject x = e.getAsJsonObject();
                if (x.get("u").getAsString().equals(escolhido))
                    texto(g, t("confirmar", x.get("preco").getAsString()).getString(), px + 86, py + ph - 17, OURO);
            }
        }
    }

    /** Tipos do lado esquerdo, TMs do lado direito. Para o OP, clicar liga ou desliga a venda. */
    static class Tms extends Grelha {
        private String tipo = "normal";
        private final boolean admin;
        private EditBox precoBox;
        private String precoEscrito = "";

        Tms(JsonObject d) { super(d); admin = d.get("ecra").getAsString().equals("tmsAdmin"); }

        @Override protected int esquerda() { return 92; }

        @Override protected void campos() {
            super.campos();
            if (!admin) return;
            precoBox = caixa(px + pw - 98, py + ph - 21, 90, precoEscrito, 12);
            precoBox.setHint(Component.literal("Preço (auto)"));
            precoBox.setResponder(s -> precoEscrito = s);
        }

        @Override protected boolean mostra(JsonObject x) { return x.get("tipo").getAsString().equals(tipo); }
        @Override protected Component nome(JsonObject x) {
            return Component.translatable("cobblemon.move." + x.get("golpe").getAsString());
        }
        @Override protected Component preco(JsonObject x) { return Component.literal(x.get("preco").getAsString()); }
        @Override protected String extra(JsonObject x) {
            return admin && x.get("ativa").getAsBoolean() ? "À VENDA" : "";
        }
        @Override protected int cor(JsonObject x) { return admin && x.get("ativa").getAsBoolean() ? ATIVO : BOTAO; }
        @Override protected void clicar(JsonObject x) {
            String golpe = x.get("golpe").getAsString();
            if (admin) enviar("admin.tm", "golpe", golpe, "preco", precoEscrito);
            else enviar("comprarTm", "golpe", golpe);
        }
        @Override protected void voltar() {
            if (admin) enviar("admin.config");
            else super.voltar();
        }

        @Override protected void desenhar(GuiGraphics g, int mx, int my) {
            super.desenhar(g, mx, my);
            int alt = Math.max(9, (ph - 56) / Loja.TIPOS.length);
            for (int i = 0; i < Loja.TIPOS.length; i++) {
                String k = Loja.TIPOS[i];
                int y = py + 30 + i * alt;
                g.fill(px + 8, y, px + 86, y + alt - 1, k.equals(tipo) ? ATIVO : PAINEL);
                centro(g, Component.translatable("cobblemon.type." + k), px + 47, y + (alt - 9) / 2, 76, BRANCO);
                zona(px + 8, y, 78, alt - 1, () -> { tipo = k; scroll = 0; });
            }
            if (admin) {
                int y = py + 32 + Loja.TIPOS.length * alt;
                g.fill(px + 8, y, px + 86, y + 12, 0xFF8A6A1F);
                centro(g, Component.literal("Todos"), px + 47, y + 2, 76, BRANCO);
                zona(px + 8, y, 78, 12, () -> enviar("admin.tmTodas"));
            }
        }
    }
}
