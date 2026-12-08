package com.ecity.calorietracker.domain.export

import com.ecity.calorietracker.domain.model.Meal
import java.math.BigDecimal

/** One exported log line. */
data class ExportRow(
    val date: String,
    val meal: Meal,
    val foodId: String,
    val foodName: String,
    val servings: Double,
    val kcal: Int,
)

/** Writes log rows as RFC 4180 CSV (comma-separated, CRLF line endings, quoted where needed). */
object LogCsvWriter {

    val HEADER = listOf("date", "meal", "food_id", "food_name", "servings", "kcal")

    fun write(rows: List<ExportRow>): String = buildString {
        appendRow(HEADER)
        rows.forEach { r ->
            appendRow(
                listOf(
                    r.date,
                    r.meal.name.lowercase(),
                    r.foodId,
                    neutraliseFormula(r.foodName),
                    formatServings(r.servings),
                    r.kcal.toString(),
                ),
            )
        }
    }

    private fun StringBuilder.appendRow(fields: List<String>) {
        fields.joinTo(this, ",") { escape(it) }
        append("\r\n")
    }

    /** Quotes a field when it contains a comma, quote, or line break; inner quotes are doubled. */
    fun escape(field: String): String =
        if (field.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + field.replace("\"", "\"\"") + "\""
        } else {
            field
        }

    /**
     * Spreadsheet apps run cells that start with = + - @ as formulas. Custom food names are
     * user-typed, so such names get a leading apostrophe to keep them as plain text.
     */
    fun neutraliseFormula(text: String): String =
        if (text.firstOrNull() in FORMULA_PREFIXES) "'$text" else text

    /** 1.0 → "1", 1.5 → "1.5", independent of locale. */
    fun formatServings(value: Double): String =
        BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

    private val FORMULA_PREFIXES = setOf('=', '+', '-', '@', '\t', '\r')
}
