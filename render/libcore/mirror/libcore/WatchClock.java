package mirror.libcore;

/** Isolates the watch face's displayed time from Robolectric's uptime and animation scheduling. */
public final class WatchClock {
    private WatchClock() {}

    public static long currentTimeMillis() {
        return Long.getLong("canvas.preview.watchTimeMillis", System.currentTimeMillis());
    }
}
