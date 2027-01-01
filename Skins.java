package pt.aerion;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.SkullBlockEntity;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;

/** Só no cliente: descarrega e guarda em memória as skins dos NPCs. */
public class Skins {
    public record Skin(ResourceLocation textura, boolean fina) {}

    private static final Skin STEVE = new Skin(
            ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png"), false);
    private static final Map<String, Skin> URLS = new HashMap<>();
    private static final Map<String, Optional<GameProfile>> NICKS = new HashMap<>();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(10)).build();

    public static Skin obter(String valor) {
        if (valor.isEmpty()) return STEVE;
        boolean fina = valor.startsWith("slim ");
        String s = fina ? valor.substring(5) : valor;
        return s.startsWith("https://") ? porUrl(valor, s, fina) : porNick(s);
    }

    private static Skin porNick(String nick) {
        if (!NICKS.containsKey(nick)) {
            NICKS.put(nick, Optional.empty());
            SkullBlockEntity.fetchGameProfile(nick).thenAccept(
                    perfil -> Minecraft.getInstance().execute(() -> NICKS.put(nick, perfil)));
        }
        Optional<GameProfile> perfil = NICKS.get(nick);
        if (perfil.isEmpty()) return STEVE;
        PlayerSkin skin = Minecraft.getInstance().getSkinManager().getInsecureSkin(perfil.get());
        return new Skin(skin.texture(), skin.model() == PlayerSkin.Model.SLIM);
    }

    private static Skin porUrl(String chave, String url, boolean fina) {
        Skin pronta = URLS.get(chave);
        if (pronta != null) return pronta;
        URLS.put(chave, STEVE); // enquanto descarrega, e se falhar
        try {
            HttpRequest pedido = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15)).build();
            HTTP.sendAsync(pedido, HttpResponse.BodyHandlers.ofInputStream()).thenAccept(r -> {
                try (InputStream in = r.body()) {
                    byte[] dados = in.readNBytes(200_001);
                    if (r.statusCode() != 200 || dados.length > 200_000) return;
                    NativeImage img = NativeImage.read(new java.io.ByteArrayInputStream(dados));
                    if (img.getWidth() != 64 || img.getHeight() != 64) { img.close(); return; }
                    Minecraft.getInstance().execute(() -> {
                        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(
                                "aerion", "skins/" + Integer.toHexString(chave.hashCode()));
                        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(img));
                        URLS.put(chave, new Skin(id, fina));
                    });
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        } catch (IllegalArgumentException e) {
            e.printStackTrace();
        }
        return STEVE;
    }
}
