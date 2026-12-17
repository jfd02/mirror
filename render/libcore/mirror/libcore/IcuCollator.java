package mirror.libcore;

import java.text.CollationKey;
import java.text.Collator;
import java.util.Locale;

public final class IcuCollator extends Collator {
    private final android.icu.text.Collator collator;

    private IcuCollator(android.icu.text.Collator collator) { this.collator = collator; }

    public static Collator getInstance() { return getInstance(Locale.getDefault()); }
    public static Collator getInstance(Locale locale) {
        return new IcuCollator(android.icu.text.Collator.getInstance(locale));
    }
    public static Locale[] getAvailableLocales() { return android.icu.text.Collator.getAvailableLocales(); }

    @Override public int compare(String a, String b) { return collator.compare(a, b); }
    @Override public CollationKey getCollationKey(String text) {
        if (text == null) return null;
        return new Key(text, collator.getCollationKey(text));
    }
    @Override public int getStrength() {
        return collator.getStrength() == android.icu.text.Collator.IDENTICAL ? IDENTICAL : collator.getStrength();
    }
    @Override public void setStrength(int strength) {
        if (strength < PRIMARY || strength > IDENTICAL) throw new IllegalArgumentException("Invalid strength: " + strength);
        collator.setStrength(strength == IDENTICAL ? android.icu.text.Collator.IDENTICAL : strength);
    }
    @Override public int getDecomposition() {
        return collator.getDecomposition() == android.icu.text.Collator.NO_DECOMPOSITION
                ? NO_DECOMPOSITION : CANONICAL_DECOMPOSITION;
    }
    @Override public void setDecomposition(int mode) {
        if (mode != NO_DECOMPOSITION && mode != CANONICAL_DECOMPOSITION) {
            throw new IllegalArgumentException("Invalid decomposition: " + mode);
        }
        collator.setDecomposition(mode == NO_DECOMPOSITION
                ? android.icu.text.Collator.NO_DECOMPOSITION : android.icu.text.Collator.CANONICAL_DECOMPOSITION);
    }
    @Override public Object clone() {
        try {
            return new IcuCollator((android.icu.text.Collator) collator.clone());
        } catch (CloneNotSupportedException impossible) {
            throw new AssertionError(impossible);
        }
    }
    @Override public int hashCode() { return collator.hashCode(); }
    @Override public boolean equals(Object object) {
        return object instanceof IcuCollator other && collator.equals(other.collator);
    }

    private static final class Key extends CollationKey {
        private final android.icu.text.CollationKey key;
        Key(String text, android.icu.text.CollationKey key) {
            super(text);
            this.key = key;
        }
        @Override public int compareTo(CollationKey other) { return key.compareTo(((Key) other).key); }
        @Override public byte[] toByteArray() { return key.toByteArray(); }
        @Override public int hashCode() { return key.hashCode(); }
        @Override public boolean equals(Object other) { return other instanceof Key k && key.equals(k.key); }
    }
}
