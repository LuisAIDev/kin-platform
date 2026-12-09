package com.kinplatform.common.ai.redaction;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Pseudonimización determinista de identificadores directos en texto libre.
 *
 * <p>Se aplica en modo {@code PSEUDONYMIZE} antes de enviar el prompt al
 * proveedor. Sustituye emails, teléfonos, documentos de identidad y fechas por
 * tokens estables ({@code [[EMAIL]]}, {@code [[PHONE]]}, {@code [[DOC]]},
 * {@code [[DATE]]}). No intenta detectar nombres propios: por eso el modo por
 * defecto es {@code STRUCTURED_ONLY} (no enviar texto libre).</p>
 */
@Component
public class PhiRedactor {

    private static final String EMAIL_TOKEN = "[[EMAIL]]";
    private static final String PHONE_TOKEN = "[[PHONE]]";
    private static final String DOC_TOKEN = "[[DOC]]";
    private static final String DATE_TOKEN = "[[DATE]]";

    private static final Pattern EMAIL =
            Pattern.compile("\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b");
    private static final Pattern DATE =
            Pattern.compile("(?<!\\d)\\d{1,2}[/.-]\\d{1,2}[/.-]\\d{2,4}(?!\\d)");
    private static final Pattern PHONE_INTERNATIONAL =
            Pattern.compile("\\+\\d[\\d\\s().-]{7,}\\d");
    private static final Pattern PHONE_PARENTHESIZED =
            Pattern.compile("\\(\\d{2,4}\\)\\s?\\d{3,4}[\\s.-]?\\d{3,4}");
    private static final Pattern PHONE_GROUPED =
            Pattern.compile("(?<!\\d)\\d{3}[\\s.-]\\d{3}[\\s.-]\\d{3,4}(?!\\d)");
    private static final Pattern NIF =
            Pattern.compile("(?<![A-Za-z0-9])\\d{8}[A-Za-z](?![A-Za-z0-9])");
    private static final Pattern NIE =
            Pattern.compile("(?<![A-Za-z0-9])[XYZxyz]\\d{7}[A-Za-z](?![A-Za-z0-9])");
    private static final Pattern DOC_NUMBER =
            Pattern.compile("(?<!\\d)\\d{7,12}(?!\\d)");

    public String redact(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        String redacted = replace(EMAIL, EMAIL_TOKEN, text);
        redacted = replace(DATE, DATE_TOKEN, redacted);
        redacted = replace(PHONE_INTERNATIONAL, PHONE_TOKEN, redacted);
        redacted = replace(PHONE_PARENTHESIZED, PHONE_TOKEN, redacted);
        redacted = replace(PHONE_GROUPED, PHONE_TOKEN, redacted);
        redacted = replace(NIF, DOC_TOKEN, redacted);
        redacted = replace(NIE, DOC_TOKEN, redacted);
        redacted = replace(DOC_NUMBER, DOC_TOKEN, redacted);
        return redacted;
    }

    private static String replace(Pattern pattern, String token, String input) {
        return pattern.matcher(input).replaceAll(Matcher.quoteReplacement(token));
    }
}
