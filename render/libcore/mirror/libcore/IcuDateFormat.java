package mirror.libcore;

import java.text.DateFormat;
import java.text.DateFormatSymbols;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Locale;

/** Keep SimpleDateFormat's Java calendar and pattern semantics, with Android's locale data. */
public final class IcuDateFormat extends SimpleDateFormat {
    public IcuDateFormat() {
        this(dateTimePattern(SHORT, SHORT, locale()), locale());
    }

    public IcuDateFormat(String pattern) { this(pattern, locale()); }

    public IcuDateFormat(String pattern, Locale locale) {
        super(pattern, locale);
        setDateFormatSymbols(symbols(locale));
        setNumberFormat(integerFormat(locale));
        var calendar = android.icu.util.Calendar.getInstance(locale);
        getCalendar().setFirstDayOfWeek(calendar.getFirstDayOfWeek());
        getCalendar().setMinimalDaysInFirstWeek(calendar.getMinimalDaysInFirstWeek());
    }

    public IcuDateFormat(String pattern, DateFormatSymbols symbols) {
        super(pattern, symbols);
        setNumberFormat(integerFormat(locale()));
    }

    private static Locale locale() { return Locale.getDefault(Locale.Category.FORMAT); }

    private static NumberFormat integerFormat(Locale locale) {
        var format = IcuDecimalFormat.androidGetIntegerInstance(locale);
        format.setGroupingUsed(false);
        return format;
    }

    public static DateFormat androidGetInstance() { return new IcuDateFormat(); }
    public static DateFormat androidGetDateInstance() { return androidGetDateInstance(DEFAULT); }
    public static DateFormat androidGetTimeInstance() { return androidGetTimeInstance(DEFAULT); }
    public static DateFormat androidGetDateTimeInstance() { return androidGetDateTimeInstance(DEFAULT, DEFAULT); }
    public static DateFormat androidGetDateInstance(int style) { return androidGetDateInstance(style, locale()); }
    public static DateFormat androidGetTimeInstance(int style) { return androidGetTimeInstance(style, locale()); }
    public static DateFormat androidGetDateTimeInstance(int date, int time) {
        return androidGetDateTimeInstance(date, time, locale());
    }

    public static DateFormat androidGetDateInstance(int style, Locale locale) {
        return new IcuDateFormat(datePattern(style, locale), locale);
    }
    public static DateFormat androidGetTimeInstance(int style, Locale locale) {
        return new IcuDateFormat(timePattern(style, locale), locale);
    }
    public static DateFormat androidGetDateTimeInstance(int date, int time, Locale locale) {
        return new IcuDateFormat(dateTimePattern(date, time, locale), locale);
    }

    private static String datePattern(int style, Locale locale) {
        return pattern(android.icu.text.DateFormat.getDateInstance(requireStyle(style), locale), locale);
    }

    private static String timePattern(int style, Locale locale) {
        String pattern = pattern(android.icu.text.DateFormat.getTimeInstance(requireStyle(style), locale), locale);
        return style == FULL ? pattern.replace('v', 'z') : pattern;
    }

    private static String dateTimePattern(int date, int time, Locale locale) {
        // Libcore joins its two ICU patterns with a space.
        return datePattern(date, locale) + " " + timePattern(time, locale);
    }

    private static int requireStyle(int style) {
        if (style < FULL || style > SHORT) throw new IllegalArgumentException("Invalid date or time style: " + style);
        return style;
    }

    private static String pattern(android.icu.text.DateFormat icu, Locale locale) {
        String pattern = ((android.icu.text.SimpleDateFormat) icu).toPattern();
        // SimpleDateFormatData preserves the historical ASCII space before AM/PM for en and en-US.
        if (locale.getLanguage().equals("en") && (locale.getCountry().isEmpty() || locale.getCountry().equals("US"))) {
            return pattern.replace('\u202f', ' ');
        }
        return pattern;
    }

    public static Locale[] androidGetAvailableLocales() { return android.icu.text.DateFormat.getAvailableLocales(); }
    public static DateFormatSymbols symbols() { return symbols(locale()); }

    public static DateFormatSymbols symbols(Locale locale) {
        var icu = android.icu.text.DateFormatSymbols.getInstance(locale);
        var symbols = new DateFormatSymbols(locale);
        symbols.setAmPmStrings(icu.getAmPmStrings());
        symbols.setEras(icu.getEras());
        symbols.setMonths(icu.getMonths());
        symbols.setShortMonths(icu.getShortMonths());
        symbols.setWeekdays(icu.getWeekdays());
        symbols.setShortWeekdays(icu.getShortWeekdays());
        symbols.setZoneStrings(icu.getZoneStrings());
        return symbols;
    }
}
