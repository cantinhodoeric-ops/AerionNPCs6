package pt.aerion;

import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.pokemon.Species;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

import java.util.UUID;

public class NpcManager {
    public static int criar(ServerPlayer p, String especie, String nome) {
        ServerLevel mundo = p.serverLevel();
        Mob npc;
        if (especie == null) {
            npc = new HumanNpc(AerionMod.HUMANO, mundo);
        } else {
            Species s = Precos.especie(especie);
            if (s == null) { AerionMod.msg(p, "Não conheço esse Pokémon: " + especie); return 0; }
            npc = PokemonProperties.Companion
                    .parse(s.getResourceIdentifier() + " level=50 uncatchable").createEntity(mundo, null);
        }
        npc.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot() + 180, 0);
        npc.setYBodyRot(npc.getYRot());
        npc.setYHeadRot(npc.getYRot());

        Dados.Npc n = new Dados.Npc();
        n.especie = especie;
        n.nome = nome;
        Dados.get().npcs.put(npc.getStringUUID(), n);
        preparar(npc, n);
        mundo.addFreshEntity(npc);
        Dados.guardar();
        AerionMod.msg(p, "NPC criado. Agacha-te e clica nele para o configurar.");
        return 1;
    }

    /** Chamado ao criar e sempre que o NPC volta a ser carregado. */
    static void preparar(Entity e, Dados.Npc n) {
        if (e instanceof Mob m) {
            m.setNoAi(true);
            m.setPersistenceRequired();
        }
        e.setInvulnerable(true);
        if (e instanceof HumanNpc h) h.setSkin(n.skin == null ? "" : n.skin);
        e.setCustomName(Component.literal(n.nome));
        e.setCustomNameVisible(true);
        // Impede que o NPC Pokémon seja desafiado como se fosse selvagem
        if (e instanceof PokemonEntity pk && pk.getBusyLocks().isEmpty()) pk.getBusyLocks().add("aerion");
    }

    static void som(MinecraftServer server) {
        for (ServerLevel mundo : server.getAllLevels())
            for (String id : Dados.get().npcs.keySet())
                if (mundo.getEntity(UUID.fromString(id)) instanceof PokemonEntity pk) pk.cry();
    }

    static void renomear(ServerPlayer p, UUID id, String nome) {
        Entity e = p.serverLevel().getEntity(id);
        if (e != null) e.setCustomName(Component.literal(nome));
    }

    static void apagar(ServerPlayer p, UUID id) {
        Entity e = p.serverLevel().getEntity(id);
        if (e != null) e.discard();
        Dados.get().npcs.remove(id.toString());
        Dados.guardar();
        AerionMod.msg(p, "NPC apagado.");
    }
}
