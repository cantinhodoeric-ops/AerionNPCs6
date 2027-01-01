package pt.aerion;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/** Ecrãs de configuração (só no cliente). */
public class EcrasAdmin {
    /** Opções à esquerda, personagem em cima à direita, definições da opção em baixo à direita. */
    static class Config extends Menu {
        private static final String[] SEPARADORES = {"Geral", "Pokémons do NPC", "Batalha",
                "Vender Pokémons", "TMs", "Itens", "Apagar"};
        private int separador = 0, slot = -1;
        private String aviso = "";
        private EditBox nome, dialogo, skin, qtd, min, max, preco, stock;

        Config(JsonObject d) { super(d); }

        private int dx() { return px + 116; }
        private int dy() { return py + 86; }
        private int dw() { return pw - 122; }

        private String s(String k) { return dados.get(k).getAsString(); }

        @Override protected void campos() {
            if (separador == 0) {
                nome = caixa(dx() + 50, dy() + 8, dw() - 58, s("nome"), 40);
                dialogo = caixa(dx() + 50, dy() + 30, dw() - 58, s("dialogo"), 200);
                if (dados.get("humano").getAsBoolean()) skin = caixa(dx() + 50, dy() + 52, dw() - 58, s("skin"), 500);
                else skin = null;
            } else if (separador == 2) {
                qtd = caixa(dx() + 70, dy() + 52, 40, s("qtd"), 1);
                min = caixa(dx() + 70, dy() + 74, 40, s("min"), 3);
                max = caixa(dx() + 70, dy() + 96, 40, s("max"), 3);
            } else if (separador == 5) {
                preco = caixa(dx() + 176, dy() + 18, dw() - 184, "", 12);
                preco.setValue("500");
                stock = caixa(dx() + 176, dy() + 52, dw() - 184, "-1", 8);
            }
        }

        @Override protected void desenhar(GuiGraphics g, int mx, int my) {
            g.fill(px + 6, py + 6, px + 110, py + ph - 6, PAINEL);
            for (int i = 0; i < SEPARADORES.length; i++) {
                int n = i;
                botao(g, mx, my, px + 10, py + 10 + i * 21, 96, SEPARADORES[i],
                        i == separador ? ATIVO : i == 6 ? PERIGO : BOTAO,
                        () -> { separador = n; scroll = 0; rebuildWidgets(); });
            }
            g.fill(dx(), py + 6, dx() + dw(), py + 82, PAINEL);
            texto(g, "Configurar " + s("nome"), dx() + 6, py + 10, OURO);
            if (minecraft.level.getEntity(dados.get("entidade").getAsInt()) instanceof LivingEntity e) {
                int escala = (int) Math.min(30, 54 / Math.max(0.8f, e.getBbHeight()));
                float f = escala();
                g.pose().pushPose();
                g.pose().scale(1 / f, 1 / f, 1);
                InventoryScreen.renderEntityInInventoryFollowsMouse(g, (int) ((dx() + dw() / 2 - 40) * f),
                        (int) ((py + 18) * f), (int) ((dx() + dw() / 2 + 40) * f), (int) ((py + 80) * f),
                        Math.max(1, (int) (escala * f)), 0.0625f, mx * f, my * f, e);
                g.pose().popPose();
            }
            g.fill(dx(), dy(), dx() + dw(), py + ph - 6, PAINEL);
            switch (separador) {
                case 0 -> geral(g, mx, my);
                case 1 -> {
                    texto(g, "Equipa atual: " + dados.getAsJsonArray("equipa").size() + "/6", dx() + 8, dy() + 10, BRANCO);
                    botao(g, mx, my, dx() + 8, dy() + 24, 150, "Escolher Pokémons", ATIVO,
                            () -> minecraft.setScreen(new Equipa(dados)));
                }
                case 2 -> batalha(g, mx, my);
                case 3 -> categorias(g, mx, my);
                case 4 -> {
                    texto(g, "TMs à venda: " + dados.get("numTms").getAsInt(), dx() + 8, dy() + 10, BRANCO);
                    botao(g, mx, my, dx() + 8, dy() + 24, 150, "Escolher TMs", ATIVO, () -> enviar("admin.tms"));
                }
                case 5 -> itens(g, mx, my);
                default -> {
                    texto(g, "Apagar este NPC? Não há como desfazer.", dx() + 8, dy() + 10, BRANCO);
                    botao(g, mx, my, dx() + 8, dy() + 26, 150, "Sim, apagar", PERIGO,
                            () -> { enviar("admin.apagar"); onClose(); });
                }
            }
        }

