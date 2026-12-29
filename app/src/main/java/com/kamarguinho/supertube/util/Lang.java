package com.kamarguinho.supertube.util;

import android.content.Context;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.localization.ContentCountry;
import org.schabi.newpipe.extractor.localization.Localization;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Idioma do app: português (padrão) ou inglês. Os textos fixos ficam em res/values e
 * res/values-en; aqui ficam os textos montados no código (categorias, gêneros, avisos).
 */
public final class Lang {

    public static final String SYSTEM = "";
    public static final String PT = "pt";
    public static final String EN = "en";
    public static final String ES = "es";

    private static volatile boolean english = false;
    private static volatile boolean spanish = false;
    private static final Map<String, String> ES_TEXT = new HashMap<>();
    /** Buscas em espanhol para as categorias (quando o app está em espanhol). */
    private static final Map<String, String> ES_QUERY = new HashMap<>();
    private static final Map<String, String> EN_TEXT = new HashMap<>();
    /** Buscas em inglês para as categorias (quando o app está em inglês). */
    private static final Map<String, String> EN_QUERY = new HashMap<>();

    private Lang() {
    }

    /** Atualiza o idioma a partir da tela atual (chamado em cada tela que abre). */
    public static void update(final Context context) {
        final Locale l = context.getResources().getConfiguration().getLocales().get(0);
        final boolean en = l != null && "en".equals(l.getLanguage());
        final boolean es = l != null && "es".equals(l.getLanguage());
        if (en != english || es != spanish || !configured) {
            english = en;
            spanish = es;
            configured = true;
            final String country = l != null && !l.getCountry().isEmpty() ? l.getCountry()
                    : (en ? "US" : es ? "ES" : "BR");
            // Textos do YouTube ("há 2 dias", "2 days ago", "hace 2 días") no idioma do app
            NewPipe.setupLocalization(en ? new Localization("en", country)
                    : es ? new Localization("es", country)
                    : new Localization("pt", "BR"), new ContentCountry(country));
        }
    }

    private static boolean configured = false;

    public static boolean english() {
        return english;
    }

    public static boolean spanish() {
        return spanish;
    }

    /** "pt", "en" ou "es". */
    public static String code() {
        return english ? EN : spanish ? ES : PT;
    }

    /**
     * Idioma da busca por voz: o idioma em que o app está (português ou inglês),
     * com o sotaque/região do aparelho (ex.: en-IE na Irlanda, pt-BR no Brasil).
     * Assim o que se fala aparece escrito certo na barra de busca.
     */
    public static String voiceTag() {
        final Locale device = android.content.res.Resources.getSystem().getConfiguration()
                .getLocales().get(0);
        final String country = device.getCountry() == null ? "" : device.getCountry();
        if (spanish) {
            final java.util.Set<String> es = new java.util.HashSet<>(java.util.Arrays.asList(
                    "ES", "MX", "AR", "CO", "VE", "CL", "PE", "EC", "UY", "PY", "BO", "CR",
                    "PA", "DO", "GT", "HN", "SV", "NI", "CU", "PR", "US"));
            return "es-" + (es.contains(country) ? country : "ES");
        }
        if (english) {
            // Inglês com a região do aparelho quando for um país de língua inglesa
            final java.util.Set<String> en = new java.util.HashSet<>(java.util.Arrays.asList(
                    "IE", "GB", "US", "CA", "AU", "NZ", "ZA", "IN"));
            return "en-" + (en.contains(country) ? country : "US");
        }
        // Português: de Portugal se o aparelho estiver em pt-PT; senão do Brasil
        return "pt-" + ("PT".equals(country) && "pt".equals(device.getLanguage()) ? "PT" : "BR");
    }

    public static Locale locale() {
        return english ? Locale.ENGLISH : spanish ? Locale.forLanguageTag("es")
                : Locale.forLanguageTag("pt-BR");
    }

    /** Escolha salva ("", "pt" ou "en"). */
    public static String chosen() {
        final LocaleListCompat list = AppCompatDelegate.getApplicationLocales();
        return list.isEmpty() || list.get(0) == null ? SYSTEM : list.get(0).getLanguage();
    }

