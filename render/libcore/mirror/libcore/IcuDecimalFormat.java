package mirror.libcore;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.text.AttributedCharacterIterator;
import java.text.AttributedString;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.FieldPosition;
import java.text.Format;
import java.text.NumberFormat;
import java.text.ParsePosition;
import java.util.Currency;
import java.util.Locale;

public final class IcuDecimalFormat extends DecimalFormat {
    private android.icu.text.DecimalFormat decimal;

    public IcuDecimalFormat() {
        this((android.icu.text.DecimalFormat) android.icu.text.NumberFormat.getNumberInstance(locale()));
    }

    public IcuDecimalFormat(String pattern) {
        this(new android.icu.text.DecimalFormat(pattern, android.icu.text.DecimalFormatSymbols.getInstance(locale())));
    }

    public IcuDecimalFormat(String pattern, DecimalFormatSymbols symbols) {
        this(new android.icu.text.DecimalFormat(pattern, icuSymbols(symbols)));
    }

    private IcuDecimalFormat(android.icu.text.DecimalFormat format) {
        // The JDK constructor calls digit and pattern setters before the ICU delegate is available.
        super("0");
        decimal = format;
    }

    private static Locale locale() { return Locale.getDefault(Locale.Category.FORMAT); }

    public static NumberFormat androidGetInstance() { return androidGetNumberInstance(); }
    public static NumberFormat androidGetInstance(Locale locale) { return androidGetNumberInstance(locale); }
    public static NumberFormat androidGetNumberInstance() { return androidGetNumberInstance(locale()); }
    public static NumberFormat androidGetCurrencyInstance() { return androidGetCurrencyInstance(locale()); }
    public static NumberFormat androidGetIntegerInstance() { return androidGetIntegerInstance(locale()); }
    public static NumberFormat androidGetPercentInstance() { return androidGetPercentInstance(locale()); }

    public static NumberFormat androidGetNumberInstance(Locale locale) {
        return new IcuDecimalFormat((android.icu.text.DecimalFormat) android.icu.text.NumberFormat.getNumberInstance(locale));
    }
    public static NumberFormat androidGetCurrencyInstance(Locale locale) {
        return new IcuDecimalFormat((android.icu.text.DecimalFormat) android.icu.text.NumberFormat.getCurrencyInstance(locale));
    }
    public static NumberFormat androidGetIntegerInstance(Locale locale) {
        return new IcuDecimalFormat((android.icu.text.DecimalFormat) android.icu.text.NumberFormat.getIntegerInstance(locale));
    }
    public static NumberFormat androidGetPercentInstance(Locale locale) {
        return new IcuDecimalFormat((android.icu.text.DecimalFormat) android.icu.text.NumberFormat.getPercentInstance(locale));
    }
    public static Locale[] androidGetAvailableLocales() { return android.icu.text.NumberFormat.getAvailableLocales(); }

    public static DecimalFormatSymbols symbols() { return symbols(locale()); }
    public static DecimalFormatSymbols symbols(Locale locale) {
        return new Symbols(locale, android.icu.text.DecimalFormatSymbols.getInstance(locale));
    }

    // NumberFormat's convenience methods can use package-private JDK fast paths, including for boxed numbers.
    public static String format(Format format, double number) {
        return format instanceof IcuDecimalFormat icu ? icu.decimal.format(number) : ((NumberFormat) format).format(number);
    }
    public static String format(Format format, long number) {
        return format instanceof IcuDecimalFormat icu ? icu.decimal.format(number) : ((NumberFormat) format).format(number);
    }
    public static String format(Format format, Object number) {
        return format instanceof IcuDecimalFormat icu ? icu.decimal.format(number) : format.format(number);
    }
    public static StringBuffer format(Format format, Object number, StringBuffer result, FieldPosition field) {
        if (!(format instanceof IcuDecimalFormat icu)) return format.format(number, result, field);
        FieldPosition position = icuPosition(field);
        icu.decimal.format(number, result, position);
        updatePosition(field, position);
        return result;
    }