        private void geral(GuiGraphics g, int mx, int my) {
            texto(g, "Nome", dx() + 8, dy() + 12, CINZA);
            texto(g, "Diálogo", dx() + 8, dy() + 34, CINZA);
            if (skin != null) {
                texto(g, "Skin", dx() + 8, dy() + 56, CINZA);
                texto(g, "Nick ou URL https (slim URL = braços finos)", dx() + 8, dy() + 74, CINZA);
            }
            boolean voz = dados.get("voz").getAsBoolean();
            botao(g, mx, my, dx() + 114, dy() + 90, 100, "Voz: " + (voz ? "SIM" : "NÃO"), voz ? ATIVO : BOTAO,
                    () -> enviar("admin.voz"));
            botao(g, mx, my, dx() + 8, dy() + 90, 100, "Guardar", ATIVO, () -> enviar("admin.geral",
                    "nome", nome.getValue(), "dialogo", dialogo.getValue(),
                    "skin", skin == null ? "" : skin.getValue()));
        }

        private void batalha(GuiGraphics g, int mx, int my) {
            String modo = switch (s("batalha")) {
                case "AO_INTERAGIR" -> "Ao interagir";
                case "BOTAO" -> "Botão no menu";
                default -> "Desligada";
            };
            botao(g, mx, my, dx() + 8, dy() + 6, 160, "Batalha: " + modo, BOTAO, () -> enviar("admin.batalha"));
            boolean on = dados.get("aleatorio").getAsBoolean();
            botao(g, mx, my, dx() + 8, dy() + 28, 160, "Equipa aleatória: " + (on ? "SIM" : "NÃO"),
                    on ? ATIVO : BOTAO, () -> aleatoria(!on));
            texto(g, "Quantos", dx() + 8, dy() + 56, CINZA);
            texto(g, "Nível mín.", dx() + 8, dy() + 78, CINZA);
            texto(g, "Nível máx.", dx() + 8, dy() + 100, CINZA);
            botao(g, mx, my, dx() + 120, dy() + 96, 60, "Guardar", ATIVO, () -> aleatoria(on));
        }

        private void aleatoria(boolean on) {
            enviar("admin.aleatoria", "on", on, "qtd", qtd.getValue(), "min", min.getValue(), "max", max.getValue());
        }

        private void categorias(GuiGraphics g, int mx, int my) {
            texto(g, "Que Pokémons este NPC compra aos jogadores:", dx() + 8, dy() + 6, BRANCO);
            JsonArray lista = dados.getAsJsonArray("categorias");
            int w = (dw() - 20) / 2;
            for (int i = 0; i < lista.size(); i++) {
                JsonObject c = lista.get(i).getAsJsonObject();
                botao(g, mx, my, dx() + 8 + (i % 2) * (w + 4), dy() + 18 + (i / 2) * 20, w,
                        c.get("nome").getAsString(), c.get("ativa").getAsBoolean() ? ATIVO : BOTAO,
                        () -> enviar("admin.categoria", "c", c.get("id").getAsString()));
            }
        }

