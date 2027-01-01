package pt.aerion;

import com.cobblemon.mod.common.api.moves.MoveTemplate;
import com.cobblemon.mod.common.api.moves.Moves;
import com.cobblemon.mod.common.api.tms.TechnicalMachine;
import com.cobblemon.mod.common.api.types.ElementalType;
import com.cobblemon.mod.common.api.types.ElementalTypes;
import com.cobblemon.mod.common.item.PokemonItem;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.util.PlayerExtensionsKt;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.util.*;

/** O que o jogador faz: falar, vender Pokémon, comprar TMs e itens. */
public class Loja {
    static JsonObject base(ServerPlayer p, UUID id, Dados.Npc n, String ecra) {
        JsonObject o = new JsonObject();
        o.addProperty("ecra", ecra);
        o.addProperty("npc", id.toString());
        o.addProperty("nome", n.nome);
        o.addProperty("saldo", Dados.saldo(p.getUUID()));
        Entity e = p.serverLevel().getEntity(id);
        o.addProperty("entidade", e == null ? -1 : e.getId());
        return o;
    }

    static JsonElement item(ServerPlayer p, ItemStack s) {
        return ItemStack.CODEC.encodeStart(p.registryAccess().createSerializationContext(JsonOps.INSTANCE), s)
                .getOrThrow();
    }

    static ItemStack ler(ServerPlayer p, JsonElement json) {
        return ItemStack.CODEC.parse(p.registryAccess().createSerializationContext(JsonOps.INSTANCE), json)
                .result().orElse(ItemStack.EMPTY);
    }

    static void dialogo(ServerPlayer p, UUID id) {
        Dados.Npc n = Dados.get().npcs.get(id.toString());
        if (n == null) return;
        Tradutor.traduzir(n.dialogo, p.clientInformation().language()).thenAccept(texto -> p.server.execute(() -> {
            boolean luta = n.batalha == Dados.Batalha.AO_INTERAGIR;
            JsonObject o = base(p, id, n, luta ? "balao" : "dialogo");
            o.addProperty("texto", texto);
            o.addProperty("voz", n.voz);
            o.addProperty("vender", !n.compraCategorias.isEmpty());
            o.addProperty("tms", !n.tms.isEmpty());
            o.addProperty("itens", !n.vendas.isEmpty());
            o.addProperty("batalha", n.batalha == Dados.Batalha.BOTAO);
            Rede.enviar(p, o);
            if (luta) Batalha.iniciar(p, id);
        }));
    }

    static void acao(ServerPlayer p, UUID id, Dados.Npc n, String a, JsonObject o) {
        switch (a) {
            case "dialogo" -> dialogo(p, id);
            case "vender" -> ecraVender(p, id, n);
            case "tms" -> ecraTms(p, id, n);
            case "itens" -> ecraItens(p, id, n);
            case "venderPokemon" -> { vender(p, n, o.get("pk").getAsString()); ecraVender(p, id, n); }
            case "comprarTm" -> { comprarTm(p, n, o.get("golpe").getAsString()); ecraTms(p, id, n); }
            case "comprarItem" -> { comprarItem(p, n, o.get("item").getAsString()); ecraItens(p, id, n); }
            case "batalhar" -> { if (n.batalha == Dados.Batalha.BOTAO) Batalha.iniciar(p, id); }
            default -> { }
        }
    }

    // ---------- Vender Pokémon ao NPC ----------
    static long precoDe(Pokemon pk) {
        int i = 0;
        while (i < 3 && pk.getLevel() > Precos.ESCALOES[i][1]) i++;
        return Precos.categoria(pk.getSpecies()).precos[i];
    }

    static void ecraVender(ServerPlayer p, UUID id, Dados.Npc n) {
        JsonArray lista = new JsonArray();
        juntar(p, n, PlayerExtensionsKt.party(p), "Equipa", lista);
        juntar(p, n, PlayerExtensionsKt.pc(p), "PC", lista);
        JsonObject o = base(p, id, n, "vender");
        o.add("lista", lista);
        Rede.enviar(p, o);
    }

