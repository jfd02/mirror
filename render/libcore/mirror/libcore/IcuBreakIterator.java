package mirror.libcore;

import java.text.BreakIterator;
import java.text.CharacterIterator;
import java.util.Locale;

/** Java's iterator surface with Android ICU's boundaries and iterator state. */
public final class IcuBreakIterator extends BreakIterator {
    private final android.icu.text.BreakIterator iterator;

    private IcuBreakIterator(android.icu.text.BreakIterator iterator) {
        this.iterator = iterator;
    }

    public static BreakIterator getLineInstance() { return getLineInstance(Locale.getDefault()); }
    public static BreakIterator getWordInstance() { return getWordInstance(Locale.getDefault()); }
    public static BreakIterator getSentenceInstance() { return getSentenceInstance(Locale.getDefault()); }
    public static BreakIterator getCharacterInstance() { return getCharacterInstance(Locale.getDefault()); }

    public static BreakIterator getLineInstance(Locale locale) {
        return new IcuBreakIterator(android.icu.text.BreakIterator.getLineInstance(locale));
    }

    public static BreakIterator getWordInstance(Locale locale) {
        return new IcuBreakIterator(android.icu.text.BreakIterator.getWordInstance(locale));
    }

    public static BreakIterator getSentenceInstance(Locale locale) {
        return new IcuBreakIterator(android.icu.text.BreakIterator.getSentenceInstance(locale));
    }

    public static BreakIterator getCharacterInstance(Locale locale) {
        return new IcuBreakIterator(android.icu.text.BreakIterator.getCharacterInstance(locale));
    }

    public static Locale[] getAvailableLocales() { return android.icu.text.BreakIterator.getAvailableLocales(); }

    @Override public int first() { return iterator.first(); }
    @Override public int last() { return iterator.last(); }
    @Override public int next() { return iterator.next(); }
    @Override public int next(int n) { return iterator.next(n); }
    @Override public int previous() { return iterator.previous(); }
    @Override public int following(int offset) { return iterator.following(offset); }
    @Override public int preceding(int offset) { return iterator.preceding(offset); }
    @Override public boolean isBoundary(int offset) { return iterator.isBoundary(offset); }
    @Override public int current() { return iterator.current(); }
    @Override public CharacterIterator getText() { return iterator.getText(); }
    @Override public void setText(CharacterIterator text) { iterator.setText(text); }
    @Override public void setText(String text) { iterator.setText(text); }
    @Override public Object clone() { return new IcuBreakIterator((android.icu.text.BreakIterator) iterator.clone()); }
    @Override public int hashCode() { return iterator.hashCode(); }
    @Override public boolean equals(Object object) {
        return object instanceof IcuBreakIterator other && iterator.equals(other.iterator);
    }
}
