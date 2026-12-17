package mirror.libcore;

import android.icu.lang.UCharacter;
import android.icu.lang.UProperty;
import android.icu.text.DecimalFormatSymbols;
import android.icu.text.Normalizer2;
import android.icu.util.ULocale;
import java.text.Normalizer.Form;
import java.util.Arrays;
import java.util.Currency;
import java.util.IllegalFormatException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static java.lang.Character.*;

public final class AndroidText {
    private static final Pattern NUMERIC_FORMAT = Pattern.compile("%[-+ 0(]*[0-9]*(?:\\.[0-9]+)?[df]");
    private static final byte[] DIRECTIONALITY = {
        DIRECTIONALITY_LEFT_TO_RIGHT, DIRECTIONALITY_RIGHT_TO_LEFT, DIRECTIONALITY_EUROPEAN_NUMBER,
        DIRECTIONALITY_EUROPEAN_NUMBER_SEPARATOR, DIRECTIONALITY_EUROPEAN_NUMBER_TERMINATOR,
        DIRECTIONALITY_ARABIC_NUMBER, DIRECTIONALITY_COMMON_NUMBER_SEPARATOR, DIRECTIONALITY_PARAGRAPH_SEPARATOR,
        DIRECTIONALITY_SEGMENT_SEPARATOR, DIRECTIONALITY_WHITESPACE, DIRECTIONALITY_OTHER_NEUTRALS,
        DIRECTIONALITY_LEFT_TO_RIGHT_EMBEDDING, DIRECTIONALITY_LEFT_TO_RIGHT_OVERRIDE, DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC,
        DIRECTIONALITY_RIGHT_TO_LEFT_EMBEDDING, DIRECTIONALITY_RIGHT_TO_LEFT_OVERRIDE, DIRECTIONALITY_POP_DIRECTIONAL_FORMAT,
        DIRECTIONALITY_NONSPACING_MARK, DIRECTIONALITY_BOUNDARY_NEUTRAL
    };

    private AndroidText() {}

    public static String normalize(CharSequence value, Form form) { return normalizer(form).normalize(value); }
    public static boolean isNormalized(CharSequence value, Form form) { return normalizer(form).isNormalized(value); }

    private static Normalizer2 normalizer(Form form) {
        return switch (form) {
            case NFC -> Normalizer2.getNFCInstance();
            case NFD -> Normalizer2.getNFDInstance();
            case NFKC -> Normalizer2.getNFKCInstance();
            case NFKD -> Normalizer2.getNFKDInstance();
        };
    }

    public static int getType(int codePoint) {
        int type = UCharacter.getType(codePoint);
        return type <= Character.FORMAT ? type : type + 1;
    }

    public static byte getDirectionality(int codePoint) {
        int direction = UCharacter.getDirection(codePoint);
        return getType(codePoint) == UNASSIGNED || direction >= DIRECTIONALITY.length
                ? DIRECTIONALITY_UNDEFINED : DIRECTIONALITY[direction];
    }

    public static int getNumericValue(int codePoint) { return UCharacter.getNumericValue(codePoint); }
    public static boolean isWhitespace(int codePoint) { return codePoint == 0x180e || UCharacter.isWhitespace(codePoint); }
    public static boolean isAlphabetic(int codePoint) { return UCharacter.isUAlphabetic(codePoint); }
    public static boolean isIdeographic(int codePoint) { return UCharacter.hasBinaryProperty(codePoint, UProperty.IDEOGRAPHIC); }
    public static boolean isEmoji(int codePoint) { return UCharacter.hasBinaryProperty(codePoint, UProperty.EMOJI); }
    public static boolean isEmojiPresentation(int codePoint) {
        return UCharacter.hasBinaryProperty(codePoint, UProperty.EMOJI_PRESENTATION);
    }
    public static boolean isEmojiModifier(int codePoint) {
        return UCharacter.hasBinaryProperty(codePoint, UProperty.EMOJI_MODIFIER);
    }
    public static boolean isEmojiModifierBase(int codePoint) {
        return UCharacter.hasBinaryProperty(codePoint, UProperty.EMOJI_MODIFIER_BASE);
    }
    public static boolean isEmojiComponent(int codePoint) {
        return UCharacter.hasBinaryProperty(codePoint, UProperty.EMOJI_COMPONENT);
    }
    public static boolean isExtendedPictographic(int codePoint) {
        return UCharacter.hasBinaryProperty(codePoint, UProperty.EXTENDED_PICTOGRAPHIC);
    }

    public static String toLowerCase(String value) { return toLowerCase(value, Locale.getDefault()); }
    public static String toUpperCase(String value) { return toUpperCase(value, Locale.getDefault()); }
    public static String toLowerCase(String value, Locale locale) { return UCharacter.toLowerCase(locale, value); }
    public static String toUpperCase(String value, Locale locale) { return UCharacter.toUpperCase(locale, value); }

