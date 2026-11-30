package app.plugbrain.android.habits.loop

/**
 * Reads the Habits.csv of Loop Habit Tracker's "Export as CSV" zip. Columns are found by their
 * header, so files from older Loop versions, which lack some columns, are read too.
 *
 * Loop writes: Position, Name, Type, Question, Description, FrequencyNumerator, FrequencyDenominator,
 * Color, Unit, Target Type, Target Value, Archived?, Category.
 */
object LoopHabitsCsv {
  /** @throws IllegalArgumentException when [csv] has no Name or Type column, so it isn't Loop's file. */
  fun parse(csv: String): List<LoopHabit> {
    val rows = parseCsvRows(csv.removePrefix(BYTE_ORDER_MARK))
    val header = rows.firstOrNull() ?: return emptyList()
    val columns = header.withIndex().associate { (index, title) -> title.trim() to index }
    require(NAME in columns && TYPE in columns) { "Not a Loop Habits.csv: missing $NAME or $TYPE column" }

    return rows.drop(1).filter { row -> row.any { it.isNotBlank() } }.mapNotNull { row ->
      fun cell(title: String): String = columns[title]?.let { row.getOrNull(it) }?.trim().orEmpty()
      val type = enumOrNull<LoopHabit.Type>(cell(TYPE)) ?: return@mapNotNull null
      LoopHabit(
        name = cell(NAME),
        type = type,
        position = parseNumber(cell(POSITION))?.toInt() ?: 0,
        color = cell(COLOR),
        question = cell(QUESTION),
        description = cell(DESCRIPTION),
        frequencyNumerator = parseNumber(cell(FREQUENCY_NUMERATOR))?.toInt() ?: 1,
        frequencyDenominator = parseNumber(cell(FREQUENCY_DENOMINATOR))?.toInt() ?: 1,
        unit = cell(UNIT),
        targetType = enumOrNull<LoopHabit.TargetType>(cell(TARGET_TYPE)),
        targetValue = parseNumber(cell(TARGET_VALUE)),
        isArchived = cell(ARCHIVED).equals("true", ignoreCase = true),
        category = cell(CATEGORY),
      )
    }
  }

  private inline fun <reified T : Enum<T>> enumOrNull(name: String): T? =
    enumValues<T>().firstOrNull { it.name.equals(name, ignoreCase = true) }

  private const val BYTE_ORDER_MARK = "\uFEFF"
  private const val POSITION = "Position"
  private const val COLOR = "Color"
  private const val NAME = "Name"
  private const val TYPE = "Type"
  private const val QUESTION = "Question"
  private const val DESCRIPTION = "Description"
  private const val FREQUENCY_NUMERATOR = "FrequencyNumerator"
  private const val FREQUENCY_DENOMINATOR = "FrequencyDenominator"
  private const val UNIT = "Unit"
  private const val TARGET_TYPE = "Target Type"
  private const val TARGET_VALUE = "Target Value"
  private const val ARCHIVED = "Archived?"
  private const val CATEGORY = "Category"
}

/**
 * Splits CSV text into rows of fields: commas between fields, double quotes around fields that hold
 * commas, quotes or line breaks, and doubled quotes inside them, as Loop writes them.
 */
internal fun parseCsvRows(text: String): List<List<String>> = CsvParser(text.replace("\r\n", "\n").replace('\r', '\n')).parse()

private class CsvParser(private val text: String) {
  private val rows = mutableListOf<List<String>>()
  private var row = mutableListOf<String>()
  private val field = StringBuilder()

  fun parse(): List<List<String>> {
    var inQuotes = false
    var index = 0
    while (index < text.length) {
      val char = text[index]
      when {
        inQuotes && char == '"' && text.getOrNull(index + 1) == '"' -> {
          field.append('"')
          index++
        }
        char == '"' -> inQuotes = !inQuotes
        inQuotes -> field.append(char)
        char == ',' -> endField()
        char == '\n' -> endRow()
        else -> field.append(char)
      }
      index++
    }
    if (field.isNotEmpty() || row.isNotEmpty()) endRow()
    return rows
  }

  private fun endField() {
    row.add(field.toString())
    field.clear()
  }

  private fun endRow() {
    endField()
    rows.add(row)
    row = mutableListOf()
  }
}

/**
 * Reads a number the way the phone's language may have written it: "100.0", "100,0" or "١٠٠٫٠".
 */
internal fun parseNumber(text: String): Double? =
  normalizeDigits(text)
    .replace(ARABIC_THOUSANDS_SEPARATOR.toString(), "")
    .replace(ARABIC_DECIMAL_SEPARATOR, '.')
    .replace(',', '.')
    .trim()
    .toDoubleOrNull()

/** Turns Arabic-Indic and Persian digits into ASCII ones, leaving everything else as is. */
internal fun normalizeDigits(text: String): String = buildString(text.length) {
  for (char in text) {
    append(
      when (char) {
        in ARABIC_INDIC_ZERO..ARABIC_INDIC_ZERO + DIGIT_COUNT - 1 -> '0' + (char - ARABIC_INDIC_ZERO)
        in PERSIAN_ZERO..PERSIAN_ZERO + DIGIT_COUNT - 1 -> '0' + (char - PERSIAN_ZERO)
        else -> char
      },
    )
  }
}

private const val ARABIC_INDIC_ZERO = '٠'
private const val PERSIAN_ZERO = '۰'
private const val DIGIT_COUNT = 10
private const val ARABIC_DECIMAL_SEPARATOR = '٫'
private const val ARABIC_THOUSANDS_SEPARATOR = '٬'