    /** Troca o idioma do app (as telas se recriam sozinhas). */
    public static void choose(final String lang) {
        AppCompatDelegate.setApplicationLocales(SYSTEM.equals(lang)
                ? LocaleListCompat.getEmptyLocaleList()
                : LocaleListCompat.forLanguageTags(lang));
    }

    /** Traduz um texto montado no código (se o app estiver em inglês). */
    public static String t(final String pt) {
        if (spanish && pt != null) {
            final String es = ES_TEXT.get(pt);
            return es != null ? es : pt;
        }
        if (!english || pt == null) {
            return pt;
        }
        final String en = EN_TEXT.get(pt);
        return en != null ? en : pt;
    }

    /** Busca equivalente em inglês para uma categoria (se o app estiver em inglês). */
    public static String query(final String ptQuery) {
        if (spanish && ptQuery != null) {
            final String es = ES_QUERY.get(ptQuery);
            return es != null ? es : ptQuery;
        }
        if (!english || ptQuery == null) {
            return ptQuery;
        }
        final String en = EN_QUERY.get(ptQuery);
        return en != null ? en : ptQuery;
    }

    /** "1,2 mi" / "1.2M" */
    public static String count(final long n) {
        if (spanish) {
            if (n >= 1_000_000_000L) {
                return compact(n / 1e9) + " mil M";
            } else if (n >= 1_000_000L) {
                return compact(n / 1e6) + " M";
            } else if (n >= 1_000L) {
                return compact(n / 1e3) + " mil";
            }
            return String.valueOf(n);
        }
        if (english) {
            if (n >= 1_000_000_000L) {
                return compact(n / 1e9) + "B";
            } else if (n >= 1_000_000L) {
                return compact(n / 1e6) + "M";
            } else if (n >= 1_000L) {
                return compact(n / 1e3) + "K";
            }
            return String.valueOf(n);
        }
        if (n >= 1_000_000_000L) {
            return compact(n / 1e9) + " bi";
        } else if (n >= 1_000_000L) {
            return compact(n / 1e6) + " mi";
        } else if (n >= 1_000L) {
            return compact(n / 1e3) + " mil";
        }
        return String.valueOf(n);
    }

    private static String compact(final double v) {
        if (v >= 100 || Math.abs(v - Math.round(v)) < 0.05) {
            return String.valueOf(Math.round(v));
        }
        return String.format(locale(), "%.1f", v);
    }

    private static void put(final String pt, final String en) {
        EN_TEXT.put(pt, en);
    }

    private static void es(final String pt, final String es) {
        ES_TEXT.put(pt, es);
    }

