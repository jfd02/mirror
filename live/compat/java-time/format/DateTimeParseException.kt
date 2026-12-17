package java.time.format

import java.time.DateTimeException

class DateTimeParseException(
    message: String,
    parsedData: CharSequence,
    val errorIndex: Int,
    cause: Throwable? = null,
) : DateTimeException(message, cause) {
    val parsedString: String = parsedData.toString()
}
