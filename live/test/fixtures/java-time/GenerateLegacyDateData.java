import java.text.DateFormat;
import java.text.DateFormatSymbols;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.function.Function;
import java.util.stream.IntStream;

/** Emits the date formatting data used by the Kotlin/Wasm java.text shim. Run with OpenJDK 21. */
class GenerateLegacyDateData {
    private static String pattern(DateFormat format) {
        return ((SimpleDateFormat) format).toPattern();
    }

    private static String patterns(Locale locale) {
        List<String> values = new ArrayList<>();
        for (int style = 0; style < 4; style++) values.add(pattern(DateFormat.getDateInstance(style, locale)));
        for (int style = 0; style < 4; style++) values.add(pattern(DateFormat.getTimeInstance(style, locale)));
        for (int date = 0; date < 4; date++) {
            for (int time = 0; time < 4; time++) values.add(pattern(DateFormat.getDateTimeInstance(date, time, locale)));
        }
        return String.join("\t", values);
    }

    private static String symbols(Locale locale) {
        DateFormatSymbols data = DateFormatSymbols.getInstance(locale);
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), locale);
        calendar.set(Calendar.DAY_OF_MONTH, 1);
        List<String[]> fields = new ArrayList<>(List.of(data.getEras(), data.getMonths(), data.getShortMonths(),
                data.getWeekdays(), data.getShortWeekdays(), data.getAmPmStrings()));
        for (int style : new int[]{Calendar.LONG_STANDALONE, Calendar.SHORT_STANDALONE}) {
            fields.add(IntStream.range(0, 12).mapToObj(month -> {
                calendar.set(Calendar.MONTH, month);
                String name = calendar.getDisplayName(Calendar.MONTH, style, locale);
                return name == null ? "" : name;
            }).toArray(String[]::new));
        }
        fields.add(new String[]{Integer.toString(calendar.getFirstDayOfWeek()), Integer.toString(calendar.getMinimalDaysInFirstWeek()),
                Character.toString(DecimalFormatSymbols.getInstance(locale).getZeroDigit())});
        return String.join("\t", fields.stream().map(field -> String.join("|", field)).toList());
    }

    private static void writeLocales(String name, Function<Locale, String> data) {
        Map<String, List<String>> groups = new LinkedHashMap<>();
        Arrays.stream(DateFormat.getAvailableLocales()).sorted(Comparator.comparing(Locale::toLanguageTag)).forEach(locale ->
                groups.computeIfAbsent(data.apply(locale), ignored -> new ArrayList<>()).add(locale.toLanguageTag()));
        System.out.println("private val " + name + " = \"\"\"");
        groups.forEach((row, tags) -> printRow(String.join(" ", tags) + "\t" + row));
        System.out.println("\"\"\"\n");
    }

    private static void printRow(String row) {
        if (row.contains("\"\"\"") || row.contains("$") || row.contains("\n") || row.contains("\r")) {
            throw new IllegalArgumentException("Unsupported raw string content: " + row);
        }
        System.out.println(row);
    }

    public static void main(String[] args) {
        System.out.println("package java.text\n\n// Generated from OpenJDK 21 by live/test/fixtures/java-time/GenerateLegacyDateData.java.\n");
        System.out.println("internal val legacyPatterns by lazy { readLocaleRows(patternRows) }");
        System.out.println("internal val legacySymbols by lazy { readLocaleRows(symbolRows) }");
        System.out.println("internal val legacyZoneNames by lazy { readLocaleRows(zoneRows) }\n");
        System.out.println("internal val legacyZoneOverrides by lazy { readLocaleRows(zoneOverrides) }\n");
        System.out.println("private fun readLocaleRows(data: String): Map<String, List<String>> = buildMap {");
        System.out.println("    for (row in data.lineSequence().filter(String::isNotEmpty)) {");
        System.out.println("        val fields = row.substringAfter('\\t').split('\\t')");
        System.out.println("        row.substringBefore('\\t').split(' ').forEach { put(it, fields) }");
        System.out.println("    }\n}\n");
        writeLocales("patternRows", GenerateLegacyDateData::patterns);
        writeLocales("symbolRows", GenerateLegacyDateData::symbols);
        var zones = new LinkedHashMap<List<String>, List<String>>();
        for (String[] row : DateFormatSymbols.getInstance(Locale.ENGLISH).getZoneStrings()) {
            zones.computeIfAbsent(Arrays.asList(row).subList(1, 5), ignored -> new ArrayList<>()).add(row[0]);
        }
        for (String id : TimeZone.getAvailableIDs()) {
            if (zones.values().stream().noneMatch(ids -> ids.contains(id))) {
                TimeZone zone = TimeZone.getTimeZone(id);
                List<String> names = List.of(zone.getDisplayName(false, TimeZone.LONG, Locale.ENGLISH),
                        zone.getDisplayName(false, TimeZone.SHORT, Locale.ENGLISH),
                        zone.getDisplayName(true, TimeZone.LONG, Locale.ENGLISH),
                        zone.getDisplayName(true, TimeZone.SHORT, Locale.ENGLISH));
                zones.computeIfAbsent(names, ignored -> new ArrayList<>()).add(id);
            }
        }
        System.out.println("private val zoneRows = \"\"\"");
        zones.forEach((row, ids) -> printRow(String.join(" ", ids) + "\t" + String.join("\t", row)));
        System.out.println("\"\"\"");

        var overrides = new LinkedHashMap<List<String>, List<String>>();
        for (String tag : List.of("en-001", "en-AU", "en-CA", "en-GB", "en-IE", "en-IN", "en-NZ", "fr", "de", "ja")) {
            Locale locale = Locale.forLanguageTag(tag);
            zones.forEach((base, ids) -> {
                for (String id : ids) {
                    TimeZone zone = TimeZone.getTimeZone(id);
                    List<String> names = List.of(zone.getDisplayName(false, TimeZone.LONG, locale),
                            zone.getDisplayName(false, TimeZone.SHORT, locale),
                            zone.getDisplayName(true, TimeZone.LONG, locale),
                            zone.getDisplayName(true, TimeZone.SHORT, locale));
                    if (!base.equals(names)) overrides.computeIfAbsent(names, ignored -> new ArrayList<>()).add(tag + "/" + id);
                }
            });
        }
        System.out.println("\nprivate val zoneOverrides = \"\"\"");
        overrides.forEach((row, ids) -> printRow(String.join(" ", ids) + "\t" + String.join("\t", row)));
        System.out.println("\"\"\"");
    }
}
