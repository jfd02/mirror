package mirror.libcore;

import android.icu.text.Bidi;
import java.text.AttributedCharacterIterator;

/** The Java Bidi calls used by Compose's cursor and selection layout helper. */
public final class IcuBidi {
    private final Bidi bidi;

    private IcuBidi(Bidi bidi) { this.bidi = bidi; }

    public IcuBidi(String text, int flags) {
        this(new Bidi(text, direction(flags)));
    }

    public IcuBidi(AttributedCharacterIterator text) {
        this(new Bidi(text));
    }

    public IcuBidi(char[] text, int offset, byte[] embeddings, int embeddingOffset, int length, int flags) {
        if (text == null || offset < 0 || length < 0 || length > text.length - offset
                || (embeddings != null && (embeddingOffset < 0 || length > embeddings.length - embeddingOffset))) {
            throw new IllegalArgumentException("Invalid Bidi text or embedding range");
        }
        bidi = new Bidi(text, offset, embeddings, embeddingOffset, length, direction(flags));
    }

    private static int direction(int javaFlag) {
        return switch (javaFlag) {
            case java.text.Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT -> Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT;
            case java.text.Bidi.DIRECTION_DEFAULT_RIGHT_TO_LEFT -> Bidi.DIRECTION_DEFAULT_RIGHT_TO_LEFT;
            case java.text.Bidi.DIRECTION_RIGHT_TO_LEFT -> Bidi.DIRECTION_RIGHT_TO_LEFT;
            default -> Bidi.DIRECTION_LEFT_TO_RIGHT;
        };
    }

    public IcuBidi createLineBidi(int start, int end) {
        if (start < 0 || start > end || end > getLength()) {
            throw new IllegalArgumentException("Invalid Bidi line range");
        }
        return start == end ? new IcuBidi("", java.text.Bidi.DIRECTION_LEFT_TO_RIGHT)
                : new IcuBidi(bidi.createLineBidi(start, end));
    }

    public int getRunCount() { return Math.max(1, bidi.countRuns()); }
    public int getRunStart(int run) {
        if (run == getRunCount()) return getBaseLevel();
        return getLength() == 0 && run == 0 ? 0 : bidi.getRunStart(run);
    }
    public int getRunLimit(int run) {
        if (run == getRunCount()) return getBaseLevel();
        return getLength() == 0 && run == 0 ? 0 : bidi.getRunLimit(run);
    }
    public int getRunLevel(int run) {
        return run == getRunCount() || (getLength() == 0 && run == 0) ? getBaseLevel() : bidi.getRunLevel(run);
    }
    public int getLevelAt(int offset) { return offset < 0 || offset >= getLength() ? getBaseLevel() : bidi.getLevelAt(offset); }
    public int getLength() { return bidi.getLength(); }
    public int getBaseLevel() { return bidi.getBaseLevel(); }
    public boolean baseIsLeftToRight() { return bidi.baseIsLeftToRight(); }
    public boolean isLeftToRight() { return bidi.isLeftToRight(); }
    public boolean isRightToLeft() { return bidi.isRightToLeft(); }
    public boolean isMixed() { return bidi.isMixed(); }

    public static boolean requiresBidi(char[] text, int start, int end) {
        if (start < 0 || start > end || end > text.length) throw new IllegalArgumentException("Invalid Bidi text range");
        return Bidi.requiresBidi(text, start, end);
    }

    public static void reorderVisually(byte[] levels, int levelStart, Object[] objects, int objectStart, int count) {
        Bidi.reorderVisually(levels, levelStart, objects, objectStart, count);
    }
}