    @Override public StringBuffer format(double number, StringBuffer result, FieldPosition field) {
        FieldPosition position = icuPosition(field);
        decimal.format(number, result, position);
        updatePosition(field, position);
        return result;
    }
    @Override public StringBuffer format(long number, StringBuffer result, FieldPosition field) {
        FieldPosition position = icuPosition(field);
        decimal.format(number, result, position);
        updatePosition(field, position);
        return result;
    }

    private static FieldPosition icuPosition(FieldPosition field) {
        if (field.getFieldAttribute() == null) return field;
        for (var candidate : NUMBER_FIELDS) {
            if (candidate.javaField == field.getFieldAttribute()) return new FieldPosition(candidate.icuField, field.getField());
        }
        return new FieldPosition(field.getFieldAttribute(), field.getField());
    }

    private static void updatePosition(FieldPosition field, FieldPosition position) {
        field.setBeginIndex(position.getBeginIndex());
        field.setEndIndex(position.getEndIndex());
    }

    @Override public AttributedCharacterIterator formatToCharacterIterator(Object value) {
        var original = decimal.formatToCharacterIterator(value);
        var result = new AttributedString(original, original.getBeginIndex(), original.getEndIndex(),
                new AttributedCharacterIterator.Attribute[0]);
        for (int i = original.getBeginIndex(); i < original.getEndIndex(); ) {
            original.setIndex(i);
            int end = original.getRunLimit();
            for (var candidate : NUMBER_FIELDS) {
                if (original.getAttribute(candidate.icuField) != null) {
                    result.addAttribute(candidate.javaField, candidate.javaField, i, end);
                }
            }
            i = end;
        }
        return result.getIterator();
    }

    private record NumberField(NumberFormat.Field javaField, android.icu.text.NumberFormat.Field icuField) {}
    private static final NumberField[] NUMBER_FIELDS = {
        new NumberField(NumberFormat.Field.INTEGER, android.icu.text.NumberFormat.Field.INTEGER),
        new NumberField(NumberFormat.Field.FRACTION, android.icu.text.NumberFormat.Field.FRACTION),
        new NumberField(NumberFormat.Field.EXPONENT, android.icu.text.NumberFormat.Field.EXPONENT),
        new NumberField(NumberFormat.Field.EXPONENT_SIGN, android.icu.text.NumberFormat.Field.EXPONENT_SIGN),
        new NumberField(NumberFormat.Field.EXPONENT_SYMBOL, android.icu.text.NumberFormat.Field.EXPONENT_SYMBOL),
        new NumberField(NumberFormat.Field.DECIMAL_SEPARATOR, android.icu.text.NumberFormat.Field.DECIMAL_SEPARATOR),
        new NumberField(NumberFormat.Field.GROUPING_SEPARATOR, android.icu.text.NumberFormat.Field.GROUPING_SEPARATOR),
        new NumberField(NumberFormat.Field.SIGN, android.icu.text.NumberFormat.Field.SIGN),
        new NumberField(NumberFormat.Field.CURRENCY, android.icu.text.NumberFormat.Field.CURRENCY),
        new NumberField(NumberFormat.Field.PERCENT, android.icu.text.NumberFormat.Field.PERCENT),
        new NumberField(NumberFormat.Field.PERMILLE, android.icu.text.NumberFormat.Field.PERMILLE),
    };

    @Override public Number parse(String text, ParsePosition position) {
        if (position.getIndex() < 0 || position.getIndex() >= text.length()) return null;
        Number number = decimal.parse(text, position);
        if (decimal.isParseBigDecimal()) {
            if (number instanceof android.icu.math.BigDecimal value) return value.toBigDecimal();
            if (number instanceof Long value) return BigDecimal.valueOf(value);
            if (number instanceof Double value && Double.isFinite(value)) return BigDecimal.valueOf(value);
        }
        if (number instanceof android.icu.math.BigDecimal || number instanceof BigInteger) return number.doubleValue();
        if (decimal.isParseIntegerOnly() && Double.valueOf(-0.0).equals(number)) return 0L;
        return number;
    }

