package br.com.marketingcore.clareia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppPoliciesTest {
    @Test fun startupOpensHomeWithoutGoogleLoginWhenBiometricsAreOff() {
        assertEquals(StartupDestination.HOME, AppStartupPolicy.initialDestination(biometricEnabled = false))
        assertEquals(StartupDestination.BIOMETRIC_PROMPT, AppStartupPolicy.initialDestination(biometricEnabled = true))
    }

    @Test fun systemInsetsAreAddedToExistingContentPadding() {
        val result = AppInsetsPolicy.withSystemBars(
            base = ContentPadding(left = 18, top = 10, right = 18, bottom = 20),
            systemBars = ContentPadding(left = 0, top = 28, right = 0, bottom = 32)
        )
        assertEquals(ContentPadding(left = 18, top = 38, right = 18, bottom = 52), result)
    }

    @Test fun themePreferenceIsStableAndDefaultsToDark() {
        assertEquals(ClareiaTheme.DARK, ClareiaTheme.fromPreference(null))
        assertEquals(ClareiaTheme.LIGHT, ClareiaTheme.fromPreference("light"))
        assertEquals(ClareiaTheme.DARK, ClareiaTheme.fromPreference("dark"))
        assertEquals(ClareiaTheme.DARK, ClareiaTheme.fromPreference("unrecognized"))
    }

    @Test fun statementTotalsSeparateIncomeExpenseAndNet() {
        val rows = listOf(
            StatementRecord(10_000, "INCOME", "Salário", "Pagamento", 10L),
            StatementRecord(1_250, "EXPENSE", "Mercado", "Compras", 20L),
            StatementRecord(1_750, "EXPENSE", "Transporte", "Ônibus", 30L)
        )
        assertEquals(StatementTotals(incomeCents = 10_000, expenseCents = 3_000, netCents = 7_000), StatementRules.summarize(rows))
    }

    @Test fun statementPeriodIsStartInclusiveAndEndExclusive() {
        assertTrue(StatementRules.isInPeriod(100L, 100L, 200L))
        assertTrue(StatementRules.isInPeriod(199L, 100L, 200L))
        assertFalse(StatementRules.isInPeriod(200L, 100L, 200L))
        assertFalse(StatementRules.isInPeriod(99L, 100L, 200L))
    }

    @Test fun statementPagesAreBoundedAndEmptyStatementStillHasOnePage() {
        assertEquals(1, StatementRules.pageCount(0))
        assertEquals(1, StatementRules.pageCount(StatementRules.ROWS_PER_PAGE))
        assertEquals(2, StatementRules.pageCount(StatementRules.ROWS_PER_PAGE + 1))
        assertEquals(1, StatementRules.pages(emptyList()).size)
        val rows=List(StatementRules.ROWS_PER_PAGE+1){StatementRecord(100,"EXPENSE","Outros","Item $it",it.toLong())}
        assertEquals(StatementRules.ROWS_PER_PAGE+1,StatementRules.pages(rows).flatten().size)
        assertEquals(2,StatementRules.pages(rows).size)
    }
}
