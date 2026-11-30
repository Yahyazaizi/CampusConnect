package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.regex.Pattern;

/**
 * Contenu du QR code de présence : `ccqr1:` + un jeton ALÉATOIRE de 192 bits (32 caractères base64url).
 *
 * Le QR ne contient volontairement ni identifiant d'étudiant, ni identifiant d'événement, ni nom :
 * un QR photographié ne révèle rien, et son contenu n'est jamais une preuve de présence. Le jeton n'est qu'une
 * clé de recherche : c'est le serveur qui vérifie (organisateur, événement, inscription, jeton actif, non rejoué).
 * Isolé ici pour être testable sans Android ni Firebase.
 */
public final class QrPayload {
    private QrPayload() {}

    private static final String PREFIX = "ccqr1:";
    private static final Pattern TOKEN = Pattern.compile("^[A-Za-z0-9_-]{32}$");

    public static String encode(String token) {
        if (!TOKEN.matcher(token).matches()) throw new IllegalArgumentException("Jeton invalide");
        return PREFIX + token;
    }

    /** Retourne le jeton, ou null si le contenu scanné n'est pas un QR CampusConnect bien formé. */
    @Nullable
    public static String parse(String content) {
        String text = Texts.trim(content);
        if (!text.startsWith(PREFIX)) return null;
        String token = text.substring(PREFIX.length());
        return TOKEN.matcher(token).matches() ? token : null;
    }
}