    @Override public DecimalFormatSymbols getDecimalFormatSymbols() {
        return new Symbols(decimal.getDecimalFormatSymbols().getLocale(), decimal.getDecimalFormatSymbols());
    }
    @Override public void setDecimalFormatSymbols(DecimalFormatSymbols symbols) {
        decimal.setDecimalFormatSymbols(icuSymbols(symbols));
    }

    private static android.icu.text.DecimalFormatSymbols icuSymbols(DecimalFormatSymbols symbols) {
        var icu = symbols instanceof Symbols s
                ? (android.icu.text.DecimalFormatSymbols) s.original.clone()
                : android.icu.text.DecimalFormatSymbols.getInstance(locale());
        // Keep ICU's multi-character symbols where no Java setter changed their char view.
        if (symbols.getZeroDigit() != icu.getZeroDigit()) icu.setZeroDigit(symbols.getZeroDigit());
        if (symbols.getGroupingSeparator() != icu.getGroupingSeparator()) icu.setGroupingSeparator(symbols.getGroupingSeparator());
        if (symbols.getDecimalSeparator() != icu.getDecimalSeparator()) icu.setDecimalSeparator(symbols.getDecimalSeparator());
        if (symbols.getMonetaryDecimalSeparator() != icu.getMonetaryDecimalSeparator()) {
            icu.setMonetaryDecimalSeparator(symbols.getMonetaryDecimalSeparator());
        }
        if (symbols.getMonetaryGroupingSeparator() != icu.getMonetaryGroupingSeparator()) {
            icu.setMonetaryGroupingSeparator(symbols.getMonetaryGroupingSeparator());
        }
        if (symbols.getMinusSign() != icu.getMinusSign()) icu.setMinusSign(symbols.getMinusSign());
        if (symbols.getPercent() != icu.getPercent()) icu.setPercent(symbols.getPercent());
        if (symbols.getPerMill() != icu.getPerMill()) icu.setPerMill(symbols.getPerMill());
        icu.setDigit(symbols.getDigit());
        icu.setPatternSeparator(symbols.getPatternSeparator());
        icu.setNaN(symbols.getNaN());
        icu.setInfinity(symbols.getInfinity());
        icu.setExponentSeparator(symbols.getExponentSeparator());
        icu.setInternationalCurrencySymbol(symbols.getInternationalCurrencySymbol());
        icu.setCurrencySymbol(symbols.getCurrencySymbol());
        return icu;
    }

    private static final class Symbols extends DecimalFormatSymbols {
        private final android.icu.text.DecimalFormatSymbols original;

        Symbols(Locale locale, android.icu.text.DecimalFormatSymbols original) {
            super(locale);
            this.original = original;
            setZeroDigit(original.getZeroDigit());
            setDigit(original.getDigit());
            setGroupingSeparator(original.getGroupingSeparator());
            setDecimalSeparator(original.getDecimalSeparator());
            setMonetaryDecimalSeparator(original.getMonetaryDecimalSeparator());
            setMonetaryGroupingSeparator(original.getMonetaryGroupingSeparator());
            setMinusSign(original.getMinusSign());
            setPercent(original.getPercent());
            setPerMill(original.getPerMill());
            setPatternSeparator(original.getPatternSeparator());
            setNaN(original.getNaN());
            setInfinity(original.getInfinity());
            setExponentSeparator(original.getExponentSeparator());
            setInternationalCurrencySymbol(original.getInternationalCurrencySymbol());
            setCurrencySymbol(original.getCurrencySymbol());
        }
    }

