package pt.aerion;

import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/** Traduz o diálogo (escrito em português) com o serviço gratuito MyMemory. Se falhar, fica o original. */
public class Tradutor {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private static final Map<String, String> CACHE = new ConcurrentHashMap<>();

    static CompletableFuture<String> traduzir(String texto, String idiomaJogador) {
        String lingua = idiomaJogador.split("_")[0];
        if (idiomaJogador.equals("zh_cn")) lingua = "zh-CN";
        if (idiomaJogador.equals("zh_tw")) lingua = "zh-TW";
        if (lingua.equals("pt") || texto.isBlank()) return CompletableFuture.completedFuture(texto);
        String chave = lingua + "|" + texto;
        String feito = CACHE.get(chave);
        if (feito != null) return CompletableFuture.completedFuture(feito);
        String url = "https://api.mymemory.translated.net/get?q=" + URLEncoder.encode(texto, StandardCharsets.UTF_8)
                + "&langpair=" + URLEncoder.encode("pt|" + lingua, StandardCharsets.UTF_8);
        HttpRequest pedido = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(4)).build();
        return HTTP.sendAsync(pedido, HttpResponse.BodyHandlers.ofString()).thenApply(r -> {
            var json = JsonParser.parseString(r.body()).getAsJsonObject();
            if (json.get("responseStatus").getAsInt() != 200) return texto;
            String t = json.getAsJsonObject("responseData").get("translatedText").getAsString();
            CACHE.put(chave, t);
            return t;
        }).exceptionally(e -> texto);
    }
}