    private static void juntar(ServerPlayer p, Dados.Npc n, Iterable<Pokemon> origem, String onde, JsonArray lista) {
        for (Pokemon pk : origem) {
            if (!n.compraCategorias.contains(Precos.categoria(pk.getSpecies()).name())) continue;
            if (lista.size() >= 1500) return;
            JsonObject x = new JsonObject();
            x.addProperty("u", pk.getUuid().toString());
            x.addProperty("esp", Precos.id(pk.getSpecies()));
            x.addProperty("nivel", pk.getLevel());
            x.addProperty("shiny", pk.getShiny());
            x.addProperty("onde", onde);
            x.addProperty("preco", precoDe(pk));
            x.add("item", item(p, PokemonItem.from(pk.getSpecies(), Set.of(), 1, null)));
            lista.add(x);
        }
    }

    static void vender(ServerPlayer p, Dados.Npc n, String uuid) {
        if (BattleCheck.emBatalha(p)) { AerionMod.msg(p, "Não podes vender durante uma batalha."); return; }
        var equipa = PlayerExtensionsKt.party(p);
        var pc = PlayerExtensionsKt.pc(p);
        int naEquipa = 0;
        Pokemon alvo = null;
        boolean daEquipa = false;
        for (Pokemon pk : equipa) {
            naEquipa++;
            if (pk.getUuid().toString().equals(uuid)) { alvo = pk; daEquipa = true; }
        }
        if (alvo == null) for (Pokemon pk : pc) if (pk.getUuid().toString().equals(uuid)) alvo = pk;
        if (alvo == null || !n.compraCategorias.contains(Precos.categoria(alvo.getSpecies()).name())) return;
        if (daEquipa && naEquipa <= 1) { AerionMod.msg(p, "Não podes vender o último Pokémon da equipa."); return; }
        if (!alvo.heldItem().isEmpty()) { AerionMod.msg(p, "Tira primeiro o item que ele está a segurar."); return; }
        long preco = precoDe(alvo);
        boolean saiu = daEquipa ? equipa.remove(alvo) : pc.remove(alvo);
        if (!saiu) return;
        Dados.get().saldos.put(p.getStringUUID(), Dados.saldo(p.getUUID()) + preco);
        Dados.guardar();
        AerionMod.msg(p, "Vendeste o Pokémon por " + preco + ".");
    }

    // ---------- TMs ----------
    record Tm(ItemStack item, String golpe, String tipo, long preco) {}

    static final String[] TIPOS = {"normal", "fire", "water", "grass", "electric", "ice", "fighting", "poison",
            "ground", "flying", "psychic", "bug", "rock", "ghost", "dragon", "dark", "steel", "fairy"};

    private static List<Tm> todas;

    static List<Tm> todasTms() {
        if (todas != null && !todas.isEmpty()) return todas;
        ElementalType[] tipos = {ElementalTypes.NORMAL, ElementalTypes.FIRE, ElementalTypes.WATER,
                ElementalTypes.GRASS, ElementalTypes.ELECTRIC, ElementalTypes.ICE, ElementalTypes.FIGHTING,
                ElementalTypes.POISON, ElementalTypes.GROUND, ElementalTypes.FLYING, ElementalTypes.PSYCHIC,
                ElementalTypes.BUG, ElementalTypes.ROCK, ElementalTypes.GHOST, ElementalTypes.DRAGON,
                ElementalTypes.DARK, ElementalTypes.STEEL, ElementalTypes.FAIRY};
        List<Tm> lista = new ArrayList<>();
        for (int i = 0; i < tipos.length; i++) {
            TechnicalMachine[] tms = TechnicalMachine.Companion
                    .filterTms(null, tipos[i], null, null, true).toArray(TechnicalMachine[]::new);
            for (TechnicalMachine t : tms) {
                MoveTemplate g = golpeDe(t);
                if (g == null) continue;
                lista.add(new Tm(t.createItemStack(), g.getName(), TIPOS[i],
                        Precos.tm(g.getName(), g.getPower(), i == 14)));
            }
        }
        return todas = lista;
    }

