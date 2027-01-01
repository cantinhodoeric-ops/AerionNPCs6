package pt.aerion;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.pokemon.Species;

import java.util.*;

public class Precos {
    // Preços por escalão: nível 1-15, 16-35, 36-66, 67-100
    public enum Categoria {
        INICIAL("Iniciais", 400, 650, 1000, 1500),
        COMUM("Comuns", 200, 400, 400, 600),
        INCOMUM("Incomuns", 100, 200, 350, 650),
        RARO("Raros", 500, 700, 700, 800),
        ULTRA_RARO("Ultra raros", 1000, 2000, 3000, 4000),
        MITICO("Míticos", 4000, 5000, 7000, 10000),
        LENDARIO("Lendários", 3000, 4000, 5500, 8000),
        FOSSIL("Fósseis", 600, 900, 1300, 1900),
        PARADOXO("Paradoxos", 1500, 2000, 2800, 4000),
        ULTRA_BEAST("Ultra Beasts", 1800, 2500, 3500, 4800),
        UNOWN("Unown", 250, 400, 650, 1000);

        public final String nome;
        public final int[] precos;
        Categoria(String nome, int... precos) { this.nome = nome; this.precos = precos; }
    }

    public static final int[][] ESCALOES = {{1, 15}, {16, 35}, {36, 66}, {67, 100}};

    private static final Set<String> INICIAIS = Set.of((
        "bulbasaur ivysaur venusaur charmander charmeleon charizard squirtle wartortle blastoise " +
        "chikorita bayleef meganium cyndaquil quilava typhlosion totodile croconaw feraligatr " +
        "treecko grovyle sceptile torchic combusken blaziken mudkip marshtomp swampert " +
        "turtwig grotle torterra chimchar monferno infernape piplup prinplup empoleon " +
        "snivy servine serperior tepig pignite emboar oshawott dewott samurott " +
        "chespin quilladin chesnaught fennekin braixen delphox froakie frogadier greninja " +
        "rowlet dartrix decidueye litten torracat incineroar popplio brionne primarina " +
        "grookey thwackey rillaboom scorbunny raboot cinderace sobble drizzile inteleon " +
        "sprigatito floragato meowscarada fuecoco crocalor skeledirge quaxly quaxwell quaquaval").split(" "));

    private static final Set<String> FOSSEIS = Set.of((
        "omanyte omastar kabuto kabutops aerodactyl lileep cradily anorith armaldo cranidos rampardos " +
        "shieldon bastiodon tirtouga carracosta archen archeops tyrunt tyrantrum amaura aurorus " +
        "dracozolt arctozolt dracovish arctovish").split(" "));

    public static String id(Species s) { return s.getResourceIdentifier().getPath(); }

    // A raridade comum/incomum/raro/ultra raro é calculada pela taxa de captura da espécie
    public static Categoria categoria(Species s) {
        String id = id(s);
        Set<String> l = s.getLabels();
        if (id.equals("unown")) return Categoria.UNOWN;
        if (INICIAIS.contains(id)) return Categoria.INICIAL;
        if (l.contains("ultra_beast")) return Categoria.ULTRA_BEAST;
        if (l.contains("mythical")) return Categoria.MITICO;
        if (l.contains("legendary")) return Categoria.LENDARIO;
        if (l.contains("paradox")) return Categoria.PARADOXO;
        if (FOSSEIS.contains(id)) return Categoria.FOSSIL;
        int c = s.getCatchRate();
        if (c >= 190) return Categoria.COMUM;
        if (c >= 100) return Categoria.INCOMUM;
        if (c > 45) return Categoria.RARO;
        return Categoria.ULTRA_RARO;
    }

    public static List<Species> especies() {
        List<Species> lista = new ArrayList<>(PokemonSpecies.INSTANCE.getImplemented());
        lista.sort(Comparator.comparing(Precos::id));
        return lista;
    }

    public static Species especie(String nome) {
        String n = nome.toLowerCase(Locale.ROOT).replace("cobblemon:", "");
        for (Species s : especies()) if (id(s).equals(n)) return s;
        return null;
    }

    private static final Set<String> OHKO = Set.of("fissure", "sheercold", "horndrill", "guillotine");
    private static final Set<String> MULTI = Set.of("bulletseed", "rockblast", "iciclespear", "pinmissile",
            "tailslap", "scaleshot", "bonerush", "watershuriken", "armthrust", "furyswipes");
    private static final Set<String> STATUS_FORTES = Set.of("swordsdance", "nastyplot", "calmmind",
            "dragondance", "quiverdance", "shellsmash", "bulkup", "toxic", "willowisp", "thunderwave",
            "spore", "stealthrock", "spikes", "recover", "roost", "protect", "substitute", "trickroom");

    public static long tm(String golpe, double poder, boolean dragao) {
        long min = dragao ? 4000 : 1500, max = dragao ? 10000 : 6000;
        if (OHKO.contains(golpe)) return max;
        if (MULTI.contains(golpe)) poder *= 3;
        if (poder <= 0) {
            double f = STATUS_FORTES.contains(golpe) ? 0.6 : 0.15;
            return redondo(min + f * (max - min));
        }
        double f = Math.max(0, Math.min(1, (poder - 40) / 90.0));
        return redondo(min + f * (max - min));
    }

    private static long redondo(double v) { return Math.round(v / 100.0) * 100; }
}
