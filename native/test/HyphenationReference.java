import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import java.util.Locale;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 37, manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HyphenationReference {
    private static int edit(StaticLayout layout, String name, int line) throws Exception {
        return (Integer) StaticLayout.class.getMethod(name, int.class).invoke(layout, line);
    }
    @Test public void compareHyphensAuto() throws Exception {
        var text = "Internationalization facilitates interoperability between unprecedented implementations.";
        var paint = new TextPaint();
        paint.setFlags(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.EMBEDDED_BITMAP_TEXT_FLAG);
        paint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        paint.setTextSize(20);
        paint.setTextLocale(Locale.US);
        for (var frequency : new int[] {Layout.HYPHENATION_FREQUENCY_NONE, Layout.HYPHENATION_FREQUENCY_FULL_FAST}) {
            var layout = StaticLayout.Builder.obtain(text, 0, text.length(), paint, 123)
                .setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY)
                .setHyphenationFrequency(frequency).build();
            for (int i = 0; i < layout.getLineCount(); ++i) {
                System.out.printf(Locale.ROOT, "HY %d %d %d %d %.8f%n", frequency, layout.getLineEnd(i),
                    edit(layout, "getStartHyphenEdit", i), edit(layout, "getEndHyphenEdit", i), layout.getLineWidth(i));
            }
        }
    }
}