    static {
        // Categorias
        put("Em alta", "Trending");
        // Notícias: assuntos e países
        put("Principais", "Top stories");
        put("Futebol", "Football");
        put("Eleições", "Elections");
        put("Política", "Politics");
        put("Economia", "Economy");
        put("Internacional", "World");
        put("Polícia", "Crime");
        put("Saúde", "Health");
        put("Famosos", "Celebrities");
        put("Tempo", "Weather");
        put("Brasil", "Brazil");
        put("Irlanda", "Ireland");
        put("Reino Unido", "United Kingdom");
        put("Estados Unidos", "United States");
        put("Canadá", "Canada");
        put("Itália", "Italy");
        put("Espanha", "Spain");
        put("México", "Mexico");
        put("França", "France");
        put("Alemanha", "Germany");
        put("Mundo", "World");
        put("América Latina", "Latin America");
        put("Colômbia", "Colombia");
        put("Peru", "Peru");
        put("Argentina", "Argentina");
        put("Venezuela", "Venezuela");
        put("Chile", "Chile");
        put("Portugal", "Portugal");

        put("Para você", "For you");
        put("Infantil", "Kids");
        put("Jogos", "Games");
        put("Desenhar", "Drawing");
        put("Slime e DIY", "Slime & DIY");
        put("Animais", "Animals");
        put("Ciência", "Science");
        put("Mágica", "Magic");
        put("Curiosidades", "Fun facts");
        put("Tudo", "All");
        put("Música", "Music");
        put("Jogos", "Gaming");
        put("Notícias", "News");
        put("Ao vivo", "Live");
        put("Podcasts", "Podcasts");
        put("Filmes", "Movies");
        put("Séries", "Series");
        put("Esportes", "Sports");
        put("Humor", "Comedy");
        put("Aprender", "Learning");
        put("Tecnologia", "Tech");
        put("Culinária", "Cooking");
        put("Infantil", "Kids");
        put("Filmes completos", "Full movies");
        put("Filmes e trailers", "Movies and trailers");
        // Gêneros de filmes
        put("Ação", "Action");
        put("Comédia", "Comedy");
        put("Terror", "Horror");
        put("Suspense", "Thriller");
        put("Drama", "Drama");
        put("Aventura", "Adventure");
        put("Ficção científica", "Sci-fi");
        put("Romance", "Romance");
        put("Infantil e animação", "Kids and animation");
        put("Nacional", "Brazilian");
        put("Policial", "Crime");
        put("Guerra", "War");
        put("Faroeste", "Western");
        put("Fé e família", "Faith and family");
        put("Clássicos", "Classics");
        put("Documentários", "Documentaries");
        put("Em inglês", "In English");
        // Séries
        put("Séries dubladas", "Dubbed series");
        put("Ação e aventura", "Action and adventure");
        put("Suspense e mistério", "Thriller and mystery");
        put("Animes", "Anime");
        put("Desenhos", "Cartoons");
        put("Novelas", "Soap operas");
        put("Doramas", "K-dramas");
        put("Séries nacionais", "Brazilian series");
        // Música
        put("Mais tocadas", "Top hits");
        put("Sertanejo", "Sertanejo");
        put("Funk", "Funk");
        put("Pagode e samba", "Pagode and samba");
        put("Forró e piseiro", "Forró");
        put("Gospel", "Gospel");
        put("MPB", "MPB (Brazilian pop)");
        put("Pop", "Pop");
        put("Rock", "Rock");
        put("Eletrônica", "Electronic");
        put("Rap e hip-hop", "Rap and hip-hop");
        put("Românticas", "Love songs");
        put("Anos 80 e 90", "80s and 90s");
        put("Reggae", "Reggae");
        put("Para relaxar", "Chill");
        // Abas do canal
        put("Vídeos", "Videos");
        put("Shorts", "Shorts");
        put("Playlists", "Playlists");
        put("Álbuns", "Albums");
        // Áudio e legendas
        put("original", "original");
        put("dublado", "dubbed");
        put("descrição de áudio", "audio description");
        put("gerada automaticamente", "auto-generated");
        put("Português (tradução automática)", "Portuguese (auto-translated)");
        put("Inglês (tradução automática)", "English (auto-translated)");
        put("Original", "Original");
        put("Vídeo", "Video");
        put("Áudio", "Audio");
        // Avisos
        put("Carregando título…", "Loading title…");
        put("Vídeo indisponível", "Video unavailable");
        put("Não foi possível abrir o arquivo", "Could not open the file");
        put("Não conectado", "Not signed in");
        put("Não foi possível criar o código. Tente de novo.",
                "Could not create the code. Try again.");
        put("Código não encontrado. Confira o número que aparece na TV.",
                "Code not found. Check the number shown on the TV.");
        put("Este e-mail já tem conta. Use \"Entrar\".",
                "This email already has an account. Use \"Sign in\".");
        put("E-mail ou senha incorretos.", "Wrong email or password.");
        put("A senha precisa ter pelo menos 6 caracteres.",
                "The password needs at least 6 characters.");
        put("E-mail inválido.", "Invalid email.");
        put("Muitas tentativas. Espere um pouco e tente de novo.",
                "Too many attempts. Wait a bit and try again.");
        put("Login não ativado no Firebase (ative E-mail/senha e Anônimo).",
                "Sign-in not enabled in Firebase (enable Email/password and Anonymous).");
        put("Página de versões não encontrada. O repositório do GitHub precisa ser público.",
                "Releases page not found. The GitHub repository must be public.");
        put("Nenhum formato de vídeo compatível foi encontrado",
                "No compatible video format was found");
        put("Transmissão ao vivo sem link compatível", "Live stream without a compatible link");
        put("vídeos…", "videos…");

        // Buscas das categorias simples
        EN_QUERY.put("games gameplay", "gaming gameplay");
        EN_QUERY.put("notícias hoje", "news today");
        EN_QUERY.put("ao vivo agora", "live now");
        EN_QUERY.put("podcast", "podcast");
        EN_QUERY.put("esportes melhores momentos", "sports highlights");
        EN_QUERY.put("humor comédia", "comedy sketches");
        EN_QUERY.put("como fazer tutorial", "how to tutorial");
        EN_QUERY.put("tecnologia review", "tech review");
        EN_QUERY.put("receita fácil", "easy recipe");
        EN_QUERY.put("música", "music");
        EN_QUERY.put("trailer filme", "movie trailer");
        EN_QUERY.put("desenho infantil", "kids cartoons");
        EN_QUERY.put("em alta hoje", "trending today");
        // Espanhol
        es("Em alta", "Tendencias");
        es("Para você", "Para ti");
        es("Infantil", "Infantil");
        es("Jogos", "Juegos");
        es("Desenhar", "Dibujar");
        es("Slime e DIY", "Slime y manualidades");
        es("Animais", "Animales");
        es("Ciência", "Ciencia");
        es("Mágica", "Magia");
        es("Curiosidades", "Curiosidades");
        es("Tudo", "Todo");
        es("Música", "Música");
        es("Notícias", "Noticias");
        es("Ao vivo", "En vivo");
        es("Podcasts", "Podcasts");
        es("Filmes", "Películas");
        es("Séries", "Series");
        es("Esportes", "Deportes");
        es("Humor", "Humor");
        es("Aprender", "Aprender");
        es("Tecnologia", "Tecnología");
        es("Culinária", "Cocina");
        es("Filmes completos", "Películas completas");
        es("Filmes e trailers", "Películas y tráileres");
        es("Principais", "Principales");
        es("Futebol", "Fútbol");
        es("Eleições", "Elecciones");
        es("Política", "Política");
        es("Economia", "Economía");
        es("Internacional", "Internacional");
        es("Polícia", "Sucesos");
        es("Saúde", "Salud");
        es("Famosos", "Famosos");
        es("Tempo", "El tiempo");
        es("Brasil", "Brasil");
        es("Irlanda", "Irlanda");
        es("Reino Unido", "Reino Unido");
        es("Estados Unidos", "Estados Unidos");
        es("Canadá", "Canadá");
        es("Itália", "Italia");
        es("Espanha", "España");
        es("México", "México");
        es("França", "Francia");
        es("Alemanha", "Alemania");
        es("Mundo", "Mundo");
        es("América Latina", "América Latina");
        es("Colômbia", "Colombia");
        es("Peru", "Perú");
        es("Argentina", "Argentina");
        es("Venezuela", "Venezuela");
        es("Chile", "Chile");
        es("Portugal", "Portugal");
        es("Ação", "Acción");
        es("Comédia", "Comedia");
        es("Terror", "Terror");
        es("Suspense", "Suspenso");
        es("Drama", "Drama");
        es("Aventura", "Aventura");
        es("Ficção científica", "Ciencia ficción");
        es("Romance", "Romance");
        es("Infantil e animação", "Infantil y animación");
        es("Nacional", "Brasileñas");
        es("Policial", "Policiacas");
        es("Guerra", "Bélicas");
        es("Faroeste", "Western");
        es("Fé e família", "Fe y familia");
        es("Clássicos", "Clásicos");
        es("Documentários", "Documentales");
        es("Em inglês", "En inglés");
        es("Séries dubladas", "Series dobladas");
        es("Ação e aventura", "Acción y aventura");
        es("Suspense e mistério", "Suspenso y misterio");
        es("Animes", "Animes");
        es("Desenhos", "Dibujos animados");
        es("Novelas", "Telenovelas");
        es("Doramas", "Doramas");
        es("Séries nacionais", "Series brasileñas");
        es("Vídeos", "Videos");
        es("Shorts", "Shorts");
        es("Playlists", "Listas");
        es("Álbuns", "Álbumes");
        es("original", "original");
        es("dublado", "doblado");
        es("descrição de áudio", "audiodescripción");
        es("gerada automaticamente", "generada automáticamente");
        es("Português (tradução automática)", "Portugués (traducción automática)");
        es("Inglês (tradução automática)", "Inglés (traducción automática)");
        es("Original", "Original");
        es("Vídeo", "Video");
        es("Áudio", "Audio");
        es("Carregando título…", "Cargando título…");
        es("Vídeo indisponível", "Video no disponible");
        es("Não foi possível abrir o arquivo", "No se pudo abrir el archivo");
        es("Não conectado", "Sin sesión iniciada");
        es("Não foi possível criar o código. Tente de novo.", "No se pudo crear el código. Inténtalo de nuevo.");
        es("Código não encontrado. Confira o número que aparece na TV.", "Código no encontrado. Revisa el número que aparece en la TV.");
        es("Este e-mail já tem conta. Use \"Entrar\".", "Este correo ya tiene cuenta. Usa \"Iniciar sesión\".");
        es("E-mail ou senha incorretos.", "Correo o contraseña incorrectos.");
        es("A senha precisa ter pelo menos 6 caracteres.", "La contraseña necesita al menos 6 caracteres.");
        es("E-mail inválido.", "Correo no válido.");
        es("Muitas tentativas. Espere um pouco e tente de novo.", "Demasiados intentos. Espera un poco e inténtalo de nuevo.");
        es("Login não ativado no Firebase (ative E-mail/senha e Anônimo).", "Inicio de sesión no activado en Firebase (activa Correo/contraseña y Anónimo).");
        es("Página de versões não encontrada. O repositório do GitHub precisa ser público.", "Página de versiones no encontrada. El repositorio de GitHub debe ser público.");
        es("Nenhum formato de vídeo compatível foi encontrado", "No se encontró ningún formato de video compatible");
        es("Transmissão ao vivo sem link compatível", "Transmisión en vivo sin enlace compatible");
        es("vídeos…", "videos…");
        es("Código inválido: digite os 6 números da TV.", "Código no válido: escribe los 6 números de la TV.");
        es("Música não encontrada no YouTube: ", "Canción no encontrada en YouTube: ");
        es("Página de versões não encontrada. ", "Página de versiones no encontrada. ");
        es("Mais tocadas", "Más escuchadas");
        es("Sertanejo", "Sertanejo");
        es("Funk", "Funk");
        es("Pagode e samba", "Pagode y samba");
        es("Forró e piseiro", "Forró");
        es("Gospel", "Góspel");
        es("MPB", "MPB");
        es("Pop", "Pop");
        es("Rock", "Rock");
        es("Eletrônica", "Electrónica");
        es("Rap e hip-hop", "Rap y hip-hop");
        es("Românticas", "Románticas");
        es("Anos 80 e 90", "Años 80 y 90");
        es("Reggae", "Reggae");
        es("Para relaxar", "Para relajarse");
        ES_QUERY.put("games gameplay", "gameplay videojuegos");
        ES_QUERY.put("notícias hoje", "noticias hoy");
        ES_QUERY.put("ao vivo agora", "en vivo ahora");
        ES_QUERY.put("podcast", "podcast");
        ES_QUERY.put("esportes melhores momentos", "deportes mejores momentos");
        ES_QUERY.put("humor comédia", "comedia humor");
        ES_QUERY.put("como fazer tutorial", "cómo hacer tutorial");
        ES_QUERY.put("tecnologia review", "tecnología review");
        ES_QUERY.put("receita fácil", "receta fácil");
        ES_QUERY.put("música", "música");
        ES_QUERY.put("trailer filme", "tráiler película");
        ES_QUERY.put("desenho infantil", "dibujos animados infantiles");
        ES_QUERY.put("em alta hoje", "tendencias hoy");
    }
}
