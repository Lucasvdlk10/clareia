package br.com.marketingcore.clareia

import java.util.Locale

/** Pure Kotlin utilities shared by entry form and notification review. */
object FinanceRules {
    enum class Kind { INCOME, EXPENSE }

    data class Draft(
        val amountCents: Long,
        val kind: Kind,
        val description: String,
        val source: String = "manual",
        val category: String = "Outros",
        val occurredAt: Long = System.currentTimeMillis(),
    )

    fun parseBrazilianAmount(raw: String): Long? {
        val money=raw.trim().removePrefix("R$").trim()
        if(money.length !in 1..15) return null
        val normalized=when {
            Regex("""[1-9]\d{0,2}(?:\.\d{3})+(?:,\d{1,2})?""").matches(money) -> money.replace(".","").replace(',','.')
            Regex("""\d+(?:[.,]\d{1,2})?""").matches(money) -> money.replace(',','.')
            else -> return null
        }
        return normalized.toBigDecimal().movePointRight(2).longValueExact().takeIf { it in 1..100_000_000_000L }
    }
    fun formatBrl(cents:Long):String=java.text.NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR")).format(java.math.BigDecimal.valueOf(cents,2))
    fun notificationDraft(title:String,body:String):Draft? {
        val s=(title.take(150)+" "+body.take(550)).lowercase().replace(Regex("""\s+""")," ")
        if(Regex("c[oó]digo|senha|token|otp|estorn|recus|negad|cancel|tentativa|n[aã]o |agend|limite|pendent|solicit|promo[cç]|autorize|pague |expir|vence|falhou|simul|oferta").containsMatchIn(s)) return null
        val incoming=Regex("pix recebido|recebeu (?:um |uma )?(?:pix|r\\$|transfer)|transferência recebida|pagamento recebido|crédito recebido").containsMatchIn(s)
        val outgoing=Regex("compra|pagamento (?:realizado|efetuado|aprovado)|pix (?:enviado|realizado|efetuado)|transferiu|transferência enviada|você enviou").containsMatchIn(s)
        if(incoming==outgoing) return null
        val amount=Regex("""r\$\s*([0-9.]+(?:,\d+)?)(?![0-9]|[,.]\d)""").findAll(s).singleOrNull() ?: return null
        val cents=parseBrazilianAmount(amount.groupValues[1].trimEnd('.')) ?: return null
        val label=when {incoming->"Recebimento"; "compra" in s -> "Compra";"pix" in s -> "Pix enviado";else->"Pagamento"}
        return Draft(cents,if(incoming)Kind.INCOME else Kind.EXPENSE,label,"notification")
    }
}
