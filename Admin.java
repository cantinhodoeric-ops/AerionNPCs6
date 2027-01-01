package pt.aerion;

import com.cobblemon.mod.common.pokemon.Species;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.*;

/** Configuração do NPC (só OP). */
public class Admin {
    static void abrir(ServerPlayer p, UUID id) {
        Dados.Npc n = Dados.get().npcs.get(id.toString());
        if (n == null) return;
        JsonObject o = Loja.base(p, id, n, "config");
        o.addProperty("dialogo", n.dialogo);
        o.addProperty("voz", n.voz);
        o.addProperty("skin", n.skin == null ? "" : n.skin);
        o.addProperty("humano", n.especie == null);
        o.addProperty("batalha", n.batalha.name());
        o.addProperty("aleatorio", n.aleatorio);
        o.addProperty("qtd", n.qtd);
        o.addProperty("min", n.nivelMin);
        o.addProperty("max", n.nivelMax);
        JsonArray equipa = new JsonArray();
        n.equipa.forEach(equipa::add);
        o.add("equipa", equipa);
        JsonArray especies = new JsonArray();
        for (Species s : Precos.especies()) especies.add(Precos.id(s));
        o.add("especies", especies);
        JsonArray categorias = new JsonArray();
        for (Precos.Categoria c : Precos.Categoria.values()) {
            JsonObject x = new JsonObject();
            x.addProperty("id", c.name());
            x.addProperty("nome", c.nome);
            x.addProperty("ativa", n.compraCategorias.contains(c.name()));
            categorias.add(x);
        }
        o.add("categorias", categorias);
        o.addProperty("numTms", n.tms.size());
        o.add("itens", Loja.itensJson(p, n));
        Rede.enviar(p, o);
    }

    private static void abrirTms(ServerPlayer p, UUID id, Dados.Npc n) {
        JsonObject o = Loja.base(p, id, n, "tmsAdmin");
        o.add("lista", Loja.tmsJson(p, n, true));
        Rede.enviar(p, o);
    }

    static void acao(ServerPlayer p, UUID id, Dados.Npc n, String a, JsonObject o) {
        switch (a) {
            case "config" -> { }
            case "tms" -> { abrirTms(p, id, n); return; }
            case "tm" -> {
                String golpe = o.get("golpe").getAsString();
                if (n.tms.remove(golpe) == null) {
                    long preco = preco(o.get("preco").getAsString());
                    for (Loja.Tm t : Loja.todasTms())
                        if (t.golpe().equals(golpe)) n.tms.put(golpe, preco >= 0 ? preco : t.preco());
                }
                Dados.guardar();
                abrirTms(p, id, n);
                return;
            }
            case "voz" -> n.voz = !n.voz;
            case "tmTodas" -> {
                List<Loja.Tm> todas = Loja.todasTms();
                // Se já estão todas à venda, o botão desliga-as
                if (todas.stream().allMatch(t -> n.tms.containsKey(t.golpe()))) n.tms.clear();
                else todas.forEach(t -> n.tms.putIfAbsent(t.golpe(), t.preco()));
                Dados.guardar();
                abrirTms(p, id, n);
                return;
            }
            case "geral" -> {
                String nome = o.get("nome").getAsString().trim();
                String skin = o.get("skin").getAsString().trim();
                if (!nome.isEmpty()) { n.nome = nome; NpcManager.renomear(p, id, nome); }
                n.dialogo = o.get("dialogo").getAsString();
                if (n.especie == null) {
                    if (skin.isEmpty() || skin.matches("[A-Za-z0-9_]{3,16}") || skin.matches("(slim )?https://\\S+")) {
                        n.skin = skin;
                        if (p.serverLevel().getEntity(id) instanceof HumanNpc h) h.setSkin(skin);
                    } else AerionMod.msg(p, "Skin inválida: usa um nick ou um URL https.");
                }
            }
            case "equipaAdd" -> {
                String esp = o.get("especie").getAsString().toLowerCase(Locale.ROOT).trim();
                int nivel = numero(o.get("nivel").getAsString());
                if (n.equipa.size() >= 6) AerionMod.msg(p, "A equipa já tem 6 Pokémon.");
                else if (Precos.especie(esp) == null || nivel < 1 || nivel > 100)
                    AerionMod.msg(p, "Nome do Pokémon ou nível inválido.");
                else { n.equipa.add(esp + " " + nivel); n.aleatorio = false; }
            }
            case "equipaRem" -> {
                int i = o.get("i").getAsInt();
                if (i >= 0 && i < n.equipa.size()) n.equipa.remove(i);
            }
            case "batalha" -> n.batalha = Dados.Batalha.values()[(n.batalha.ordinal() + 1) % 3];
            case "aleatoria" -> {
                int q = numero(o.get("qtd").getAsString()), min = numero(o.get("min").getAsString()),
                        max = numero(o.get("max").getAsString());
                if (q < 1 || q > 6 || min < 1 || max > 100 || min > max)
                    AerionMod.msg(p, "Quantidade 1-6 e níveis 1-100.");
                else {
                    n.qtd = q; n.nivelMin = min; n.nivelMax = max;
                    n.aleatorio = o.get("on").getAsBoolean();
                }
            }
            case "categoria" -> {
                String c = o.get("c").getAsString();
                Precos.Categoria.valueOf(c);
                if (!n.compraCategorias.remove(c)) n.compraCategorias.add(c);
            }
            case "itemAdd" -> {
                int slot = o.get("slot").getAsInt();
                long preco = preco(o.get("preco").getAsString().trim());
                int stock = numero(o.get("stock").getAsString().trim());
                if (slot < 0 || slot >= p.getInventory().items.size()) return;
                ItemStack s = p.getInventory().items.get(slot);
                if (s.isEmpty() || preco < 0 || (stock != -1 && stock < 1))
                    AerionMod.msg(p, "Item, preço (ex: 5k) ou stock (-1 ou mais de 0) inválido.");
                else {
                    Dados.Venda v = new Dados.Venda();
                    v.item = Loja.item(p, s.copy());
                    v.preco = preco;
                    v.stock = stock;
                    n.vendas.add(v);
                }
            }
            case "itemRem" -> n.vendas.removeIf(v -> v.id.equals(o.get("id").getAsString()));
            case "apagar" -> { NpcManager.apagar(p, id); return; }
            default -> { return; }
        }
        Dados.guardar();
        abrir(p, id);
    }

    static int numero(String s) {
        try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return -999; }
    }

    /** Aceita 5000, 5k, 1.5k ou 1,5k. */
    static long preco(String s) {
        s = s.toLowerCase(Locale.ROOT).trim().replace(" ", "");
        if (!s.endsWith("k") && s.matches("\\d{1,3}([.,]\\d{3})+")) s = s.replace(".", "").replace(",", "");
        s = s.replace(',', '.');
        int mult = 1;
        if (s.endsWith("k")) { mult = 1000; s = s.substring(0, s.length() - 1); }
        if (!s.matches("\\d{1,12}(\\.\\d{1,3})?")) return -1;
        return Math.round(Double.parseDouble(s) * mult);
    }
}
