package br.com.marketingcore.clareia

import android.Manifest
import android.speech.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import android.app.Activity
import android.app.AlertDialog
import android.app.KeyguardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executor

class MainActivity : Activity() {
    private lateinit var db: LedgerDb
    private var backAction:(()->Unit)?=null
    private var speech:SpeechRecognizer?=null
    private var transcript:EditText?=null
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
    private var analysis:Job?=null
    private var settingsVisible=false
    private var stopped=false
    private var dialog:AlertDialog?=null
    @Deprecated("Use system navigation")
    override fun onBackPressed(){backAction?.invoke() ?: super.onBackPressed()}
    override fun onStop(){
        stopped=true;stopListening();analysis?.cancel()
        if(unlocked && prefs.getBoolean("biometric_enabled",false)){
            unlocked=false;dialog?.dismiss();backAction=null;settingsVisible=false;setContentView(FrameLayout(this))
        }
        super.onStop()
    }
    override fun onStart(){super.onStart();if(stopped && !unlocked)authenticate();stopped=false}
    override fun onResume(){super.onResume();if(unlocked&&settingsVisible)showSettings()}
    override fun onDestroy(){scope.cancel();stopListening();dialog?.dismiss();db.close();super.onDestroy()}
    private fun attempt(work:()->Unit){try{work()}catch(_:Exception){message("Não foi possível concluir. Confira os dados e o espaço livre.")}}
    private fun confirm(title:String,body:String,yes:String,action:()->Unit){
        dialog=AlertDialog.Builder(this).setTitle(title).setMessage(body).setNegativeButton("Cancelar",null).setPositiveButton(yes){_,_->attempt(action)}.show()
    }
    private lateinit var container: LinearLayout
    private val prefs by lazy { getSharedPreferences("clareia", MODE_PRIVATE) }
    private val themeMode get() = ClareiaTheme.fromPreference(prefs.getString("theme_mode", "dark"))
    private val isDark get() = themeMode == ClareiaTheme.DARK
    private val bg get() = getColor(if(isDark)R.color.paper else R.color.paper_light)
    private val leaf get() = getColor(if(isDark)R.color.leaf else R.color.leaf_light)
    private val ink get() = getColor(if(isDark)R.color.ink else R.color.ink_light)
    private val muted get() = getColor(if(isDark)R.color.muted else R.color.muted_light)
    private val white get() = getColor(if(isDark)R.color.white else R.color.white_light)
    private val surface get() = getColor(if(isDark)R.color.surface else R.color.surface_light)
    private val surfaceHigh get() = getColor(if(isDark)R.color.surface_high else R.color.surface_high_light)
    private val border get() = getColor(if(isDark)R.color.border else R.color.border_light)
    private val warm get() = getColor(if(isDark)R.color.accent_warm else R.color.accent_warm_light)
    private val heroGreen get() = getColor(if(isDark)R.color.hero_green else R.color.hero_green_light)
    private val buttonText get() = if(isDark)bg else white
    private var unlocked = false
    private var pendingExport = ""
    private var pendingThemeRecreation = false
    private var pendingPdfPeriod: MonthPeriod? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        val initialTheme=ClareiaTheme.fromPreference(getSharedPreferences("clareia", MODE_PRIVATE).getString("theme_mode", "dark"))
        setTheme(if(initialTheme==ClareiaTheme.LIGHT)R.style.AppThemeLight else R.style.AppTheme)
        super.onCreate(savedInstanceState)
        window.addFlags(FLAG_SECURE)
        db=LedgerDb(this)

