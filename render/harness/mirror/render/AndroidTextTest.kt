package mirror.render

import android.icu.lang.UCharacter
import android.icu.text.Normalizer2
import android.icu.util.VersionInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.math.BigDecimal
import java.text.Bidi
import java.text.BreakIterator
import java.text.Collator
import java.text.DateFormat
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.Normalizer
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.text.StringCharacterIterator
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import android.icu.text.Bidi as AndroidBidi
import android.icu.text.BreakIterator as AndroidBreakIterator
import android.icu.text.DateFormat as AndroidDateFormat
import android.icu.text.DecimalFormat as AndroidDecimalFormat
import android.icu.text.DecimalFormatSymbols as AndroidDecimalFormatSymbols
import android.icu.text.NumberFormat as AndroidNumberFormat
import android.icu.text.SimpleDateFormat as AndroidSimpleDateFormat

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AndroidTextTest {
    @Test
    fun boundaries() {
        assertEquals(78, VersionInfo.ICU_VERSION.major)
        val fixtures = listOf(
            Locale.US to "https://www.example.com/path/to?start=42&end=60",
            Locale.US to "1:23:45 / 12:03",
            Locale.JAPAN to "東京、京都。テスト",
            Locale.SIMPLIFIED_CHINESE to "你好，世界。你好",
            Locale.US to "a 👩🏽‍💻 🇺🇸 ❤️ b",
            Locale.forLanguageTag("th-TH") to "ภาษาไทยภาษาอังกฤษ",
        )
        for ((locale, text) in fixtures) {
            val iterators = listOf(
                BreakIterator.getLineInstance(locale) to AndroidBreakIterator.getLineInstance(locale),
                BreakIterator.getWordInstance(locale) to AndroidBreakIterator.getWordInstance(locale),
                BreakIterator.getSentenceInstance(locale) to AndroidBreakIterator.getSentenceInstance(locale),
                BreakIterator.getCharacterInstance(locale) to AndroidBreakIterator.getCharacterInstance(locale),
            )
            for ((java, android) in iterators) {
                // A nonzero CharacterIterator begin offset catches accidental substring or UTF-8 indexing.
                val enclosed = "[$text]"
                java.setText(StringCharacterIterator(enclosed, 1, enclosed.lastIndex, 1))
                android.setText(StringCharacterIterator(enclosed, 1, enclosed.lastIndex, 1))
                val expected = generateSequence(android.first()) { android.next().takeUnless { it == -1 } }.toList()
                assertEquals(text, expected, generateSequence(java.first()) { java.next().takeUnless { it == -1 } }.toList())
                assertEquals(expected.asReversed(), generateSequence(java.last()) { java.previous().takeUnless { it == -1 } }.toList())
                assertEquals(expected[1], (java.clone() as BreakIterator).following(expected[0]))
                assertEquals(expected.last(), java.last())
            }
        }
        // The reference API must actually cross the bridge even for fixtures that the host JDK also passes.
        assertEquals("mirror.libcore.IcuBreakIterator", BreakIterator.getLineInstance().javaClass.name)
    }

    @Test
    fun bidiRuns() {
        val text = "abc (עברית 12) العربية"
        val chars = text.toCharArray()
        assertEquals(AndroidBidi.requiresBidi(chars, 0, chars.size), Bidi.requiresBidi(chars, 0, chars.size))
        val java = Bidi(chars, 0, null, 0, chars.size, Bidi.DIRECTION_RIGHT_TO_LEFT).createLineBidi(0, text.length)
        val android = AndroidBidi(text, AndroidBidi.DIRECTION_RIGHT_TO_LEFT).createLineBidi(0, text.length)
        assertEquals(android.runCount, java.runCount)
        for (run in 0 until java.runCount) {
            assertEquals(android.getRunStart(run), java.getRunStart(run))
            assertEquals(android.getRunLimit(run), java.getRunLimit(run))
            assertEquals(android.getRunLevel(run), java.getRunLevel(run))
        }
        assertEquals("mirror.libcore.IcuBidi", java.javaClass.name)
        assertEquals(1, java.createLineBidi(0, 0).runCount)
    }

    @Test
    fun previewNumbers() {
        for (locale in listOf(Locale.US, Locale.FRANCE, Locale.forLanguageTag("ar-EG"), Locale.forLanguageTag("en-IN"))) {
            val currency = NumberFormat.getCurrencyInstance(locale)
            val androidCurrency = AndroidNumberFormat.getCurrencyInstance(locale)
            val price = BigDecimal("1234567.89")
            assertEquals(locale.toString(), androidCurrency.format(price), currency.format(price))
            assertEquals(AndroidNumberFormat.getIntegerInstance(locale).format(1234567L),
                NumberFormat.getIntegerInstance(locale).format(1234567L))
            assertEquals(AndroidNumberFormat.getPercentInstance(locale).format(0.43),
                NumberFormat.getPercentInstance(locale).format(0.43))
            val speed = DecimalFormat("0.0#", DecimalFormatSymbols.getInstance(locale))
            val androidSpeed = AndroidDecimalFormat("0.0#", AndroidDecimalFormatSymbols.getInstance(locale))
            assertEquals(androidSpeed.format(1.25), speed.format(1.25))
            val timestamp = AndroidDecimalFormat("00", AndroidDecimalFormatSymbols.getInstance(locale))
            assertEquals(timestamp.format(2) + ":" + timestamp.format(47), String.format(locale, "%02d:%02d", 2, 47))
        }
        assertEquals("4.25 MB", String.format(null, "%.2f MB", 4.25))
    }

    @Test
    fun previewDates() {
        val date = Date(1_719_854_460_000L)
        val timeZone = TimeZone.getTimeZone("UTC")
        val androidZone = android.icu.util.TimeZone.getTimeZone("UTC")
        for (locale in listOf(Locale.US, Locale.FRANCE, Locale.JAPAN, Locale.forLanguageTag("ar-EG"))) {
            val icuDate = AndroidDateFormat.getDateInstance(AndroidDateFormat.LONG, locale)
            val icuTime = AndroidDateFormat.getTimeInstance(AndroidDateFormat.SHORT, locale)
            val cases = listOf(
                DateFormat.getDateInstance(DateFormat.LONG, locale) to icuDate,
                DateFormat.getTimeInstance(DateFormat.SHORT, locale) to icuTime,
                SimpleDateFormat("EEE, MMM d yyyy", locale) to AndroidSimpleDateFormat("EEE, MMM d yyyy", locale),
            )
            for ((java, android) in cases) {
                java.timeZone = timeZone
                android.timeZone = androidZone
                val icu = android.format(date)
                val expected = if (locale == Locale.US) icu.replace('\u202f', ' ') else icu
                assertEquals(locale.toString(), expected, java.format(date))
            }
            val dateTime = DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT, locale)
            dateTime.timeZone = timeZone
            val combined = icuDate.format(date) + " " + icuTime.format(date)
            assertEquals(if (locale == Locale.US) combined.replace('\u202f', ' ') else combined, dateTime.format(date))
        }
    }

    @Test
    fun unicodePropertiesAndLocaleData() {
        val collator = android.icu.text.Collator.getInstance(Locale.forLanguageTag("sv-SE"))
        val java = Collator.getInstance(Locale.forLanguageTag("sv-SE"))
        assertEquals(collator.compare("ö", "z"), java.compare("ö", "z"))
        assertEquals(Normalizer2.getNFKCInstance().normalize("Ａé"), Normalizer.normalize("Ａé", Normalizer.Form.NFKC))
        val codePoint = 0x1C89 // CYRILLIC CAPITAL LETTER TJE, added in Unicode 16.
        assertEquals(UCharacter.isLetter(codePoint), Character.isLetter(codePoint))
        assertEquals(UCharacter.toLowerCase(codePoint), Character.toLowerCase(codePoint))
        assertNotEquals(Character.UNASSIGNED.toInt(), Character.getType(codePoint))
        assertEquals(android.icu.util.ULocale.forLocale(Locale.JAPAN).getDisplayName(android.icu.util.ULocale.FRENCH),
            Locale.JAPAN.getDisplayName(Locale.FRENCH))
    }
}
