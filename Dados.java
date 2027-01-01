package pt.aerion;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Tudo o que é guardado no ficheiro aerion_npcs.json dentro da pasta do mundo. */
public class Dados {
    public enum Batalha { DESLIGADA, AO_INTERAGIR, BOTAO }

    public static class Venda {
        public String id = UUID.randomUUID().toString();
        public JsonElement item;
        public long preco;
        public int stock; // -1 = ilimitado; limite por jogador, para sempre
        public Map<String, Integer> compras = new HashMap<>();
    }

    public static class Npc {
        public String nome = "NPC";
        public String especie; // null = humano
        public String skin = "";
        public boolean voz = true;
        public String dialogo = "Olá! Em que posso ajudar?";
        public Batalha batalha = Batalha.DESLIGADA;
        public boolean aleatorio = false;
        public int qtd = 3, nivelMin = 10, nivelMax = 30;
        public List<String> equipa = new ArrayList<>(); // "especie nivel"
        public List<Venda> vendas = new ArrayList<>();
        public List<String> compraCategorias = new ArrayList<>(); // Pokémon que o NPC aceita comprar
        public Map<String, Long> tms = new LinkedHashMap<>(); // golpe -> preço
    }

    public Map<String, Long> saldos = new HashMap<>();
    public Map<String, Npc> npcs = new HashMap<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Dados atual = new Dados();
    private static Path ficheiro;

    public static Dados get() { return atual; }

    public static void carregar(MinecraftServer server) {
        ficheiro = server.getWorldPath(LevelResource.ROOT).resolve("aerion_npcs.json");
        atual = new Dados();
        if (!Files.exists(ficheiro)) return;
        try {
            Dados d = GSON.fromJson(Files.readString(ficheiro), Dados.class);
            if (d != null) atual = d;
        } catch (IOException | RuntimeException e) {
            // Não continuar com dados vazios: a próxima gravação apagava as lojas todas
            throw new IllegalStateException("aerion_npcs.json ilegível", e);
        }
    }

    public static void guardar() {
        if (ficheiro == null) return;
        try {
            Path tmp = ficheiro.resolveSibling("aerion_npcs.json.tmp");
            Files.writeString(tmp, GSON.toJson(atual));
            Files.move(tmp, ficheiro, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static long saldo(UUID id) { return atual.saldos.getOrDefault(id.toString(), 0L); }

    public static boolean pagar(UUID id, long valor) {
        if (saldo(id) < valor) return false;
        atual.saldos.put(id.toString(), saldo(id) - valor);
        guardar();
        return true;
    }
}