    @Override public boolean isGroupingUsed() { return decimal == null ? super.isGroupingUsed() : decimal.isGroupingUsed(); }
    @Override public void setGroupingUsed(boolean value) {
        if (decimal == null) super.setGroupingUsed(value); else decimal.setGroupingUsed(value);
    }
    @Override public int getGroupingSize() { return decimal.getGroupingSize(); }
    @Override public void setGroupingSize(int value) { decimal.setGroupingSize(value); }
    @Override public int getMultiplier() { return decimal.getMultiplier(); }
    @Override public void setMultiplier(int value) { decimal.setMultiplier(value); }
    @Override public boolean isDecimalSeparatorAlwaysShown() { return decimal.isDecimalSeparatorAlwaysShown(); }
    @Override public void setDecimalSeparatorAlwaysShown(boolean value) {
        if (decimal == null) super.setDecimalSeparatorAlwaysShown(value); else decimal.setDecimalSeparatorAlwaysShown(value);
    }
    @Override public boolean isParseBigDecimal() { return decimal.isParseBigDecimal(); }
    @Override public void setParseBigDecimal(boolean value) { decimal.setParseBigDecimal(value); }
    @Override public boolean isParseIntegerOnly() { return decimal.isParseIntegerOnly(); }
    @Override public void setParseIntegerOnly(boolean value) { decimal.setParseIntegerOnly(value); }
    @Override public int getMaximumIntegerDigits() {
        return decimal == null ? super.getMaximumIntegerDigits() : decimal.getMaximumIntegerDigits();
    }
    @Override public int getMaximumFractionDigits() {
        return decimal == null ? super.getMaximumFractionDigits() : decimal.getMaximumFractionDigits();
    }
    @Override public int getMinimumIntegerDigits() {
        return decimal == null ? super.getMinimumIntegerDigits() : decimal.getMinimumIntegerDigits();
    }
    @Override public int getMinimumFractionDigits() {
        return decimal == null ? super.getMinimumFractionDigits() : decimal.getMinimumFractionDigits();
    }
    @Override public void setMaximumIntegerDigits(int value) {
        if (decimal == null) super.setMaximumIntegerDigits(value); else decimal.setMaximumIntegerDigits(value);
    }
    @Override public void setMaximumFractionDigits(int value) {
        if (decimal == null) super.setMaximumFractionDigits(value); else decimal.setMaximumFractionDigits(value);
    }
    @Override public void setMinimumIntegerDigits(int value) {
        if (decimal == null) super.setMinimumIntegerDigits(value); else decimal.setMinimumIntegerDigits(value);
    }
    @Override public void setMinimumFractionDigits(int value) {
        if (decimal == null) super.setMinimumFractionDigits(value); else decimal.setMinimumFractionDigits(value);
    }
    @Override public Currency getCurrency() { return Currency.getInstance(decimal.getCurrency().getCurrencyCode()); }
    @Override public void setCurrency(Currency value) {
        decimal.setCurrency(android.icu.util.Currency.getInstance(value.getCurrencyCode()));
    }
    @Override public RoundingMode getRoundingMode() { return RoundingMode.valueOf(decimal.getRoundingMode()); }
    @Override public void setRoundingMode(RoundingMode value) { decimal.setRoundingMode(value.ordinal()); }
    @Override public String getPositivePrefix() { return decimal.getPositivePrefix(); }
    @Override public String getNegativePrefix() { return decimal.getNegativePrefix(); }
    @Override public String getPositiveSuffix() { return decimal.getPositiveSuffix(); }
    @Override public String getNegativeSuffix() { return decimal.getNegativeSuffix(); }
    @Override public void setPositivePrefix(String value) { decimal.setPositivePrefix(value); }
    @Override public void setNegativePrefix(String value) { decimal.setNegativePrefix(value); }
    @Override public void setPositiveSuffix(String value) { decimal.setPositiveSuffix(value); }
    @Override public void setNegativeSuffix(String value) { decimal.setNegativeSuffix(value); }
    @Override public String toPattern() { return decimal.toPattern(); }
    @Override public String toLocalizedPattern() { return decimal.toLocalizedPattern(); }
    @Override public void applyPattern(String pattern) { decimal.applyPattern(pattern); }
    @Override public void applyLocalizedPattern(String pattern) { decimal.applyLocalizedPattern(pattern); }

    @Override public Object clone() { return new IcuDecimalFormat((android.icu.text.DecimalFormat) decimal.clone()); }
    @Override public int hashCode() { return decimal.hashCode(); }
    @Override public boolean equals(Object object) {
        return object instanceof IcuDecimalFormat other && decimal.equals(other.decimal);
    }
}
