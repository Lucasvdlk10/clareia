package br.com.marketingcore.clareia

import org.junit.Test
import org.junit.Assert.*
class MoneyTest {
 @Test fun groupedAndInvalidAmounts(){
    assertEquals(123400L, FinanceRules.parseBrazilianAmount("1.234"))
    assertEquals(1245L, FinanceRules.parseBrazilianAmount("12.45"))
    listOf("1e5","4,289","1.2.3","-1","0,001","2 5","99999999999999999").forEach { assertNull(it, FinanceRules.parseBrazilianAmount(it)) }
 }
 @Test fun cardDigitsAreNotMoney(){
    assertEquals(2350L,FinanceRules.notificationDraft("Cartão 1234","Compra aprovada de R$ 23,50")?.amountCents)
    listOf("Compra no cartão final 1234", "Código Pix: 894580. R$ 55,00", "Pix agendado de R$ 88,00", "Compra não aprovada R$ 10,00", "Compra R$ 5,00 saldo R$ 20,00").forEach{ assertNull(it,FinanceRules.notificationDraft("",it)) }
 }
}
