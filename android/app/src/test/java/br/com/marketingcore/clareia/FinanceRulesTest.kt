package br.com.marketingcore.clareia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FinanceRulesTest {
    @Test fun brazilianCurrencyParsesWithoutFloatingPointDrift() {
        assertEquals(123456L, FinanceRules.parseBrazilianAmount("R$ 1.234,56"))
        assertEquals(50L, FinanceRules.parseBrazilianAmount("0,50"))
        assertNull(FinanceRules.parseBrazilianAmount("0"))
        assertNull(FinanceRules.parseBrazilianAmount("not money"))
    }

    @Test fun receivedPixDraftIsIncomeAndRequiresAmount() {
        val draft = FinanceRules.notificationDraft("Pix recebido", "Você recebeu R$ 25,00 de Ana")!!
        assertEquals(2500L, draft.amountCents)
        assertEquals(FinanceRules.Kind.INCOME, draft.kind)
        assertEquals("notification", draft.source)
        assertNull(FinanceRules.notificationDraft("Pix recebido", "Você recebeu uma mensagem"))
    }

    @Test fun rejectedOrCancelledAlertsAreIgnored() {
        assertNull(FinanceRules.notificationDraft("Compra negada", "Tentativa de compra R$ 70,00"))
    }
}
