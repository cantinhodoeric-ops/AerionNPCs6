package pt.aerion;

import com.cobblemon.mod.common.api.battles.model.actor.ActorType;
import com.cobblemon.mod.common.api.battles.model.actor.AIBattleActor;
import com.cobblemon.mod.common.api.battles.model.actor.EntityBackedBattleActor;
import com.cobblemon.mod.common.api.battles.model.ai.BattleAI;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.api.types.ElementalType;
import com.cobblemon.mod.common.battles.*;
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor;
import com.cobblemon.mod.common.battles.ai.StrongBattleAI;
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import com.cobblemon.mod.common.util.PlayerExtensionsKt;
import kotlin.Unit;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.*;

public class Batalha {
    private static final Map<UUID, List<BattlePokemon>> ATIVAS = new HashMap<>();
    private static final Random R = new Random();

    /** Para cada tipo atacante, os tipos contra os quais é super eficaz. */
    private static final Map<String, String> FORTE = Map.ofEntries(
        Map.entry("fire", "grass ice bug steel"), Map.entry("water", "fire ground rock"),
        Map.entry("grass", "water ground rock"), Map.entry("electric", "water flying"),
        Map.entry("ice", "grass ground flying dragon"), Map.entry("fighting", "normal ice rock dark steel"),
        Map.entry("poison", "grass fairy"), Map.entry("ground", "fire electric poison rock steel"),
        Map.entry("flying", "grass fighting bug"), Map.entry("psychic", "fighting poison"),
        Map.entry("bug", "grass psychic dark"), Map.entry("rock", "fire ice flying bug"),
        Map.entry("ghost", "psychic ghost"), Map.entry("dragon", "dragon"),
        Map.entry("dark", "psychic ghost"), Map.entry("steel", "ice rock fairy"),
        Map.entry("fairy", "fighting dragon dark"));

    static boolean vantagem(Pokemon meu, Pokemon dele) {
        for (ElementalType a : meu.getTypes()) {
            List<String> fortes = List.of(FORTE.getOrDefault(a.getName().toLowerCase(Locale.ROOT), "").split(" "));
            for (ElementalType d : dele.getTypes())
                if (fortes.contains(d.getName().toLowerCase(Locale.ROOT))) return true;
        }
        return false;
    }

    /** Primeiro os que têm vantagem (sorteados entre si), depois os restantes ao calhas. */
    static BattlePokemon melhor(List<BattlePokemon> opcoes, Pokemon alvo) {
        List<BattlePokemon> boas = opcoes.stream()
                .filter(b -> vantagem(b.getEffectedPokemon(), alvo)).toList();
        List<BattlePokemon> de = boas.isEmpty() ? opcoes : boas;
        return de.get(R.nextInt(de.size()));
    }

    static class Treinador extends AIBattleActor implements EntityBackedBattleActor<LivingEntity> {
        private final LivingEntity npc;
        private final String nome;

        Treinador(LivingEntity npc, String nome, List<BattlePokemon> equipa, BattleAI ia) {
            super(npc.getUUID(), equipa, ia);
            this.npc = npc;
            this.nome = nome;
        }

        @Override public LivingEntity getEntity() { return npc; }
        @Override public Vec3 getInitialPos() { return npc.position(); }
        @Override public ActorType getType() { return ActorType.NPC; }
        @Override public MutableComponent getName() { return Component.literal(nome); }
        @Override public MutableComponent nameOwned(String p) { return Component.literal(p + " (" + nome + ")"); }
    }

    /** IA: troca para quem tem vantagem; no resto decide a IA forte do Cobblemon. */
    static BattleAI ia() {
        BattleAI base = new StrongBattleAI(5);
        return (BattleAI) Proxy.newProxyInstance(BattleAI.class.getClassLoader(), new Class<?>[]{BattleAI.class},
            (proxy, metodo, args) -> {
                if (metodo.getName().equals("choose")) {
                    ActiveBattlePokemon ativo = null;
                    ShowdownMoveset golpes = null;
                    boolean forcada = false;
                    for (Object a : args) {
                        if (a instanceof ActiveBattlePokemon x) ativo = x;
                        if (a instanceof ShowdownMoveset x) golpes = x;
                        if (a instanceof Boolean x) forcada = x;
                    }
                    UUID troca = ativo == null ? null : troca(ativo, golpes, forcada);
                    if (troca != null) return new SwitchActionResponse(troca);
                }
                try {
                    return metodo.invoke(base, args);
                } catch (InvocationTargetException e) {
                    throw e.getCause();
                }
            });
    }