        val destination=AppStartupPolicy.initialDestination(prefs.getBoolean("biometric_enabled",false))
        if(destination==StartupDestination.HOME){unlocked=true;showHome()}else authenticate()
    }
    override fun onSaveInstanceState(outState:Bundle){outState.putBoolean("theme_recreation",pendingThemeRecreation);super.onSaveInstanceState(outState)}

    private fun authenticate(){
        val km=getSystemService(KEYGUARD_SERVICE) as KeyguardManager
        if(!km.isDeviceSecure){confirm("Bloqueio necessário","Configure um PIN ou biometria no Android para voltar a acessar o Clareia.","Segurança"){startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))};return}
        try{val executor=Executor{it.run()};BiometricPrompt.Builder(this).setTitle("Desbloquear Clareia").setSubtitle("Confirme sua identidade para acessar suas finanças").setDeviceCredentialAllowed(true).build().authenticate(android.os.CancellationSignal(),executor,object:BiometricPrompt.AuthenticationCallback(){
            override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){runOnUiThread{unlocked=true;showHome()}}
            override fun onAuthenticationError(errorCode:Int,errString:CharSequence){finish()}
        })}catch(_:Exception){finish()}
    }

    private var selectedMonthOffset = 0
    private data class MonthPeriod(val start: Long, val endExclusive: Long, val label: String)
    private fun monthPeriod(): MonthPeriod {
        val locale=Locale("pt","BR")
        val start=Calendar.getInstance().apply{set(Calendar.DAY_OF_MONTH,1);set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0);add(Calendar.MONTH,selectedMonthOffset)}
        val end=(start.clone() as Calendar).apply{add(Calendar.MONTH,1)}
        val label=SimpleDateFormat("MMMM 'de' yyyy",locale).format(Date(start.timeInMillis)).replaceFirstChar{it.titlecase(locale)}
        return MonthPeriod(start.timeInMillis,end.timeInMillis,label)
    }

    private fun base(title:String,showSettingsButton:Boolean=true,back:(()->Unit)?=null){
        stopListening();transcript=null;analysis?.cancel();backAction=back;settingsVisible=false
        container=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(18),dp(10),dp(18),dp(20));setBackgroundColor(bg)}
        val scroll=ScrollView(this).apply{isFillViewport=true;setBackgroundColor(bg);addView(container)}
        if(Build.VERSION.SDK_INT>=30)window.setDecorFitsSystemWindows(false)
        else window.decorView.systemUiVisibility=window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        setContentView(scroll)
        applySystemBarStyle()
        applySafeInsets(scroll)
        val bar=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL;setPadding(0,0,0,dp(10))}
        if(back!=null)bar.addView(button("‹",false){back()},LinearLayout.LayoutParams(dp(48),dp(48)))
        val logo=ImageView(this).apply{setImageResource(R.drawable.clareia_leaf);scaleType=ImageView.ScaleType.CENTER_CROP}
        bar.addView(logo,LinearLayout.LayoutParams(dp(34),dp(34)))
        bar.addView(text("clareia.",20,ink,true).apply{setPadding(dp(7),0,0,0)},LinearLayout.LayoutParams(0,-2,1f))
        if(back==null&&showSettingsButton)bar.addView(button("⚙",false){showSettings()},LinearLayout.LayoutParams(dp(48),dp(48)))
        container.addView(bar)
        if(title.isNotBlank())container.addView(text(title,23,ink,true).apply{setPadding(0,dp(10),0,dp(10))})
    }
    private fun applySystemBarStyle(){
        window.statusBarColor=bg;window.navigationBarColor=bg
        window.isStatusBarContrastEnforced=false;window.isNavigationBarContrastEnforced=false
        if(Build.VERSION.SDK_INT>=30){
            val mask=android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if(isDark)0 else mask,mask)
        }else{
            val mask=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            val flags=window.decorView.systemUiVisibility
            window.decorView.systemUiVisibility=if(isDark)flags and mask.inv() else flags or mask
        }
    }
    private fun applySafeInsets(view:View){
        val basePadding=ContentPadding(0,0,0,0)
        view.setOnApplyWindowInsetsListener{v,insets->
            val bars=if(Build.VERSION.SDK_INT>=30){
                val safe=insets.getInsets(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                ContentPadding(safe.left,safe.top,safe.right,safe.bottom)
            }else{
                val cutout=insets.displayCutout
                ContentPadding(maxOf(insets.systemWindowInsetLeft,cutout?.safeInsetLeft?:0),maxOf(insets.systemWindowInsetTop,cutout?.safeInsetTop?:0),maxOf(insets.systemWindowInsetRight,cutout?.safeInsetRight?:0),maxOf(insets.systemWindowInsetBottom,cutout?.safeInsetBottom?:0))
            }
            val safe=AppInsetsPolicy.withSystemBars(basePadding,bars)
            v.setPadding(safe.left,safe.top,safe.right,safe.bottom)
            insets
        }
        view.requestApplyInsets()
    }
    private fun addHomeNavigation(){
        val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        row.addView(button("Histórico",false){showTransactions()},LinearLayout.LayoutParams(-2,dp(48)).apply{marginEnd=dp(6)})
        row.addView(button("Revisar ${db.pending().size}",false){showPending()},LinearLayout.LayoutParams(-2,dp(48)).apply{marginEnd=dp(6)})
        row.addView(button("Extrato",false){showStatement()},LinearLayout.LayoutParams(-2,dp(48)))
        container.addView(HorizontalScrollView(this).apply{isHorizontalScrollBarEnabled=false;addView(row)},LinearLayout.LayoutParams(-1,dp(48)))
    }
    private fun metricCard(title:String,value:String,mark:String,accent:Int):LinearLayout{
        val card=columnCard();card.addView(text(mark,18,accent,true));card.addView(text(title,12,muted).apply{setPadding(0,dp(8),0,dp(4))});card.addView(text(value,18,ink,true));return card
    }
    private fun sectionHeading(title:String,action:String?=null,onAction:(()->Unit)?=null){
        val row=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL;setPadding(0,dp(18),0,dp(8))}
        row.addView(text(title,17,ink,true),LinearLayout.LayoutParams(0,-2,1f))
        if(action!=null&&onAction!=null)row.addView(text(action,13,leaf,true).apply{minHeight=dp(48);gravity=Gravity.CENTER;setOnClickListener{onAction()}})
        container.addView(row)
    }
    private fun addTransactionRow(e:LedgerDb.Entry){
        val item=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(dp(12),dp(12),dp(12),dp(12));background=android.graphics.drawable.GradientDrawable().apply{setColor(surface);cornerRadius=dp(14).toFloat()}}
        val info=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        info.addView(text(e.description,14,ink,true));info.addView(text("${e.category} · ${SimpleDateFormat("dd MMM",Locale("pt","BR")).format(Date(e.timestamp))}",12,muted).apply{setPadding(0,dp(3),0,0)})
        item.setOnClickListener{showEntry(FinanceRules.Draft(e.cents,FinanceRules.Kind.valueOf(e.kind),e.description,e.source,e.category,e.timestamp),entryId=e.id)}
        item.addView(info,LinearLayout.LayoutParams(0,-2,1f));item.addView(text((if(e.kind=="INCOME")"+ " else "− ")+FinanceRules.formatBrl(e.cents),14,if(e.kind=="INCOME")leaf else warm,true));container.addView(item,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(7)})
    }
    private fun changeTheme()=setThemeMode(if(isDark)ClareiaTheme.LIGHT else ClareiaTheme.DARK)
    private fun setThemeMode(mode:ClareiaTheme){
        if(mode==themeMode)return
        prefs.edit().putString("theme_mode",mode.name.lowercase(Locale.ROOT)).apply()
        pendingThemeRecreation=true
        recreate()
    }
    private fun showHome(){
        base("")
        addHomeNavigation()
        container.addView(text("FINANÇAS PESSOAIS",13,muted).apply{setPadding(0,dp(14),0,dp(2))})
        container.addView(text("Seu mês em um olhar.",27,ink,true).apply{typeface=Typeface.create("serif",Typeface.NORMAL);setPadding(0,0,0,dp(12))})
        val period=monthPeriod()
        val monthBar=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(0,0,0,dp(12))}
        monthBar.addView(button("‹",false){selectedMonthOffset--;showHome()},LinearLayout.LayoutParams(dp(48),dp(48)))
        monthBar.addView(text("▦  ${period.label}",14,ink,true).apply{gravity=Gravity.CENTER;setPadding(dp(8),0,dp(8),0)},LinearLayout.LayoutParams(0,-2,1f))
        val nextMonth=button("›",false){if(selectedMonthOffset<0){selectedMonthOffset++;showHome()}}.apply{isEnabled=selectedMonthOffset<0;alpha=if(isEnabled)1f else 0.45f}
        monthBar.addView(nextMonth,LinearLayout.LayoutParams(dp(48),dp(48)))
        container.addView(monthBar)
        val(income,expense)=db.totals(period.start,period.endExclusive)
        val net=income-expense
        val hero=columnCard(heroGreen)
        hero.addView(text("RESULTADO REGISTRADO NO MÊS",11,if(isDark)white else ink,true))
        hero.addView(text(FinanceRules.formatBrl(net),32,if(isDark)white else ink,true).apply{setPadding(0,dp(7),0,dp(6))})
        hero.addView(text("Entradas menos saídas lançadas. Não é saldo bancário nem previsão.",12,if(isDark)white else ink))
        container.addView(hero)
        val metrics=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        metrics.addView(metricCard("Receitas do mês",FinanceRules.formatBrl(income),"↙",leaf),LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=dp(5);topMargin=dp(8)})
        metrics.addView(metricCard("Despesas do mês",FinanceRules.formatBrl(expense),"↗",warm),LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(5);topMargin=dp(8)})
        container.addView(metrics)
        val actions=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;setPadding(0,dp(12),0,0)}
        actions.addView(button("Novo lançamento",true){showEntry()},LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=dp(5)})
        actions.addView(button("Conversar",false){beginVoice()},LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(5)})
        container.addView(actions)
        val bills=db.bills()
        container.addView(button("Contas a pagar · ${bills.size}",false){showBills()},LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(9)})
        bills.firstOrNull()?.second?.let{d->container.addView(text("Próxima: ${d.description} · ${date(d.occurredAt)} · ${FinanceRules.formatBrl(d.amountCents)}",14,warm))}
        val pending=db.pending()
        sectionHeading("Para revisar",if(pending.isEmpty())null else "Ver fila  →"){showPending()}
        container.addView(columnCard().apply{addView(text(if(pending.isEmpty())"Tudo em dia" else "${pending.size} sugestão(ões) aguardando sua revisão",14,ink,true));addView(text(if(pending.isEmpty())"Avisos financeiros nunca entram no controle sem sua confirmação." else "Confira valor, tipo e descrição antes de salvar.",12,muted).apply{setPadding(0,dp(4),0,0)});setOnClickListener{showPending()}})
        sectionHeading("Despesas por categoria")
        val byCategory=db.expensesByCategory(period.start,period.endExclusive)
        if(byCategory.isEmpty())container.addView(columnCard().apply{addView(text("Sem despesas registradas neste mês.",13,muted))})
        else {
            val chart=columnCard()
            byCategory.take(5).forEach{(category,cents)->
                val line=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
                line.addView(text(category,13,ink),LinearLayout.LayoutParams(0,-2,1f));line.addView(text(FinanceRules.formatBrl(cents),13,ink,true));chart.addView(line)
                val bar=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progress=((cents.toDouble()/expense.coerceAtLeast(1).toDouble())*100).toInt().coerceIn(0,100);progressTintList=android.content.res.ColorStateList.valueOf(leaf);progressBackgroundTintList=android.content.res.ColorStateList.valueOf(border);minHeight=dp(7)}
                chart.addView(bar,LinearLayout.LayoutParams(-1,dp(7)).apply{topMargin=dp(5);bottomMargin=dp(10)})
            }
            container.addView(chart)
        }
        sectionHeading("Lançamentos recentes","Ver todos  →"){showTransactions()}
        val entries=db.entriesBetween(period.start,period.endExclusive).takeLast(5).reversed()
        if(entries.isEmpty())container.addView(columnCard().apply{addView(text("Seu controle começa aqui.",14,ink,true));addView(text("Adicione seu primeiro lançamento para acompanhar entradas e saídas.",12,muted).apply{setPadding(0,dp(4),0,0)})})
        else entries.forEach{addTransactionRow(it)}
        container.addView(text("Dados salvos somente neste aparelho",11,muted).apply{gravity=Gravity.CENTER;setPadding(0,dp(14),0,0)})
    }
    private fun showTransactions(){
        base("Lançamentos"){showHome()}
        val entries=db.allEntries()
        if(entries.isEmpty())container.addView(columnCard().apply{addView(text("Nenhum lançamento ainda.",14,muted))}) else entries.forEach{addTransactionRow(it)}
    }
    private fun showStatement(){
        base("Extrato"){showHome()}
        val period=monthPeriod()
        val nav=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(0,0,0,dp(10))}
        nav.addView(button("‹",false){selectedMonthOffset--;showStatement()},LinearLayout.LayoutParams(dp(48),dp(48)))
        nav.addView(text(period.label,15,ink,true).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(0,-2,1f))
        val nextPeriod=button("›",false){if(selectedMonthOffset<0){selectedMonthOffset++;showStatement()}}.apply{isEnabled=selectedMonthOffset<0;alpha=if(isEnabled)1f else 0.45f}
        nav.addView(nextPeriod,LinearLayout.LayoutParams(dp(48),dp(48)))
        container.addView(nav)
        val entries=db.entriesBetween(period.start,period.endExclusive)
        val records=entries.map{StatementRecord(it.cents,it.kind,it.category,it.description,it.timestamp)}
        val totals=StatementRules.summarize(records)
        container.addView(columnCard().apply{
            addView(text("Entradas",12,muted));addView(text(FinanceRules.formatBrl(totals.incomeCents),17,leaf,true).apply{setPadding(0,dp(2),0,dp(8))})
            addView(text("Saídas",12,muted));addView(text(FinanceRules.formatBrl(totals.expenseCents),17,warm,true).apply{setPadding(0,dp(2),0,dp(8))})
            addView(text("Resultado dos lançamentos",12,muted));addView(text(FinanceRules.formatBrl(totals.netCents),21,ink,true).apply{setPadding(0,dp(2),0,0)})
        })
        container.addView(text("Este extrato reúne apenas lançamentos salvos no Clareia. Não é um extrato oficial emitido pelo banco.",12,muted).apply{setPadding(0,dp(2),0,dp(10))})
        container.addView(button("Exportar extrato em PDF",true){requestStatementPdf(period)},LinearLayout.LayoutParams(-1,-2))
        sectionHeading("Movimentações · ${entries.size}")
        if(entries.isEmpty())container.addView(columnCard().apply{addView(text("Nenhum lançamento neste período.",14,muted))}) else entries.forEach{addTransactionRow(it)}
    }
    private fun requestStatementPdf(period:MonthPeriod){
        pendingPdfPeriod=period
        val stamp=SimpleDateFormat("yyyy-MM",Locale.ROOT).format(Date(period.start))
        val intent=Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/pdf").putExtra(Intent.EXTRA_TITLE,"clareia-extrato-$stamp.pdf")
        attempt{startActivityForResult(intent.putExtra(Intent.EXTRA_LOCAL_ONLY,true),REQ_PDF_EXPORT)}
    }
    private fun exportStatementPdf(uri:android.net.Uri,period:MonthPeriod){
        val entries=db.entriesBetween(period.start,period.endExclusive)
        val records=entries.map{StatementRecord(it.cents,it.kind,it.category,it.description,it.timestamp)}
        try{
            val output=contentResolver.openOutputStream(uri)?:throw IllegalStateException("Destino indisponível")
            output.use{LocalStatement.write(it,period.label,records)}
            Toast.makeText(this,"Extrato PDF salvo",Toast.LENGTH_SHORT).show()
        }catch(_:Exception){message("Não foi possível gerar ou salvar o extrato PDF.")}
        finally{pendingPdfPeriod=null}
    }

    private fun date(t:Long)=SimpleDateFormat("dd/MM/yyyy",Locale.forLanguageTag("pt-BR")).format(Date(t))
    private fun showEntry(d:FinanceRules.Draft?=null,pendingId:Long?=null,entryId:Long?=null,asBill:Boolean=false,settleId:Long?=null){
        val bill=asBill||d?.source=="due"
        val title=when{bill->"Conta a pagar";entryId!=null->"Editar lançamento";settleId!=null->"Confirmar pagamento";pendingId!=null->"Revisar sugestão";else->"Novo lançamento"}
        base(title){if(pendingId!=null)showPending() else showHome()}
        container.addView(text(if(bill)"Esta conta só entra nas despesas depois do pagamento." else "Confira valor, tipo e data antes de salvar.",14,muted))
        val amount=edit("Valor (ex.: 25,90)",d?.let{java.math.BigDecimal.valueOf(it.amountCents,2).toPlainString().replace('.',',')}?:"",InputType.TYPE_CLASS_TEXT)
        amount.keyListener=android.text.method.DigitsKeyListener.getInstance("0123456789,.")
        amount.setRawInputType(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)
        container.addView(label("Valor em reais"));container.addView(amount)
        val desc=edit("Descrição",d?.description?:"",InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        container.addView(label("Descrição"));container.addView(desc)
        val spinner=Spinner(this).apply{minimumHeight=dp(48);adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,Voice.categories);setSelection(Voice.categories.indexOf(d?.category).coerceAtLeast(0))}
        container.addView(label("Categoria"));container.addView(spinner)
        val cal=Calendar.getInstance();if(d!=null&&settleId==null)cal.timeInMillis=d.occurredAt
        var chosen=!bill
        val pick=button(if(bill)"Escolher vencimento" else date(cal.timeInMillis),false){}
        pick.setOnClickListener{
            android.app.DatePickerDialog(this,{_,y,mo,day->cal.set(y,mo,day);pick.text=date(cal.timeInMillis);chosen=true},cal.get(Calendar.YEAR),cal.get(Calendar.MONTH),cal.get(Calendar.DAY_OF_MONTH)).apply{
                if(!bill)datePicker.maxDate=System.currentTimeMillis();show()
            }
        }
        container.addView(label(if(bill)"Vencimento" else "Data"));container.addView(pick)
        val types=RadioGroup(this).apply{orientation=RadioGroup.HORIZONTAL}
        listOf("Saída","Entrada").forEachIndexed{i,name->types.addView(RadioButton(this).apply{id=100+i;text=name;minimumHeight=dp(48);setTextColor(ink)},RadioGroup.LayoutParams(0,-2,1f))}
        types.check(if(d?.kind==FinanceRules.Kind.INCOME)101 else 100)
        if(!bill && settleId==null)container.addView(types)
        val save=when{entryId!=null->"Salvar alterações";bill->"Guardar conta";settleId!=null->"Registrar pagamento";else->"Salvar lançamento"}
        container.addView(button(save,true){
            val cents=FinanceRules.parseBrazilianAmount(amount.text.toString())
            if(cents==null){amount.error="Informe um valor válido";return@button}
            if(desc.text.isBlank()||desc.length()>200){desc.error="Use de 1 a 200 caracteres";return@button}
            if(!chosen){message("Escolha a data de vencimento.");return@button}
            val kind=if(types.checkedRadioButtonId==101)FinanceRules.Kind.INCOME else FinanceRules.Kind.EXPENSE
            val draft=FinanceRules.Draft(cents,kind,desc.text.toString(),d?.source?:"manual",spinner.selectedItem.toString(),cal.timeInMillis)
            attempt{
                db.saveReviewed(draft,pendingId,entryId,bill,settleId)
                selectedMonthOffset=if(bill)0 else java.time.temporal.ChronoUnit.MONTHS.between(java.time.YearMonth.now(),java.time.YearMonth.from(cal.toInstant().atZone(java.time.ZoneId.systemDefault()))).toInt()
                if(pendingId!=null && db.pending().isNotEmpty())showPending() else if(bill)showBills() else showHome()
            }
        })
        if(entryId!=null)container.addView(button("Excluir lançamento",false){confirm("Excluir lançamento?",d!!.description,"Excluir"){db.remove(entryId);showHome()}})
    }
    private fun showBills(){
        base("Contas a pagar"){showHome()}
        container.addView(button("Nova conta",true){showEntry(asBill=true)})
        container.addView(text("Só marque como paga depois de fazer o pagamento. O Clareia não movimenta dinheiro.",14,muted))
        db.bills().forEach{(id,d)->container.addView(columnCard().apply{
            addView(text(d.description,18,ink,true));addView(text("${date(d.occurredAt)} · ${FinanceRules.formatBrl(d.amountCents)}",16,warm))
            addView(button("Marcar como paga",true){showEntry(d,settleId=id)})
            addView(button("Remover conta",false){confirm("Remover conta?",d.description,"Remover"){db.remove(id,true);showBills()}})
        })}
    }
    private fun showPending(){
        base("Revisar sugestões"){showHome()}
        container.addView(text("Só o que você confirmar entra no controle. Verifique se já lançou a compra.",14,muted))
        val list=db.pending();if(list.isEmpty())container.addView(text("Nenhuma sugestão para revisar.",16,ink))
        list.forEach{(id,d)->container.addView(columnCard().apply{
            val type=if(d.source=="due")"A pagar" else if(d.kind==FinanceRules.Kind.INCOME)"Entrada" else "Saída"
            addView(text("$type · ${FinanceRules.formatBrl(d.amountCents)}",18,ink,true))
            addView(text("${d.description} · ${date(d.occurredAt)}",15,muted))
            addView(button("Revisar e salvar",true){showEntry(d,id)})
            addView(button("Descartar",false){attempt{db.rejectPending(id);showPending()}})
        })}
    }
    @android.annotation.SuppressLint("SetTextI18n")
    private fun showSettings(){
        base("Configurações"){showHome()};settingsVisible=true
        sectionHeading("Aparência")
        val themeRow=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        themeRow.addView(button("Modo claro",themeMode==ClareiaTheme.LIGHT){setThemeMode(ClareiaTheme.LIGHT)},LinearLayout.LayoutParams(0,dp(48),1f).apply{marginEnd=dp(5)})
        themeRow.addView(button("Modo escuro",themeMode==ClareiaTheme.DARK){setThemeMode(ClareiaTheme.DARK)},LinearLayout.LayoutParams(0,dp(48),1f).apply{marginStart=dp(5)})
        container.addView(themeRow)
        container.addView(text("A preferência de aparência fica salva somente neste aparelho.",12,muted).apply{setPadding(0,dp(6),0,dp(14))})
        container.addView(text("Privacidade e segurança",18,ink,true))
        container.addView(text("O Clareia funciona sem conta; os lançamentos ficam somente neste aparelho.",13,muted).apply{setPadding(0,dp(5),0,dp(8))})
        container.addView(Switch(this).apply{text="Exigir biometria ou PIN ao abrir";isChecked=prefs.getBoolean("biometric_enabled",false);setOnCheckedChangeListener{_,checked->val km=getSystemService(KEYGUARD_SERVICE) as KeyguardManager;if(checked&&!km.isDeviceSecure){isChecked=false;startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))}else prefs.edit().putBoolean("biometric_enabled",checked).apply()}})
        val allowed=getSystemService(android.app.NotificationManager::class.java).isNotificationListenerAccessGranted(android.content.ComponentName(this,PaymentNotificationListener::class.java))
        val enabled=prefs.getBoolean("notification_capture_enabled",false)
        container.addView(text(if(allowed&&enabled)"Leitura ativa. Confira as sugestões no painel." else "Leitura de notificações pausada.",14,muted))
        if(enabled)container.addView(button("Desativar leitura",false){prefs.edit().putBoolean("notification_capture_enabled",false).apply();showSettings()})
        container.addView(button(if(allowed&&enabled)"Gerenciar acesso no Android" else "Configurar alertas de compras e Pix",true){
            confirm("Acesso às notificações","O Android dá acesso amplo às notificações. O Clareia só analisa localmente avisos de apps selecionados: ${PaymentNotificationListener.banks.values.joinToString()}. Guarda sugestões com data, valor, tipo e banco. Confira cada uma. Você pode pausar aqui ou revogar o acesso no Android.","Continuar"){
                prefs.edit().putBoolean("notification_capture_enabled",true).apply()
                if(!allowed||enabled)startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) else showSettings()
            }
        })
        container.addView(text("PDF e JSON são arquivos legíveis. Escolha uma pasta privada no telefone. Ao desinstalar ou limpar o app, o banco local é perdido. Não há restauração automática.",14,muted))
        container.addView(button("Extrato e exportação em PDF",false){showStatement()})
        container.addView(button("Exportar lançamentos (JSON)",false){attempt{exportData()}})
        container.addView(button("Apagar dados financeiros",false){confirm("Apagar dados financeiros?","Apaga permanentemente lançamentos, contas e sugestões e pausa a captura. Arquivos exportados não são apagados.","Apagar"){prefs.edit().putBoolean("notification_capture_enabled",false).apply();db.clearAll();pendingExport="";showHome()}})
    }
    private fun message(s:String){dialog=AlertDialog.Builder(this).setMessage(s).setPositiveButton("Entendi",null).show()}
    private fun exportData(){
        val array=org.json.JSONArray()
        db.allEntries().forEach{e->array.put(org.json.JSONObject().put("id",e.id).put("amountCents",e.cents).put("kind",e.kind).put("category",e.category).put("description",e.description).put("timestamp",e.timestamp).put("source",e.source))}
        pendingExport=array.toString()
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_LOCAL_ONLY,true).putExtra(Intent.EXTRA_TITLE,"clareia-exportacao.json"),REQ_EXPORT)
    }
    private var voiceStatus:TextView?=null
    private fun beginVoice(){
        base("Conversar"){showHome()}
        container.addView(text("Dite ou escreva. Exemplo: gastei 35 no mercado e recebi 100 de freela. Para uma conta em aberto, diga: devo 90 de luz.",16,ink))
        val box=edit("Conte o que aconteceu…","",InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE).apply{minLines=3;filters=arrayOf(android.text.InputFilter.LengthFilter(1200))}
        transcript=box;container.addView(box)
        val status=text("",14,muted);voiceStatus=status;container.addView(status)
        if(Build.VERSION.SDK_INT>=31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){
            container.addView(button("Ditar no aparelho",false){requestVoice()})
        }else status.text="Ditado local indisponível. Digite seu relato abaixo ou use o teclado."
        container.addView(button("Separar lançamentos",true){
            val list=Voice.local(box.text.toString())
            if(list.isEmpty()){status.text="Use um verbo e um valor em números por item. Exemplo: paguei 28,90 no almoço e recebi 150 de freela.";return@button}
            attempt{db.queueAll(list);showPending()}
        })
        container.addView(text("Para relatos livres, experimente o Gemini Nano se já estiver disponível no aparelho. Ele pode errar. Confira data e valor de cada sugestão.",14,muted))
        val nano=button("Usar Gemini Nano local",false){}
        nano.setOnClickListener{
            val input=box.text.toString().trim();if(input.isBlank()){box.error="Dite ou escreva primeiro";return@setOnClickListener}
            stopListening();status.text="Consultando o modelo local…";nano.isEnabled=false
            analysis=scope.launch{
                try{
                    val rows=Voice.nano(input)
                    if(unlocked && transcript===box && box.text.toString().trim()==input)attempt{db.queueAll(rows);showPending()}
                }catch(e:CancellationException){status.text="Análise interrompida. Use Separar lançamentos."}
                catch(_:Exception){status.text="Gemini Nano indisponível ou resposta incompleta. Use Separar lançamentos ou ajuste o texto."}
                finally{nano.isEnabled=true}
            }
        };container.addView(nano)
    }
    private fun stopListening(){speech?.destroy();speech=null}
    private fun requestVoice(){
        val box=transcript ?: return
        if(Build.VERSION.SDK_INT<31)return
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),REQ_MIC);return}
        stopListening()
        try{
            val recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(this);speech=recognizer
            recognizer.setRecognitionListener(object:RecognitionListener{
                override fun onReadyForSpeech(params:Bundle?){voiceStatus?.text="Ouvindo…"}
                override fun onBeginningOfSpeech(){};override fun onEndOfSpeech(){};override fun onRmsChanged(rmsdB:Float){}
                override fun onBufferReceived(buffer:ByteArray?){};override fun onEvent(eventType:Int,params:Bundle?){};override fun onPartialResults(partialResults:Bundle?){}
                override fun onError(error:Int){if(speech===recognizer){stopListening();voiceStatus?.text="Não consegui ouvir. Confira o pacote de voz pt-BR offline ou digite."}}
                override fun onResults(results:Bundle?){
                    if(speech!==recognizer)return
                    val phrase=results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    stopListening();box.append((if(box.length()>0)" " else "")+phrase);voiceStatus?.text="Confira o texto antes de separar."
                }
            });voiceStatus?.text="Preparando microfone…"
            recognizer.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"pt-BR").putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true))
        }catch(_:Exception){stopListening();voiceStatus?.text="Ditado indisponível. Você pode digitar."}
    }
    @Deprecated("Android document/voice picker callback")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        super.onActivityResult(requestCode,resultCode,data)
        if(resultCode!=RESULT_OK){pendingExport="";pendingPdfPeriod=null;return}
        when(requestCode){
            REQ_EXPORT->{if(pendingExport.isEmpty()){message("Gere a exportação novamente.");return};try{val output=contentResolver.openOutputStream(data?.data?:return)?:throw IllegalStateException("Destino indisponível");output.bufferedWriter().use{it.write(pendingExport)};Toast.makeText(this,"Exportação concluída",Toast.LENGTH_SHORT).show()}catch(_:Exception){message("Não foi possível exportar")}finally{pendingExport=""}}
            REQ_PDF_EXPORT->{val uri=data?.data?:return;val period=pendingPdfPeriod?:run{message("O período do extrato não está mais disponível. Abra o extrato novamente.");return};exportStatementPdf(uri,period)}
        }
    }

    override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){super.onRequestPermissionsResult(requestCode,permissions,grantResults);if(requestCode==REQ_MIC){if(grantResults.firstOrNull()==PackageManager.PERMISSION_GRANTED)requestVoice() else voiceStatus?.text="Microfone sem permissão. Digite seu relato."}}
    private fun edit(h:String,v:String,t:Int)=EditText(this).apply{hint=h;setText(v);inputType=t;minHeight=dp(48);setTextColor(ink);setPadding(dp(14),dp(10),dp(14),dp(10));backgroundTintList=android.content.res.ColorStateList.valueOf(leaf)}
    private fun label(s:String)=text(s,14,muted,true).apply{setPadding(0,dp(10),0,dp(3))}
    private fun text(s:String,n:Int,c:Int,b:Boolean=false)=TextView(this).apply{text=s;textSize=n.toFloat();setTextColor(c);if(b)typeface=Typeface.DEFAULT_BOLD}
    private fun columnCard(color:Int=surface)=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(15),dp(15),dp(15),dp(15));background=android.graphics.drawable.GradientDrawable().apply{setColor(color);cornerRadius=dp(18).toFloat();setStroke(dp(1),border)};layoutParams=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(9)}}
    private fun button(s:String,p:Boolean,action:()->Unit)=Button(this).apply{text=s;contentDescription=when(s){"‹"->"Voltar ou mês anterior";"›"->"Próximo mês";"⚙"->"Configurações";else->s};setPadding(dp(7),dp(7),dp(7),dp(7));textSize=13f;isAllCaps=false;gravity=Gravity.CENTER;setTextColor(if(p)buttonText else leaf);background=android.graphics.drawable.GradientDrawable().apply{setColor(if(p)leaf else surfaceHigh);cornerRadius=dp(14).toFloat();if(!p)setStroke(dp(1),border)};setOnClickListener{action()};minHeight=dp(48);minimumHeight=dp(48)}
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    companion object{const val REQ_MIC=30;const val REQ_EXPORT=32;const val REQ_PDF_EXPORT=33}
}