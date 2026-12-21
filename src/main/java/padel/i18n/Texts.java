package padel.i18n;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

public final class Texts {
    private static final String SUFFIX_ONE = ".one";
    private static final String SUFFIX_FEW = ".few";
    private static final String SUFFIX_MANY = ".many";

    private static final Map<Language, Texts> CACHE = new ConcurrentHashMap<>();

    private final Language language;
    private final Properties messages;

    private Texts(Language language, Properties messages) {
        this.language = language;
        this.messages = messages;
    }

    public static Texts of(Language language) {
        return CACHE.computeIfAbsent(language, Texts::read);
    }

    private static Texts read(Language language) {
        String path = "/i18n/messages_" + language.code() + ".properties";
        try (InputStream in = Texts.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("messages resource is missing: " + path);
            }
            return load(in, language);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read " + path, e);
        }
    }

    static Texts load(InputStream in) {
        return load(in, Language.RU);
    }

    static Texts load(InputStream in, Language language) {
        Properties messages = new Properties();
        try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            messages.load(reader);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read messages", e);
        }
        return new Texts(language, messages);
    }

    public String get(String key, Object... args) {
        String template = messages.getProperty(key);
        if (template == null) {
            throw new IllegalStateException("no message for key: " + key);
        }
        return format(key, template, args);
    }

    public String plural(String key, int n) {
        return get(key + suffix(language, n));
    }

    public char decimalSeparator() {
        return get("decimalSeparator").charAt(0);
    }

    public static String pluralForms(int n, String one, String few, String many) {
        return switch (suffix(Language.RU, n)) {
            case SUFFIX_ONE -> one;
            case SUFFIX_FEW -> few;
            default -> many;
        };
    }

    private static String suffix(Language language, int n) {
        if (language != Language.RU) {
            return Math.abs(n) == 1 ? SUFFIX_ONE : SUFFIX_MANY;
        }
        int abs = Math.abs(n);
        int tens = abs % 10;
        int hundreds = abs % 100;
        if (tens == 1 && hundreds != 11) {
            return SUFFIX_ONE;
        }
        if (tens >= 2 && tens <= 4 && (hundreds < 12 || hundreds > 14)) {
            return SUFFIX_FEW;
        }
        return SUFFIX_MANY;
    }

    private static String format(String key, String template, Object... args) {
        StringBuilder result = new StringBuilder(template.length());
        int index = 0;
        while (index < template.length()) {
            int open = template.indexOf('{', index);
            if (open < 0) {
                result.append(template, index, template.length());
                break;
            }
            result.append(template, index, open);
            int close = template.indexOf('}', open + 1);
            if (close < 0) {
                result.append(template, open, template.length());
                break;
            }
            int argument = argument(template.substring(open + 1, close));
            if (argument < 0) {
                result.append(template, open, close + 1);
            } else {
                if (argument >= args.length) {
                    throw new IllegalStateException(
                            "no argument " + argument + " for key: " + key);
                }
                result.append(args[argument]);
            }
            index = close + 1;
        }
        return result.toString();
    }

    private static int argument(String placeholder) {
        if (placeholder.isEmpty()) {
            return -1;
        }
        for (int i = 0; i < placeholder.length(); i++) {
            char c = placeholder.charAt(i);
            if (c < '0' || c > '9') {
                return -1;
            }
        }
        return Integer.parseInt(placeholder);
    }
}
