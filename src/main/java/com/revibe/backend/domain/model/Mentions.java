package com.revibe.backend.domain.model;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Los @usuario de un texto. Que existan se mira después. */
public final class Mentions {

    /** Los que pasan de aquí no reciben aviso: nadie menciona a tantos si no es para molestar. */
    public static final int MAX = 20;

    // Las mismas letras y longitud que un username. Sin nada pegado delante: el de un email no es una mención
    private static final Pattern MENTION = Pattern
            .compile("(?<![\\p{L}\\p{N}_.@])@([a-zA-Z0-9_.]{3,30})(?![a-zA-Z0-9_])");

    private Mentions() {
    }

    /** En minúsculas y sin repetir, por orden de aparición. */
    public static Set<String> in(String text) {
        Set<String> usernames = new LinkedHashSet<>();
        Matcher matcher = MENTION.matcher(text);
        while (matcher.find() && usernames.size() < MAX) {
            // "Hola @ana." menciona a ana: el punto final es de la frase
            String username = matcher.group(1).replaceAll("\\.+$", "").toLowerCase(Locale.ROOT);
            if (username.length() >= 3) {
                usernames.add(username);
            }
        }
        return usernames;
    }
}
