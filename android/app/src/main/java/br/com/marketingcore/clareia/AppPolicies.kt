package br.com.marketingcore.clareia

/** Pure policies shared by the Android UI and JVM tests. */
data class ContentPadding(val left: Int, val top: Int, val right: Int, val bottom: Int)

enum class ClareiaTheme {
    DARK, LIGHT;

    companion object {
        fun fromPreference(value: String?): ClareiaTheme =
            if (value.equals("light", ignoreCase = true)) LIGHT else DARK
    }
}

enum class StartupDestination { HOME, BIOMETRIC_PROMPT }

object AppStartupPolicy {
    fun initialDestination(biometricEnabled: Boolean): StartupDestination =
        if (biometricEnabled) StartupDestination.BIOMETRIC_PROMPT else StartupDestination.HOME
}

object AppInsetsPolicy {
    fun withSystemBars(base: ContentPadding, systemBars: ContentPadding) = ContentPadding(
        left = base.left + systemBars.left,
        top = base.top + systemBars.top,
        right = base.right + systemBars.right,
        bottom = base.bottom + systemBars.bottom
    )
}

data class StatementRecord(
    val amountCents: Long,
    val kind: String,
    val category: String,
    val description: String,
    val timestamp: Long
)

data class StatementTotals(val incomeCents: Long, val expenseCents: Long, val netCents: Long)

object StatementRules {
    const val ROWS_PER_PAGE = 35

    fun summarize(rows: List<StatementRecord>): StatementTotals {
        require(rows.all { it.amountCents > 0 && it.kind in setOf("INCOME", "EXPENSE") })
        val income = rows.filter { it.kind == "INCOME" }.sumOf { it.amountCents }
        val expense = rows.filter { it.kind == "EXPENSE" }.sumOf { it.amountCents }
        return StatementTotals(income, expense, income - expense)
    }

    fun isInPeriod(timestamp: Long, startInclusive: Long, endExclusive: Long): Boolean {
        require(startInclusive < endExclusive)
        return timestamp >= startInclusive && timestamp < endExclusive
    }

    fun pageCount(rowCount: Int, rowsPerPage: Int = ROWS_PER_PAGE): Int {
        require(rowCount >= 0 && rowsPerPage > 0)
        return maxOf(1, (rowCount + rowsPerPage - 1) / rowsPerPage)
    }

    fun pages(rows: List<StatementRecord>, rowsPerPage: Int = ROWS_PER_PAGE): List<List<StatementRecord>> {
        require(rowsPerPage > 0)
        if (rows.isEmpty()) return listOf(emptyList())
        return rows.chunked(rowsPerPage)
    }
}
