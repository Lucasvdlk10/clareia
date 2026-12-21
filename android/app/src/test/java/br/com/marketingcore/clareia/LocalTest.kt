package br.com.marketingcore.clareia
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.widget.*
import android.view.*
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="pt-rBR-w320dp-h640dp")
class LocalTest {
 @Test fun offlineAndPrivate(){
  val a=Robolectric.buildActivity(MainActivity::class.java).setup().get()
  assertEquals(-1,a.packageManager.checkPermission("android.permission.INTERNET",a.packageName))
  assertNotEquals(0,a.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE)
 }
 private fun tree(v:View):List<View> = listOf(v)+if(v is ViewGroup)(0 until v.childCount).flatMap{tree(v.getChildAt(it))} else emptyList()
 @Test fun entryEditAndPersistence(){
  val a=Robolectric.buildActivity(MainActivity::class.java).setup().get()
  fun widgets()=tree(a.window.decorView)
  fun tap(s:String){assertTrue("Ausente: $s",widgets().filterIsInstance<TextView>().any{ it.text.toString().contains(s) && it.isClickable && it.run{performClick(); if(this is RadioButton)isChecked else true} })}
  tap("Novo lançamento");val fields=widgets().filterIsInstance<EditText>();fields[0].setText("23,50");fields[1].setText("Freela");tap("Entrada");tap("Salvar lançamento")
  LedgerDb(a).use{assertEquals("INCOME",it.allEntries().single().kind)}
  widgets().filterIsInstance<TextView>().first{it.text.toString()=="Freela"}.let{((it.parent as View).parent as View).performClick()}
  tap("Saída");tap("Salvar alterações");LedgerDb(a).use{assertEquals("EXPENSE",it.allEntries().single().kind)}
  tap("Extrato");tap("Exportar extrato em PDF");assertEquals("application/pdf",org.robolectric.Shadows.shadowOf(a).nextStartedActivity.type)
 }
 @Test fun multipleDraftsRequireReview(){
  val a=Robolectric.buildActivity(MainActivity::class.java).setup().get()
  fun widgets()=tree(a.window.decorView)
  fun tap(s:String){assertTrue(s,widgets().filterIsInstance<TextView>().any{it.text.toString().contains(s)&&it.performClick()})}
  tap("Conversar");widgets().filterIsInstance<EditText>().first().setText("Gastei 35 no mercado e recebi 100 de freela e devo 30 de luz");tap("Separar lançamentos")
  LedgerDb(a).use{ assertTrue(it.allEntries().isEmpty());assertEquals(3,it.pending().size) }
  tap("Revisar e salvar");tap("Salvar lançamento")
  LedgerDb(a).use{assertEquals(2,it.pending().size);assertEquals(3500L,it.allEntries().single().cents)}
 }

 @Test fun billOutsideBalanceUntilPaidAndDuplicateBlocked(){
  val a=Robolectric.buildActivity(MainActivity::class.java).setup().get()
  LedgerDb(a).use{db->
   val d=FinanceRules.Draft(2500,FinanceRules.Kind.EXPENSE,"Luz")
   db.saveReviewed(d,bill=true);assertEquals(0L,db.totals(0,Long.MAX_VALUE).second)
   db.saveReviewed(d,settleId=db.bills().single().first);assertTrue(db.bills().isEmpty());assertEquals(2500L,db.totals(0,Long.MAX_VALUE).second)
   db.queue(d,"ref");val id=db.pending().single().first;db.saveReviewed(d,pendingId=id);db.queue(d,"ref");assertTrue(db.pending().isEmpty())
   assertTrue(runCatching{db.saveReviewed(d,pendingId=id)}.isFailure);assertEquals(2,db.allEntries().size)
   db.remove(db.allEntries().first().id);assertEquals(1,db.allEntries().size);db.clearAll();assertTrue(db.allEntries().isEmpty())
  }
 }
 @Test fun reviewNanoResponse(){
    val output="""[{"tipo":"entrada","centavos":1000,"descricao":"Freela"},{"tipo":"conta","centavos":1200,"descricao":"Luz"}]"""
    assertEquals(listOf("nano","due"),Voice.decode(output).map{it.source})
    assertTrue(runCatching{Voice.decode(output.replace("1200","-1"))}.isFailure)
    assertTrue(runCatching{Voice.decode("[]")}.isFailure)
 }
 @Test fun notificationsOffAndSettingsNavigation(){
    val a=Robolectric.buildActivity(MainActivity::class.java).setup().get()
    fun tap(s:String){assertTrue(s,tree(a.window.decorView).filterIsInstance<Button>().any{it.text.toString().contains(s)&&it.performClick()})}
    tap("⚙");tap("Configurar alertas")
    val dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();dialog.getButton(-2).performClick()
    assertFalse(a.getSharedPreferences("clareia",0).getBoolean("notification_capture_enabled",false));tap("Exportar lançamentos")
    assertEquals("application/json",org.robolectric.Shadows.shadowOf(a).nextStartedActivity.type)
    tap("‹");tap("Contas a pagar");tap("Nova conta");tap("‹");tap("Histórico");tap("‹");tap("Revisar");tap("‹");tap("Conversar")
 }
 @Test @Config(sdk=[29]) fun startsOnAndroid10(){
   val a=Robolectric.buildActivity(MainActivity::class.java).setup().get()
   assertTrue(tree(a.window.decorView).filterIsInstance<Button>().any{ it.text.toString()=="Conversar" })
 }
 @Test fun noMisreadAmbiguity(){
   for(s in listOf("não gastei 50", "gastei 1,555 no mercado", "gastei 2 vezes 15", "gastei 200 e 30")) assertTrue(s,Voice.local(s).isEmpty())
 }

