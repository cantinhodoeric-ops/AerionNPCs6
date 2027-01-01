package pt.aerion;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public class AerionMod implements ModInitializer {
    public static EntityType<HumanNpc> HUMANO;
    private static final Map<UUID, Integer> ULTIMO_CLIQUE = new HashMap<>();

    static void msg(ServerPlayer p, String texto) { p.sendSystemMessage(Component.literal(texto)); }

    @Override
    public void onInitialize() {
        HUMANO = Registry.register(BuiltInRegistries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath("aerion", "humano"),
                EntityType.Builder.<HumanNpc>of(HumanNpc::new, MobCategory.MISC)
                        .sized(0.6f, 1.8f).build("aerion:humano"));
        FabricDefaultAttributeRegistry.register(HUMANO, Mob.createMobAttributes());

        ServerLifecycleEvents.SERVER_STARTING.register(Dados::carregar);
        ServerEntityEvents.ENTITY_LOAD.register((e, mundo) -> {
            Dados.Npc n = Dados.get().npcs.get(e.getStringUUID());
            if (n != null) NpcManager.preparar(e, n);
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 40 == 0) Batalha.limpar();
            if (server.getTickCount() % 400 == 0) NpcManager.som(server);
        });
        Rede.registar();

        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!(player instanceof ServerPlayer p)) return InteractionResult.PASS;
            Dados.Npc n = Dados.get().npcs.get(entity.getStringUUID());
            if (n == null) return InteractionResult.PASS;
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.SUCCESS;
            // O jogo pode enviar o mesmo clique duas vezes
            int agora = p.server.getTickCount();
            Integer antes = ULTIMO_CLIQUE.put(p.getUUID(), agora);
            if (antes != null && agora - antes < 5) return InteractionResult.SUCCESS;

            if (entity instanceof PokemonEntity pk) pk.cry();
            UUID id = entity.getUUID();
            if (p.isShiftKeyDown() && p.hasPermissions(2)) Admin.abrir(p, id);
            else Loja.dialogo(p, id);
            return InteractionResult.SUCCESS;
        });

        CommandRegistrationCallback.EVENT.register((d, registos, ambiente) -> {
            d.register(literal("aerionhumanonpc").requires(s -> s.hasPermission(2))
                    .executes(c -> NpcManager.criar(c.getSource().getPlayerOrException(), null, "Vendedor"))
                    .then(argument("nome", StringArgumentType.greedyString())
                            .executes(c -> NpcManager.criar(c.getSource().getPlayerOrException(), null,
                                    StringArgumentType.getString(c, "nome")))));
            d.register(literal("aerionpokemonnpc").requires(s -> s.hasPermission(2))
                    .then(argument("especie", StringArgumentType.word())
                            .executes(c -> {
                                String e = StringArgumentType.getString(c, "especie").toLowerCase();
                                return NpcManager.criar(c.getSource().getPlayerOrException(), e, e);
                            })));
            d.register(literal("aerionsaldo").executes(c -> {
                ServerPlayer p = c.getSource().getPlayerOrException();
                msg(p, "Tens " + Dados.saldo(p.getUUID()) + " moedas.");
                return 1;
            }));
            d.register(literal("aeriondar").requires(s -> s.hasPermission(2))
                    .then(argument("jogador", EntityArgument.player())
                            .then(argument("valor", LongArgumentType.longArg(-1_000_000_000L, 1_000_000_000L))
                                    .executes(c -> {
                                        ServerPlayer p = EntityArgument.getPlayer(c, "jogador");
                                        long novo = Math.max(0, Dados.saldo(p.getUUID())
                                                + LongArgumentType.getLong(c, "valor"));
                                        Dados.get().saldos.put(p.getStringUUID(), novo);
                                        Dados.guardar();
                                        msg(p, "O teu saldo agora é " + novo + ".");
                                        return 1;
                                    }))));
        });
    }
}