        private void itens(GuiGraphics g, int mx, int my) {
            texto(g, aviso.isEmpty() ? "Clica num item" : aviso, dx() + 8, dy() + 6, aviso.isEmpty() ? CINZA : OURO);
            var inv = minecraft.player.getInventory().items;
            for (int i = 0; i < 36; i++) {
                int n = i, x = dx() + 8 + (i % 9) * 18, y = dy() + 17 + (i / 9) * 18;
                g.fill(x, y, x + 17, y + 17, i == slot ? ATIVO : BOTAO);
                ItemStack st = inv.get(i);
                g.renderItem(st, x, y);
                g.renderItemDecorations(font, st, x, y);
                zona(x, y, 17, 17, () -> slot = n);
            }
            texto(g, "Preço", dx() + 176, dy() + 8, CINZA);
            texto(g, "Stock (-1 = ∞)", dx() + 176, dy() + 42, CINZA);
            botao(g, mx, my, dx() + 176, dy() + 72, dw() - 184, "Pôr à venda", ATIVO, () -> {
                int quantos = Admin.numero(stock.getValue());
                if (slot < 0 || inv.get(slot).isEmpty()) aviso = "Clica num item";
                else if (Admin.preco(preco.getValue()) < 0) aviso = "Escreve o preço";
                else if (quantos != -1 && quantos < 1) aviso = "Stock inválido";
                else {
                    aviso = "";
                    enviar("admin.itemAdd", "slot", slot, "preco", preco.getValue(), "stock", stock.getValue());
                }
            });
            JsonArray lista = dados.getAsJsonArray("itens");
            int linhas = Math.max(1, (py + ph - 8 - (dy() + 94)) / 18);
            scroll = Math.min(scroll, Math.max(0, lista.size() - linhas));
            for (int i = scroll, k = 0; i < lista.size() && k < linhas; i++, k++) {
                JsonObject x = lista.get(i).getAsJsonObject();
                int y = dy() + 94 + k * 18;
                ItemStack st = item(x.get("item"));
                g.renderItem(st, dx() + 8, y);
                texto(g, font.plainSubstrByWidth(st.getHoverName().getString(), dw() - 140)
                        + "  " + x.get("preco").getAsString() + " / " + x.get("stock").getAsString(),
                        dx() + 28, y + 4, BRANCO);
                botao(g, mx, my, dx() + dw() - 26, y - 1, 18, "X", PERIGO,
                        () -> enviar("admin.itemRem", "id", x.get("id").getAsString()));
            }
        }

        @Override void atualizar(JsonObject novos) { slot = -1; super.atualizar(novos); }
    }

    /** "Pokémons do NPC": escreve o nome, escolhe o nível e adiciona. */
    static class Equipa extends Menu {
        private EditBox nome, nivel;
        private String escrito = "", nivelEscrito = "50";

        private boolean sair;

        Equipa(JsonObject d) { super(d); }

        /** Devolve false quando se carregou em Voltar, para abrir a configuração. */
        boolean atualizarEquipa(JsonObject novos) {
            if (sair) return false;
            atualizar(novos);
            return true;
        }

        @Override protected void campos() {
            nome = caixa(px + 8, py + 24, 160, escrito, 40);
            nome.setHint(Component.literal("Nome do Pokémon"));
            nome.setResponder(s -> escrito = s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", ""));
            nivel = caixa(px + 174, py + 24, 36, nivelEscrito, 3);
            nivel.setResponder(s -> nivelEscrito = s);
        }

        private Component especie(String id) { return Component.translatable("cobblemon.species." + id + ".name"); }

        @Override protected void desenhar(GuiGraphics g, int mx, int my) {
            texto(g, "Pokémons do NPC", px + 8, py + 8, OURO);
            botao(g, mx, my, px + 216, py + 23, 70, "Adicionar", ATIVO,
                    () -> enviar("admin.equipaAdd", "especie", escrito, "nivel", nivelEscrito));
            // Sugestões enquanto escreves
            int y = py + 46;
            for (JsonElement e : dados.getAsJsonArray("especies")) {
                String id = e.getAsString();
                if (escrito.isEmpty() || !id.startsWith(escrito)) continue;
                if (y > py + ph - 46) break;
                botao(g, mx, my, px + 8, y, 160, especie(id), BOTAO, () -> nome.setValue(id));
                y += 20;
            }
            JsonArray equipa = dados.getAsJsonArray("equipa");
            for (int i = 0; i < equipa.size(); i++) {
                int n = i;
                String[] x = equipa.get(i).getAsString().split(" ");
                int linha = py + 50 + i * 22;
                g.fill(px + 216, linha, px + pw - 8, linha + 18, PAINEL);
                texto(g, especie(x[0]).getString() + "  Lv." + x[1], px + 222, linha + 5, BRANCO);
                botao(g, mx, my, px + pw - 28, linha, 20, "X", PERIGO, () -> enviar("admin.equipaRem", "i", n));
            }
            botao(g, mx, my, px + 8, py + ph - 22, 70, "Voltar", BOTAO, () -> { sair = true; enviar("admin.config"); });
        }
    }
}