 @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
 @Config(qualifiers="pt-rBR-w390dp-h844dp-xhdpi",sdk=[35])
 fun dashboardCapture(){
    val c=Robolectric.buildActivity(MainActivity::class.java).setup();val a=c.get()
    LedgerDb(a).use{db->
      db.saveReviewed(FinanceRules.Draft(320000,FinanceRules.Kind.INCOME,"Salário",category="Salário"))
      db.saveReviewed(FinanceRules.Draft(85000,FinanceRules.Kind.EXPENSE,"Aluguel",category="Moradia"))
      db.saveReviewed(FinanceRules.Draft(21450,FinanceRules.Kind.EXPENSE,"Mercado",category="Alimentação"))
      db.saveReviewed(FinanceRules.Draft(9000,FinanceRules.Kind.EXPENSE,"Luz"),bill=true)
    }
    val view=a.window.decorView
    tree(view).filterIsInstance<Button>().first{it.text.toString()=="Histórico"}.performClick()
    tree(view).filterIsInstance<Button>().first{it.text.toString()=="‹"}.performClick()
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    val w=780;val h=1688
    view.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));view.layout(0,0,w,h)
    val bitmap=android.graphics.Bitmap.createBitmap(w,h,android.graphics.Bitmap.Config.ARGB_8888);view.draw(android.graphics.Canvas(bitmap))
    java.io.File("build/painel.png").outputStream().use{bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
    assertTrue(tree(view).filterIsInstance<TextView>().any{it.text.contains("2.135,50")})
 }

 @Test fun privateListenerWithConsentAndFinancialFilter(){
    val svc=Robolectric.buildService(PaymentNotificationListener::class.java).create().get()
    val info=svc.packageManager.getServiceInfo(android.content.ComponentName(svc,PaymentNotificationListener::class.java),0)
    assertFalse(info.exported)
    val db=LedgerDb(svc)
    fun post(pkg:String){
      val n=android.app.Notification.Builder(svc,"bank").setContentTitle("Cartão 1234").setContentText("Compra aprovada de R$ 23,50 na loja").build()
      svc.onNotificationPosted(android.service.notification.StatusBarNotification(pkg,pkg,5,"test",1,2,0,n,android.os.Process.myUserHandle(),120010L))
    }
    post("com.nu.production");assertTrue(db.pending().isEmpty())
    svc.getSharedPreferences("clareia",0).edit().putBoolean("notification_capture_enabled",true).commit()
    post("outside");assertTrue(db.pending().isEmpty());post("com.nu.production");post("com.nu.production")
    assertEquals(2350L,db.pending().single().second.amountCents);assertTrue(db.allEntries().isEmpty());db.close()
 }
 @Test fun avoidPartialCurrencyAndThousands(){
    assertNull(FinanceRules.notificationDraft("Compra aprovada","R$ 25,500"))
    assertNull(FinanceRules.notificationDraft("Compra aprovada","R$ 1.234,56 e R$ 2,00"))
    assertTrue(Voice.local("gastei 2 mil no curso").isEmpty())
    assertTrue(Voice.local("recebi 1.500,00 e paguei 15,90 no café").map{it.amountCents}==listOf(150000L,1590L))
 }
 @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) fun exportsSimulatedPdf(){
   val activity=Robolectric.buildActivity(MainActivity::class.java).setup().get()
   fun tap(s:String){assertTrue(s,tree(activity.window.decorView).filterIsInstance<Button>().any{it.text.toString().contains(s) && it.performClick()})}
   LedgerDb(activity).use{db->repeat(36){db.saveReviewed(FinanceRules.Draft(100,FinanceRules.Kind.EXPENSE,"Café"))}}
   tap("Extrato");tap("Exportar extrato em PDF")
   val file=java.io.File(activity.cacheDir,"teste.pdf")
   org.robolectric.Shadows.shadowOf(activity.contentResolver).registerOutputStream(android.net.Uri.fromFile(file),file.outputStream())
   org.robolectric.Shadows.shadowOf(activity).receiveResult(org.robolectric.Shadows.shadowOf(activity).nextStartedActivity,android.app.Activity.RESULT_OK,android.content.Intent().setData(android.net.Uri.fromFile(file)))
   org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
   val result=org.robolectric.shadows.ShadowToast.getTextOfLatestToast()
   val err=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()?.let{org.robolectric.Shadows.shadowOf(it).message}
   assertEquals("status=$result err=$err", "%PDF",file.readBytes().take(4).toByteArray().decodeToString())
   assertTrue(file.readText().contains("/Count 2"))
   file.copyTo(java.io.File("build/teste-extrato.pdf"),overwrite=true)
 }
}