    public static Locale[] getAvailableLocales() {
        return Arrays.stream(ULocale.getAvailableLocales()).map(ULocale::toLocale).toArray(Locale[]::new);
    }
    public static String[] getISOCountries() { return ULocale.getISOCountries(); }
    public static String[] getISOLanguages() { return ULocale.getISOLanguages(); }
    public static String getDisplayLanguage(Locale value) { return getDisplayLanguage(value, displayLocale()); }
    public static String getDisplayCountry(Locale value) { return getDisplayCountry(value, displayLocale()); }
    public static String getDisplayScript(Locale value) { return getDisplayScript(value, displayLocale()); }
    public static String getDisplayVariant(Locale value) { return getDisplayVariant(value, displayLocale()); }
    public static String getDisplayName(Locale value) { return getDisplayName(value, displayLocale()); }

    public static String getDisplayLanguage(Locale value, Locale locale) {
        return ULocale.forLocale(value).getDisplayLanguage(ULocale.forLocale(locale));
    }
    public static String getDisplayCountry(Locale value, Locale locale) {
        return ULocale.forLocale(value).getDisplayCountry(ULocale.forLocale(locale));
    }
    public static String getDisplayScript(Locale value, Locale locale) {
        return ULocale.forLocale(value).getDisplayScript(ULocale.forLocale(locale));
    }
    public static String getDisplayVariant(Locale value, Locale locale) {
        return ULocale.forLocale(value).getDisplayVariant(ULocale.forLocale(locale));
    }
    public static String getDisplayName(Locale value, Locale locale) {
        return ULocale.forLocale(value).getDisplayName(ULocale.forLocale(locale));
    }

    private static Locale displayLocale() { return Locale.getDefault(Locale.Category.DISPLAY); }
    private static Locale formatLocale() { return Locale.getDefault(Locale.Category.FORMAT); }

    public static String getSymbol(Currency currency) { return getSymbol(currency, displayLocale()); }
    public static String getSymbol(Currency currency, Locale locale) { return icuCurrency(currency).getSymbol(locale); }
    public static String getDisplayName(Currency currency) { return getDisplayName(currency, displayLocale()); }
    public static String getDisplayName(Currency currency, Locale locale) {
        return icuCurrency(currency).getName(locale, android.icu.util.Currency.LONG_NAME, null);
    }
    public static int getDefaultFractionDigits(Currency currency) {
        return currency.getCurrencyCode().equals("XXX") ? -1 : icuCurrency(currency).getDefaultFractionDigits();
    }
    private static android.icu.util.Currency icuCurrency(Currency currency) {
        return android.icu.util.Currency.getInstance(currency.getCurrencyCode());
    }

    public static String format(String pattern, Object... args) { return format(formatLocale(), pattern, args); }
    public static String formatted(String pattern, Object... args) { return format(formatLocale(), pattern, args); }

    public static String format(Locale locale, String pattern, Object... args) {
        if (locale == null || pattern.indexOf('%') < 0) return String.format(locale, pattern, args);
        var symbols = DecimalFormatSymbols.getInstance(locale);
        char zero = symbols.getZeroDigit();
        char decimal = symbols.getDecimalSeparator();
        var host = java.text.DecimalFormatSymbols.getInstance(locale);
        if ((zero == host.getZeroDigit() && decimal == host.getDecimalSeparator()) || args == null) {
            return String.format(locale, pattern, args);
        }

        // Duration, count and fixed precision formats use ordinary, sequential numeric arguments.
        // Let Formatter handle rounding, padding and type validation before applying ICU symbols.
        Matcher conversion = NUMERIC_FORMAT.matcher(pattern);
        StringBuilder result = new StringBuilder();
        int argument = 0;
        int start = 0;
        for (int percent = pattern.indexOf('%'); percent >= 0; percent = pattern.indexOf('%', start)) {
            conversion.region(percent, pattern.length());
            if (!conversion.lookingAt() || argument >= args.length) return String.format(locale, pattern, args);
            String value;
            try {
                value = String.format(Locale.ROOT, conversion.group(), args[argument++]);
            } catch (IllegalFormatException invalid) {
                return String.format(locale, pattern, args);
            }
            result.append(pattern, start, percent);
            for (int i = 0; i < value.length(); i++) {
                char character = value.charAt(i);
                if (character >= '0' && character <= '9') result.append((char) (zero + character - '0'));
                else result.append(character == '.' ? decimal : character);
            }
            start = conversion.end();
        }
        return result.append(pattern, start, pattern.length()).toString();
    }
}