    /** Descobre o golpe de uma TM sem depender do nome exato do campo na versão do Cobblemon. */
    static MoveTemplate golpeDe(TechnicalMachine tm) {
        List<Method> metodos = new ArrayList<>(Arrays.asList(tm.getClass().getMethods()));
        metodos.sort(Comparator.comparingInt(x -> x.getName().toLowerCase().contains("move") ? 0 : 1));
        for (Method x : metodos) {
            if (x.getParameterCount() != 0 || !x.getName().startsWith("get") || x.getName().equals("getClass")) continue;
            try {
                Object v = x.invoke(tm);
                if (v instanceof MoveTemplate g) return g;
                if (v == null) continue;
                String s = v.toString();
                MoveTemplate g = Moves.INSTANCE.getByName(s.substring(s.lastIndexOf(':') + 1));
                if (g != null) return g;
            } catch (ReflectiveOperationException ignored) { }
        }
        return null;
    }

    static JsonArray tmsJson(ServerPlayer p, Dados.Npc n, boolean todasAsTms) {
        JsonArray lista = new JsonArray();
        for (Tm t : todasTms()) {
            Long preco = n.tms.get(t.golpe());
            if (preco == null && !todasAsTms) continue;
            JsonObject x = new JsonObject();
            x.addProperty("golpe", t.golpe());
            x.addProperty("tipo", t.tipo());
            x.addProperty("preco", preco != null ? preco : t.preco());
            x.addProperty("ativa", preco != null);
            x.add("item", item(p, t.item()));
            lista.add(x);
        }
        return lista;
    }

    static void ecraTms(ServerPlayer p, UUID id, Dados.Npc n) {
        JsonObject o = base(p, id, n, "tms");
        o.add("lista", tmsJson(p, n, false));
        Rede.enviar(p, o);
    }

    static void comprarTm(ServerPlayer p, Dados.Npc n, String golpe) {
        Long preco = n.tms.get(golpe);
        if (preco == null) return;
        for (Tm t : todasTms()) {
            if (!t.golpe().equals(golpe)) continue;
            if (!Dados.pagar(p.getUUID(), preco)) { AerionMod.msg(p, "Não tens dinheiro suficiente."); return; }
            p.getInventory().placeItemBackInInventory(t.item().copy());
            AerionMod.msg(p, "TM comprada por " + preco + ".");
            return;
        }
    }

    // ---------- Itens ----------
    static JsonArray itensJson(ServerPlayer p, Dados.Npc n) {
        JsonArray lista = new JsonArray();
        for (Dados.Venda v : n.vendas) {
            JsonObject x = new JsonObject();
            x.addProperty("id", v.id);
            x.addProperty("preco", v.preco);
            x.addProperty("stock", v.stock);
            x.addProperty("resta", v.stock < 0 ? -1
                    : Math.max(0, v.stock - v.compras.getOrDefault(p.getStringUUID(), 0)));
            x.add("item", v.item);
            lista.add(x);
        }
        return lista;
    }

    static void ecraItens(ServerPlayer p, UUID id, Dados.Npc n) {
        JsonObject o = base(p, id, n, "itens");
        o.add("lista", itensJson(p, n));
        Rede.enviar(p, o);
    }

    static void comprarItem(ServerPlayer p, Dados.Npc n, String vid) {
        for (Dados.Venda v : n.vendas) {
            if (!v.id.equals(vid)) continue;
            int ja = v.compras.getOrDefault(p.getStringUUID(), 0);
            ItemStack s = ler(p, v.item);
            if (s.isEmpty()) AerionMod.msg(p, "Esse item já não existe.");
            else if (v.stock >= 0 && ja >= v.stock) AerionMod.msg(p, "Já atingiste o limite deste item.");
            else if (!Dados.pagar(p.getUUID(), v.preco)) AerionMod.msg(p, "Não tens dinheiro suficiente.");
            else {
                v.compras.put(p.getStringUUID(), ja + 1);
                Dados.guardar();
                p.getInventory().placeItemBackInInventory(s);
                AerionMod.msg(p, "Compra feita.");
            }
            return;
        }
    }
}

class BattleCheck {
    static boolean emBatalha(ServerPlayer p) {
        return com.cobblemon.mod.common.battles.BattleRegistry.INSTANCE.getBattleByParticipatingPlayer(p) != null;
    }
}
