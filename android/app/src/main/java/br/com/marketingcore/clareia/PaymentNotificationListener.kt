package br.com.marketingcore.clareia

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.security.MessageDigest

/** Captures candidates only after the user enables Android notification access. */
class PaymentNotificationListener : NotificationListenerService() {
    private val prefs by lazy { getSharedPreferences("clareia", MODE_PRIVATE) }
    private val db by lazy { LedgerDb(this) }
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!prefs.getBoolean("notification_capture_enabled", false)) return
        val bank=banks[sbn.packageName] ?: return
        if(sbn.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0)return
        val extras=sbn.notification.extras
        val title=extras.getCharSequence("android.title")?.toString().orEmpty()
        val text=(extras.getCharSequence("android.bigText") ?: extras.getCharSequence("android.text"))?.toString().orEmpty()
        val draft=FinanceRules.notificationDraft(title,text) ?: return
        val keyInput="${sbn.packageName}|${sbn.key}|$title|$text|${sbn.postTime/60000}"
        val key = MessageDigest.getInstance("SHA-256").digest(keyInput.toByteArray()).joinToString("") { "%02x".format(it) }
        try{db.queue(draft.copy(description="${draft.description} · $bank",occurredAt=sbn.postTime),key)}catch(_:android.database.SQLException){return}
    }
    override fun onDestroy(){db.close();super.onDestroy()}
    companion object {
        val banks=mapOf("com.nu.production" to "Nubank", "br.com.intermedium" to "Inter", "com.itau" to "Itaú", "br.com.bb.android" to "Banco do Brasil", "com.picpay" to "PicPay", "com.mercadopago.wallet" to "Mercado Pago", "com.bradesco" to "Bradesco", "com.santander.app" to "Santander", "br.com.c6bank.app" to "C6 Bank", "br.com.uol.ps.myaccount" to "PagBank", "br.gov.caixa.tem" to "Caixa Tem")
    }
}