    static UUID troca(ActiveBattlePokemon ativo, ShowdownMoveset golpes, boolean forcada) {
        if (!forcada && (golpes == null || golpes.getTrapped())) return null;
        var inimigos = ativo.getSide().getOppositeSide().getActivePokemon();
        if (inimigos.isEmpty() || inimigos.get(0).getBattlePokemon() == null) return null;
        Pokemon alvo = inimigos.get(0).getBattlePokemon().getEffectedPokemon();

        Set<UUID> emCampo = new HashSet<>();
        for (ActiveBattlePokemon a : ativo.getActor().getActivePokemon())
            if (a.getBattlePokemon() != null) emCampo.add(a.getBattlePokemon().getUuid());
        List<BattlePokemon> banco = ativo.getActor().getPokemonList().stream()
                .filter(b -> b.getHealth() > 0 && !emCampo.contains(b.getUuid())).toList();
        if (banco.isEmpty()) return null;

        if (forcada) return melhor(banco, alvo).getUuid();
        BattlePokemon atual = ativo.getBattlePokemon();
        if (atual == null || vantagem(atual.getEffectedPokemon(), alvo)) return null;
        List<BattlePokemon> boas = banco.stream().filter(b -> vantagem(b.getEffectedPokemon(), alvo)).toList();
        return boas.isEmpty() ? null : boas.get(R.nextInt(boas.size())).getUuid();
    }

    static List<String> equipaDe(Dados.Npc n) {
        if (!n.aleatorio) return n.equipa;
        List<Species> todas = Precos.especies();
        List<String> l = new ArrayList<>();
        for (int i = 0; i < n.qtd; i++)
            l.add(Precos.id(todas.get(R.nextInt(todas.size()))) + " "
                    + (n.nivelMin + R.nextInt(n.nivelMax - n.nivelMin + 1)));
        return l;
    }

    public static void iniciar(ServerPlayer p, UUID id) {
        Dados.Npc n = Dados.get().npcs.get(id.toString());
        Entity e = p.serverLevel().getEntity(id);
        if (n == null || !(e instanceof LivingEntity npc)) return;
        if (BattleRegistry.INSTANCE.getBattleByParticipatingPlayer(p) != null) return;

        List<BattlePokemon> minha = new ArrayList<>(
                PlayerExtensionsKt.party(p).toBattleTeam(false, false, null));
        minha.sort(Comparator.comparingInt(b -> b.getHealth() > 0 ? 0 : 1));
        if (minha.isEmpty() || minha.get(0).getHealth() <= 0) {
            AerionMod.msg(p, "Não tens nenhum Pokémon capaz de lutar.");
            return;
        }

        List<BattlePokemon> dele = new ArrayList<>();
        for (String s : equipaDe(n)) {
            String[] x = s.split(" ");
            Pokemon pk = PokemonProperties.Companion
                    .parse(x[0] + " level=" + x[1] + " uncatchable").create(null);
            dele.add(new BattlePokemon(pk, pk, entidade -> { entidade.discard(); return Unit.INSTANCE; }));
        }
        if (dele.isEmpty()) { AerionMod.msg(p, "Este NPC ainda não tem equipa."); return; }

        Collections.shuffle(dele);
        BattlePokemon primeiro = melhor(dele, minha.get(0).getEffectedPokemon());
        dele.remove(primeiro);
        dele.add(0, primeiro);

        var resultado = BattleRegistry.INSTANCE.startBattle(
                BattleFormat.Companion.getGEN_9_SINGLES(),
                new BattleSide(new PlayerBattleActor(p.getUUID(), minha)),
                new BattleSide(new Treinador(npc, n.nome, dele, ia())),
                true);
        if (resultado instanceof SuccessfulBattleStart ok) ATIVAS.put(ok.getBattle().getBattleId(), dele);
        else AerionMod.msg(p, "Não foi possível começar a batalha.");
    }

    /** Quando a batalha acaba, apaga os Pokémon do NPC que ficaram no mundo. */
    static void limpar() {
        ATIVAS.entrySet().removeIf(b -> {
            if (BattleRegistry.INSTANCE.getBattle(b.getKey()) != null) return false;
            b.getValue().forEach(x -> { if (x.getEntity() != null) x.getEntity().discard(); });
            return true;
        });
    }
}
