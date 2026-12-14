package org.tycoon2.nativegame

import android.app.Activity
import android.app.Dialog
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Color
import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.WindowManager
import android.view.View
import android.widget.*
import android.text.InputType

class MainActivity : Activity() {
    private val edition by lazy { Edition.valueOf(BuildConfig.FLAVOR) }
    private val prefs by lazy { getSharedPreferences("tycoon_native", MODE_PRIVATE) }
    private var game: Game? = null
    private val clock = GameClock()
    private var foreground = false
    private var clockBlocked = false
    private val pendingNews = mutableListOf<News>()
    private var inOffice = false
    private var modal = false
    private val handler = Handler(Looper.getMainLooper())
    private val timer = object: Runnable { override fun run() {
        safe {
            if(clock.sample(SystemClock.elapsedRealtime(),foreground && inOffice && !clockBlocked)) advance()
            if(inOffice) refreshDate()
            if(inOffice && !modal && pendingNews.isNotEmpty()) {
                val items=pendingNews.toList();pendingNews.clear()
                if(edition==Edition.automotive)automotiveEvent(items) else form("Важное событие",true){b->items.forEach{label(b,it.text)}}
            }
        }
        if(foreground)handler.postDelayed(this,250)
    } }
    private fun immersive(w:android.view.Window){
        if(edition!=Edition.automotive)return
        if(android.os.Build.VERSION.SDK_INT>=30){
            w.insetsController?.let{c->c.systemBarsBehavior=android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE;c.hide(android.view.WindowInsets.Type.systemBars())}
        }else{
            @Suppress("DEPRECATION")
            w.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
    }
    override fun onWindowFocusChanged(hasFocus:Boolean){super.onWindowFocusChanged(hasFocus);if(hasFocus)immersive(window)}
    override fun onCreate(state: Bundle?) { super.onCreate(state); applyScreenSetting();menu();window.decorView.post{immersive(window)} }
    override fun onResume() { super.onResume();foreground=true;clock.rebase(SystemClock.elapsedRealtime());handler.removeCallbacks(timer);handler.postDelayed(timer,250) }
    override fun onPause() { foreground=false;handler.removeCallbacks(timer);clock.rebase(SystemClock.elapsedRealtime());safe { captureActiveDraft?.invoke();save() };super.onPause() }
    private fun save() { game?.let { check(prefs.edit().putString("world",it.encode()).putLong("clock_elapsed",clock.elapsed).commit()) { "Не удалось сохранить игру" } } }
    private fun exportSave(){save();require(prefs.contains("world")){"Нет сохранения"};startActivityForResult(android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT).apply{addCategory(android.content.Intent.CATEGORY_OPENABLE);type="application/octet-stream";putExtra(android.content.Intent.EXTRA_TITLE,"Automotive-Empire.tysave")},2901)}
    private fun importSave(){startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply{addCategory(android.content.Intent.CATEGORY_OPENABLE);type="*/*"},2902)}
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:android.content.Intent?){super.onActivityResult(requestCode,resultCode,data);if(resultCode!=RESULT_OK||requestCode !in listOf(2901,2902))return;val uri=data?.data?:return;safe{
        if(requestCode==2901){val text=SaveTransfer.encode(edition,prefs.getString("world",null)!!,prefs.getLong("clock_elapsed",0),prefs.getBoolean("keep_screen",false));contentResolver.openOutputStream(uri,"wt")!!.use{it.write(text.toByteArray(Charsets.UTF_8))};Toast.makeText(this,"Сохранение экспортировано",Toast.LENGTH_SHORT).show()}
        else{val bytes=contentResolver.openInputStream(uri)!!.use{input->val out=java.io.ByteArrayOutputStream();val buffer=ByteArray(8192);while(true){val n=input.read(buffer);if(n<0)break;require(out.size()+n<=SaveTransfer.MAX_BYTES){"Файл слишком большой"};out.write(buffer,0,n)};out.toByteArray()};val restored=SaveTransfer.decode(edition,bytes.toString(Charsets.UTF_8));AlertDialog.Builder(this).setTitle("Заменить сохранение?").setMessage("Компания: "+restored.game.owner+". Текущее сохранение будет заменено.").setNegativeButton("Отмена",null).setPositiveButton("Импортировать"){_,_->safe{check(prefs.edit().putString("world",restored.game.encode()).putLong("clock_elapsed",restored.elapsed).putBoolean("keep_screen",restored.keepScreen).commit());game=null;close();applyScreenSetting();menu()}}.show()}
    }}
    private fun applyScreenSetting(){if(prefs.getBoolean("keep_screen",false))window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)}
    private fun safe(block:()->Unit) { try { block() } catch(e:Exception) { Toast.makeText(this,e.message ?: "Ошибка операции",Toast.LENGTH_LONG).show() } }
    private fun click(id:Int, action:()->Unit) { findViewById<View>(id).setOnClickListener { safe(action) } }
    private fun menu() { inOffice=false;pendingNews.clear();clock.rebase(SystemClock.elapsedRealtime());if(edition==Edition.automotive)automotiveMenu() else setContentView(R.layout.menu)
        click(R.id.new_game) { if(edition==Edition.automotive)countryStart() else form("Новая игра (заменит сохранение)") { box -> val n=input(box,"Название компании"); button(box,"Создать") { val next=Game(edition,n.text.toString().trim(),if(edition==Edition.automotive)1980 else 2000);game=next;clock.restore(0);pendingNews.clear();save();close();office() } } }
        findViewById<Button>(R.id.continue_game).isEnabled=prefs.contains("world")
        click(R.id.continue_game) { game=Game.decode(edition,prefs.getString("world",null)!!);clock.restore(prefs.getLong("clock_elapsed",0).coerceIn(0,clock.monthMillis-1));office() }
        click(R.id.settings) { if(edition==Edition.automotive)automotiveSettings(false) else form("Настройки") { box -> box.addView(CheckBox(this).apply { text="Не выключать экран";isChecked=prefs.getBoolean("keep_screen",false);setOnCheckedChangeListener{_,value->prefs.edit().putBoolean("keep_screen",value).apply();applyScreenSetting()} }) } }
    }
    private fun designText(text:String="",id:Int=View.NO_ID,muted:Boolean=false,bold:Boolean=false,multiline:Boolean=false):TextView=TextView(this).apply{
        this.id=id;this.text=text;setTextColor(getColor(if(muted)R.color.game_muted else R.color.game_ink));gravity=android.view.Gravity.CENTER_VERTICAL;includeFontPadding=false
        if(bold)setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL));maxLines=if(multiline)Int.MAX_VALUE else 1;ellipsize=if(multiline)null else android.text.TextUtils.TruncateAt.END
    }
    private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
    private fun compactGameScreen()=resources.configuration.screenHeightDp in 1..520
    private fun panelBackground(fill:Int,stroke:Int=Color.rgb(197,209,213),radius:Int=6)=android.graphics.drawable.GradientDrawable().apply{setColor(fill);setStroke(dp(1).coerceAtLeast(1),stroke);cornerRadius=dp(radius).toFloat()}
    private fun flatButton(title:String,id:Int=View.NO_ID,primary:Boolean=false):Button=Button(this).apply{
        this.id=id;text=title;isAllCaps=false;includeFontPadding=false;setPadding(0,0,0,0);minWidth=0;minHeight=0;minimumWidth=0;minimumHeight=0;elevation=0f;stateListAnimator=null;backgroundTintList=null;setTextColor(getColor(if(primary)android.R.color.white else R.color.game_ink));setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));maxLines=1
        val shape=panelBackground(getColor(if(primary)R.color.game_blue else android.R.color.white),if(primary)getColor(R.color.game_blue)else Color.rgb(179,195,201),5)
        background=android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22344750),shape,null)
    }
    private fun automotiveMenu(){val stage=DesignStage(this);stage.setBackgroundColor(getColor(R.color.game_bg));setContentView(stage)
        stage.put(ImageView(this).apply{setImageResource(R.drawable.approved_office);scaleType=ImageView.ScaleType.FIT_CENTER;contentDescription="Офис компании"},20,135,850,493)
        stage.put(designText("AUTOMOTIVE",bold=true).apply{setTypeface(android.graphics.Typeface.DEFAULT_BOLD)},922,180,486,64,54)
        stage.put(designText("EMPIRE",bold=true).apply{setTypeface(android.graphics.Typeface.DEFAULT_BOLD)},922,244,486,64,54)
        stage.put(flatButton("Новая игра",R.id.new_game,true),936,350,360,58,22)
        stage.put(flatButton("Продолжить",R.id.continue_game),936,426,360,58,22)
        stage.put(flatButton("Настройки",R.id.settings),936,502,360,58,22)
    }
    private fun automotiveOffice(){val stage=DesignStage(this);stage.setBackgroundColor(getColor(R.color.game_bg));setContentView(stage)
        stage.put(designText("Бюджет",muted=true),32,24,200,23,16)
        stage.put(designText(id=R.id.budget,bold=true),32,50,150,34,27)
        stage.put(designText("Всего продано",muted=true),185,24,240,23,16)
        stage.put(designText(id=R.id.office_status,bold=true),185,50,240,34,27)
        stage.put(designText(id=R.id.date,bold=true).apply{gravity=android.view.Gravity.END or android.view.Gravity.CENTER_VERTICAL},1030,22,294,56,23)
        stage.put(flatButton("Ⅱ",R.id.menu).apply{contentDescription="Пауза"},1344,22,64,56,30)
        stage.put(designText(id=R.id.headline,muted=true).apply{gravity=android.view.Gravity.CENTER},350,82,740,42,21)
        stage.put(designText("Продажи",muted=true),32,232,244,30,20)
        stage.put(designText(id=R.id.sales,bold=true),32,264,300,42,30)
        stage.put(designText(id=R.id.sales_delta,muted=true),32,308,300,28,16)
        stage.put(SalesGraph(this,null).apply{id=R.id.sales_graph},32,336,244,100)
        focusButton=flatButton("Состояние компании",primary=true).apply{maxLines=2;setOnClickListener{safe{val g=game!!;if(g.extendedCatalog)openFocus(CompanyPulse.current(g).first())else operatingReview()}};contentDescription="Текущее состояние компании и следующее действие"};stage.put(focusButton!!,32,461,296,62,18)
        developmentOffice=designText("",bold=true,multiline=true).apply{gravity=android.view.Gravity.CENTER_VERTICAL;setPadding(8,4,8,4);setBackgroundColor(getColor(R.color.game_surface));isClickable=true;isFocusable=true;setOnClickListener{safe{automotiveProjects()}}};stage.put(developmentOffice!!,32,536,296,124,18)
        
        stage.put(ImageView(this).apply{id=R.id.office_art;setImageResource(R.drawable.approved_office);scaleType=ImageView.ScaleType.FIT_CENTER;contentDescription="Офис компании"},363,112,950,551)
        stage.put(LinearLayout(this).apply{id=R.id.navigation;orientation=LinearLayout.HORIZONTAL;gravity=android.view.Gravity.CENTER},88,694,1260,90)
    }
    private fun countryStart(companyName:String="",country:Country=Country.US){form("Новая игра"){b->
        val row=split(b);val left=column(row,1f);val right=column(row,1f)
        heading(left,"Создайте свою компанию");val name=input(left,"Название компании",companyName)
        valueRow(left,"Страна основания",country.nameAt(0));button(left,"Выбрать страну"){countryPicker(name.text.toString(),country)}
        heading(right,"1980");label(right,"Небольшая компания · доллар США (игровой расчёт)");valueRow(right,"Начальный бюджет",money(150000L));valueRow(right,"Мастерская","10 машин / мес.");valueRow(right,"Первый автосалон","10 машин / мес.");illustration(right,0)
        divider(b);label(b,"Январь 1980 · создайте первую модель. Базовые детали мастерская изготовит сама; отдельные закупки необязательны.");if(prefs.contains("world"))label(b,"Создание компании заменит существующее сохранение.")
        button(b,"Создать компанию"){val next=Game(edition,name.text.toString().trim(),1980,true,country,true,true,true,true);next.enableIndependentSuppliers();next.enableAutonomousIndustry();next.setBasicManufacturing(true);next.enableInternationalMarkets();next.enableCompetitivePricing();next.setAutomaticDealerSupply(true);prefs.edit().putBoolean("guided_company",true).apply();game=next;clock.restore(0);pendingNews.clear();save();close();office();starterWorkshop()}
    }}
    private fun countryPicker(companyName:String,initial:Country){form("Выбор страны"){b->
        val row=split(b);val left=column(row,1f);val center=column(row,2.2f);val detail=column(row,1.5f)
        var selected=initial;val countries=Country.playable(0);val groups=listOf("Весь мир")+countries.map{it.continent}.distinct();var region=0
        val search=input(center,"Поиск страны");val list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};center.addView(list);val tabs=mutableListOf<TextView>()
        fun show(){detail.removeAllViews();heading(detail,selected.nameAt(0));label(detail,selected.continent);valueRow(detail,"Ориентир цены",money(selected.reference(0).toLong()));valueRow(detail,"Индекс размера рынка",selected.scale.toString());label(detail,"Условия условные; не историческая статистика.")}
        fun draw(){tabs.forEachIndexed{i,v->v.setBackgroundColor(if(i==region)Color.rgb(217,232,226) else Color.TRANSPARENT)};list.removeAllViews();val query=search.text.toString().trim();val matches=countries.filter{(region==0||it.continent==groups[region])&&it.nameAt(0).contains(query,true)};if(matches.isEmpty())label(list,"Нет подходящих стран");for(c in matches)tab(list,c.nameAt(0),c==selected){selected=c;draw();show()}}
        groups.forEachIndexed{i,title->tabs+=tab(left,title,i==0){region=i;draw()}}
        search.addTextChangedListener(object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){draw()};override fun afterTextChanged(s:android.text.Editable?){}})
        draw();show();divider(b);val actions=split(b);button(actions,"Назад"){countryStart(companyName,initial)};button(actions,"Выбрать страну"){countryStart(companyName,selected)}
    }}
    private var dialog: Dialog?=null
    private fun close() { captureActiveDraft=null;dialog?.dismiss() }
    private fun form(title:String, pause:Boolean=false, freezeClock:Boolean=false, back:(()->Unit)?=null, pinFooter:Boolean=false, pinHeader:Boolean=false, fixedBody:Boolean=false, fill:(LinearLayout)->Unit) { close();val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(dp(if(compactGameScreen())6 else 14),dp(6),dp(if(compactGameScreen())6 else 14),dp(6));if(edition==Edition.automotive)background=panelBackground(getColor(R.color.game_surface)) };fill(box);val footer=if(pinFooter&&edition==Edition.automotive&&box.childCount>0)box.getChildAt(box.childCount-1).also{box.removeView(it)}else null;val header=if(pinHeader&&edition==Edition.automotive&&box.childCount>0)box.getChildAt(0).also{box.removeView(it)}else null;val content:View=if(fixedBody&&edition==Edition.automotive)box else ScrollView(this).apply{addView(box)};val d=if(edition==Edition.automotive && (!pause || title=="Настройки")){Dialog(this,R.style.GameTheme).apply{val root=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(if(compactGameScreen())6 else 16),dp(4),dp(if(compactGameScreen())6 else 16),dp(6));setBackgroundColor(getColor(R.color.game_bg))};val top=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.HORIZONTAL;gravity=android.view.Gravity.CENTER_VERTICAL};top.addView(designText("‹  ${if(inOffice)"Офис" else "Назад"}",bold=true).apply{textSize=16f;setTextColor(getColor(R.color.game_blue));setPadding(4,8,16,8);minimumHeight=dp(44);isClickable=true;isFocusable=true;setOnClickListener{if(pause&&title=="Настройки")automotivePause()else if(back!=null)back()else close()}},if(compactGameScreen())LinearLayout.LayoutParams(-2,-2)else LinearLayout.LayoutParams(0,-2,1f));if(compactGameScreen())top.addView(designText(title,bold=true,multiline=true).apply{textSize=21f;maxLines=2;setPadding(dp(8),0,dp(8),0)},LinearLayout.LayoutParams(0,-2,1f));top.addView(designText((if(inOffice)game else null)?.let{"${it.date}  •  ${money((it.cash).toLong())}"}?:"Январь 1980",bold=true).apply{textSize=if(compactGameScreen())13f else 16f;maxLines=2},LinearLayout.LayoutParams(-2,-2));root.addView(top);if(!compactGameScreen())root.addView(designText(title,bold=true).apply{textSize=29f;setPadding(dp(4),dp(4),dp(4),dp(10));setTextColor(getColor(R.color.game_ink))},LinearLayout.LayoutParams(-1,-2));header?.let{root.addView(it,LinearLayout.LayoutParams(-1,-2))};root.addView(content,LinearLayout.LayoutParams(-1,0,1f));footer?.let{root.addView(it,LinearLayout.LayoutParams(-1,-2))};setContentView(root)}}else AlertDialog.Builder(this).setTitle(title).setView(content).setNegativeButton("Закрыть",null).create();dialog=d;modal=true;clockBlocked=pause||freezeClock;clock.rebase(SystemClock.elapsedRealtime());d.setOnDismissListener { if(dialog===d){captureActiveDraft=null;dialog=null;modal=false;clockBlocked=false;clock.rebase(SystemClock.elapsedRealtime())} };if(edition==Edition.automotive&&pause&&title=="Настройки")d.setOnCancelListener{automotivePause()}else if(back!=null)d.setOnCancelListener{back()};d.show();if(edition==Edition.automotive&&(!pause||title=="Настройки"))d.window?.let{it.setLayout(-1,-1);it.decorView.post{immersive(it)}} }
    private fun label(box:LinearLayout,text:String) { box.addView(TextView(this).apply { this.text=text;textSize=16f;if(edition==Edition.automotive)setTextColor(getColor(R.color.game_ink));setPadding(4,8,4,8) }) }
    private fun input(box:LinearLayout,hint:String,value:String="",number:Boolean=false,persistentLabel:Boolean=false):EditText {
        val caption=if(persistentLabel&&edition==Edition.automotive)designText(hint,muted=true,multiline=true).apply{setTextSize(15f);setPadding(4,8,4,0);box.addView(this)}else null
        return EditText(this).apply { id=View.generateViewId();this.hint=hint;setText(value);isSingleLine=true;if(number)inputType=InputType.TYPE_CLASS_NUMBER;box.addView(this);caption?.labelFor=id }
    }
    private fun button(box:LinearLayout,title:String,primary:Boolean=true,action:()->Unit) { val v=if(edition==Edition.automotive)flatButton(title,primary=primary).apply{minimumHeight=dp(if(compactGameScreen())44 else 46);setPadding(dp(if(compactGameScreen())6 else 12),dp(5),dp(if(compactGameScreen())6 else 12),dp(5));setTextSize(if(compactGameScreen())14f else 16f);maxLines=2;ellipsize=null}else Button(this).apply{text=title};v.setOnClickListener{safe(action)};box.addView(v,(if(box.orientation==LinearLayout.HORIZONTAL)LinearLayout.LayoutParams(0,-2,1f) else LinearLayout.LayoutParams(-1,-2)).apply{if(edition==Edition.automotive)setMargins(3,3,3,3)}) }
    private fun office() { inOffice=true;clock.rebase(SystemClock.elapsedRealtime());if(edition==Edition.automotive)automotiveOffice() else setContentView(R.layout.office);click(R.id.menu){pauseMenu()}
        click(R.id.headline){news()};click(R.id.office_art){company()};if(edition==Edition.automotive)click(R.id.sales_graph){operatingReview()}
        val nav=findViewById<LinearLayout>(R.id.navigation);val auto=edition==Edition.automotive
        if(auto)navButton(nav,"Компания",R.drawable.approved_nav_company){company()};navButton(nav,"Проекты",if(auto)R.drawable.approved_nav_products else R.drawable.nav_products){products()};navButton(nav,"Исследования",if(auto)R.drawable.approved_nav_research else R.drawable.nav_research){research()};navButton(nav,"Заводы",if(auto)R.drawable.approved_nav_factory else R.drawable.nav_factory){factory()};marketButton=navButton(nav,"Рынок",if(auto)R.drawable.approved_nav_market else R.drawable.nav_market){market()};navButton(nav,"Новости",if(auto)R.drawable.approved_nav_news else R.drawable.nav_news){news()};refresh()
    }
    private fun guidedMode(g:Game)=g.extendedCatalog && prefs.getBoolean("guided_company",g.basicManufacturing)
    private fun simpleCompanyMenus(g:Game)=guidedMode(g)&&GrowthGuide.advise(g).simpleMenus
    private fun developmentGuide(){form("Развитие компании"){b->val g=game!!;val advice=GrowthGuide.advise(g);heading(b,advice.stage.title);label(b,advice.explanation)
        valueRow(b,"Продажи за всё время",g.projects.sumOf{it.sold}.toString());valueRow(b,"Мощность сборки","${g.capacity} / мес.")
        button(b,advice.action.title){when(advice.action){GrowthAction.DESIGN->if(g.licensedStart&&g.basicManufacturing&&g.projects.isEmpty())starterWorkshop()else automotiveDesigner();GrowthAction.PROJECTS->automotiveProjects();GrowthAction.PRODUCTION->automotiveProduction();GrowthAction.RESEARCH->automotiveResearch();GrowthAction.EXPAND->facilityEditor();GrowthAction.COMPONENTS->componentCatalog();GrowthAction.WORLD->worldMarket();GrowthAction.LOGISTICS->logisticsEditor()}}
        label(b,"Это рекомендации, не обязательные задания. Все инструменты доступны сразу. "+if(g.regionalLogistics)"Раздельные склады включены." else "Склады общие, сложную логистику можно включить позже.")
        button(b,"Все возможности компании"){advancedCompany()}
    }}
    private fun advancedCompany(){form("Все возможности компании"){b->val g=game!!
        button(b,"Проекты и конструктор"){automotiveProjects()};button(b,"Исследования"){automotiveResearch()};button(b,"Кузова",primary=false){bodyCatalog()};button(b,"Компоненты и линии"){componentCatalog()};button(b,"Предприятия и строительство"){facilityNetwork()};button(b,"Планы выпуска"){automotiveProduction(true)};button(b,"Закупки, сделки и договоры"){automotiveMarket()};if(g.home!=Country.LOCAL)button(b,"Мировой рынок",primary=false){worldMarket()};if(g.extendedCatalog)button(b,"Склады и перевозки",primary=false){logisticsEditor()}
        button(b,if(guidedMode(g))"Всегда показывать расширенные меню" else "Вернуть плавное раскрытие меню"){prefs.edit().putBoolean("guided_company",!guidedMode(g)).apply();refresh();advancedCompany()}
        button(b,"Рекомендации по развитию"){developmentGuide()}
    }}
    private fun guidedMarket(){form("Рынок"){b->val g=game!!;heading(b,"${g.territoryName(g.home)} · продажи автомобилей");valueRow(b,"Спрос / мес.",g.demandAt().toString());valueRow(b,"Ориентир цены",money(g.referencePrice.toLong()));valueRow(b,"Дилерская мощность","${g.dealerCapacity} / мес.");for(p in g.projects.filter{it.stage==3}){valueRow(b,p.name,"${g.retailLast(p.name)} розница · ${p.stock+g.showroom(p.name)} в центральном запасе");button(b,"Настроить продажи · ${p.name}"){productionEdit(p.name)};if(g.extendedCatalog){button(b,"Рынки и реклама · ${p.name}"){modelWorkspace(p.name,2)};button(b,"Развитие · ${p.name}"){modelWorkspace(p.name,3)}}}
        if(g.projects.none{it.stage==3})label(b,"После выпуска первой машины продажи начнутся автоматически в пределах спроса и наличия автомобилей.")
        button(b,"Обзор рынка и конкурентов"){marketOverview()};button(b,"Предложения, закупки и договоры (${g.inbox().size})"){automotiveMarket()};button(b,"Развитие компании"){developmentGuide()}
    }}
    private var focusButton:Button?=null
    private var developmentOffice:TextView?=null
    private var marketButton:Button?=null
    private fun openFocus(signal:CompanySignal){val g=game!!;when(signal.focus){
        CompanyFocus.DESIGN->if(g.licensedStart&&g.basicManufacturing&&g.projects.isEmpty())starterWorkshop()else automotiveDesigner()
        CompanyFocus.PROJECTS->automotiveProjects()
        CompanyFocus.SALES,CompanyFocus.PRODUCTION,CompanyFocus.STOCK->if(signal.model!=null)productionEdit(signal.model,true)else automotiveProduction()
        CompanyFocus.FINANCE->automotiveCompany(1)
        CompanyFocus.STAFF,CompanyFocus.EXPAND->facilityNetwork()
        CompanyFocus.MARKET->marketOverview()
    }}
    private fun operationalSignals(b:LinearLayout,g:Game,limit:Int=3){
        if(!g.extendedCatalog)return
        heading(b,"Что требует внимания")
        for(s in CompanyPulse.current(g).take(limit)){label(b,(s.model?.let{"$it · "}?: "")+s.detail);button(b,s.focus.title){openFocus(s)}}
        label(b,"Рекомендации по текущим данным, не обязательные задания.")
    }
    private fun navButton(box:LinearLayout,title:String,icon:Int,action:()->Unit):Button=Button(this).apply{text=title;setCompoundDrawablesWithIntrinsicBounds(0,icon,0,0);compoundDrawablePadding=2;setOnClickListener{safe(action)}
        if(edition==Edition.automotive){contentDescription="Раздел офиса: "+title;background=android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22344750),null,android.graphics.drawable.ColorDrawable(Color.WHITE));backgroundTintList=null;elevation=0f;stateListAnimator=null;setTextColor(getColor(R.color.game_ink));compoundDrawableTintList=android.content.res.ColorStateList.valueOf(getColor(R.color.game_ink));setPadding(0,0,0,0);minWidth=0;minimumWidth=0;minHeight=0;minimumHeight=0;maxLines=1;gravity=android.view.Gravity.CENTER;setTextSize(12f)}
        box.addView(this,LinearLayout.LayoutParams(0,if(edition==Edition.automotive)-1 else -2,1f).apply{setMargins(3,0,3,0)})}
    /** Shared two-column layout for the remaining approved information screens. */
    private fun section(body:LinearLayout,names:List<String>,initial:Int=0,fixed:Boolean=false,render:(Int,LinearLayout)->Unit){
        val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        body.addView(row,if(fixed)LinearLayout.LayoutParams(-1,0,1f)else LinearLayout.LayoutParams(-1,-2))
        val left:LinearLayout;val right:LinearLayout;var detailScroll:ScrollView?=null
        if(fixed){
            fun pane(weight:Float,description:String):Pair<ScrollView,LinearLayout>{
                val isNav=description=="Навигация разделов"
                val inner=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(if(isNav)6 else 14),dp(8),dp(if(isNav)6 else 14),dp(8))}
                val scroll=ScrollView(this).apply{isFillViewport=true;contentDescription=description;background=panelBackground(if(isNav)Color.rgb(233,239,239)else Color.WHITE);addView(inner,android.widget.FrameLayout.LayoutParams(-1,-2))}
                row.addView(scroll,LinearLayout.LayoutParams(0,-1,weight));return scroll to inner
            }
            left=pane(1.2f,"Навигация разделов").second
            row.addView(View(this),LinearLayout.LayoutParams(dp(10),-1))
            val detail=pane(4f,"Содержимое раздела");detailScroll=detail.first;right=detail.second
        }else{left=column(row,1f);right=column(row,4f)}
        val tabs=mutableListOf<TextView>()
        fun select(index:Int){
            tabs.forEachIndexed{i,v->styleSectionTab(v,i==index)}
            right.removeAllViews();render(index,right);detailScroll?.let{it.scrollTo(0,0);it.post{it.scrollTo(0,0)}}
        }
        names.forEachIndexed{i,title->tabs+=tab(left,title,i==initial){select(i)}};select(initial)
    }
    private fun heading(b:LinearLayout,title:String){b.addView(designText(title,bold=true).apply{setTextSize(23f);maxLines=2;setPadding(dp(4),dp(7),dp(4),dp(7))},LinearLayout.LayoutParams(-1,-2))}
    private fun valueRow(b:LinearLayout,key:String,value:String){val line=split(b);for((i,t) in listOf(key,value).withIndex())line.addView(designText(t,muted=i==0,bold=i==1).apply{setTextSize(16f);maxLines=3;setPadding(dp(4),dp(5),dp(4),dp(5));if(i==1)gravity=android.view.Gravity.END or android.view.Gravity.CENTER_VERTICAL},LinearLayout.LayoutParams(0,-2,1f));divider(b)}
    private fun metricTile(parent:LinearLayout,title:String,value:String,detail:String?=null){
        val cell=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=panelBackground(Color.WHITE);setPadding(dp(if(compactGameScreen())6 else 12),dp(5),dp(if(compactGameScreen())6 else 12),dp(5))}
        parent.addView(cell,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(3),dp(2),dp(3),dp(2))})
        cell.addView(designText(title,muted=true,multiline=true).apply{textSize=14f})
        cell.addView(designText(value,bold=true,multiline=true).apply{textSize=if(compactGameScreen())20f else 25f;setPadding(0,dp(3),0,dp(3))})
        if(detail!=null)cell.addView(designText(detail,muted=true,multiline=true).apply{textSize=14f})
    }
    private fun measureBar(parent:LinearLayout,title:String,value:Long,total:Long,display:String,color:Int=getColor(R.color.game_blue)){
        valueRow(parent,title,display)
        if(total<=0)return
        val ratio=(value.toDouble()/total).coerceIn(0.0,1.0)
        val track=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;background=panelBackground(Color.rgb(226,233,235),Color.rgb(226,233,235),3);clipToOutline=true;contentDescription=title+": "+display}
        parent.addView(track,LinearLayout.LayoutParams(-1,dp(9)).apply{setMargins(dp(4),0,dp(4),dp(6))})
        if(ratio>0.0)track.addView(View(this).apply{setBackgroundColor(color)},LinearLayout.LayoutParams(0,-1,ratio.toFloat()))
        if(ratio<1.0)track.addView(View(this),LinearLayout.LayoutParams(0,-1,(1.0-ratio).toFloat()))
    }
    private fun money(v:Long)= "$"+String.format(java.util.Locale.US,"%,d",v).replace(',',' ')
    private fun eventDate(month:Int):String= "%02d.%d".format(month%12+1,game!!.startYear+month/12)
    private fun operatingReview(){form("Итоги месяца",freezeClock=true){b->val g=game!!;heading(b,g.owner);val r=g.operationsHistory.lastOrNull();if(r==null)label(b,"Данные появятся после следующего игрового месяца.")else{label(b,eventDate(r.month));valueRow(b,"Поступления",money(r.received));valueRow(b,"Расходы",money(r.spent));valueRow(b,"Движение денег",money(r.net));valueRow(b,"Выпуск / план","${r.made} / ${r.planned}");valueRow(b,"Продажи (розница и опт)",r.sold.toString());valueRow(b,"Запас готовых машин",r.stock.toString());valueRow(b,"Сборка / сбыт (мощность)","${r.assemblyCapacity} / ${r.dealerCapacity}");label(b,"Движение денег за расчётный месяц, не бухгалтерская прибыль. Ручные сделки и инвестиции между месяцами не входят.")}
        operationalSignals(b,g)
        for(p in g.projects.filter{it.stage==3}){divider(b);heading(b,p.name);valueRow(b,"Выпуск / продажи","${g.modelProduced(p.name)?:0} / ${p.lastSold}");valueRow(b,"Готовый запас",g.finishedStock(p.name).toString());valueRow(b,"Следующий план",g.operatingPlan(p.name).toString());button(b,"Настроить выпуск и цену"){productionEdit(p.name,true)};if(g.extendedCatalog)button(b,"Открыть модель",primary=false){modelWorkspace(p.name)}}
        if(g.projects.none{it.stage==3})button(b,"Проекты"){automotiveProjects()};button(b,"Расширение производства и сбыта"){facilityEditor()};button(b,"Рынок"){marketOverview()};button(b,"Финансы компании"){automotiveCompany(1)}
    }}
    private fun automotiveCompany(initial:Int=0){form("Компания",fixedBody=true){b->val g=game!!;section(b,listOf("Обзор","Финансы","История"),initial,fixed=true){index,right->
        heading(right,g.owner);label(right,"${g.territoryName(g.home)} · основана в ${g.startYear} году")
        when(index){0->{val metrics=split(right);for((title,value) in listOf("Бюджет" to money(g.cash),"Продажи / мес." to g.projects.sumOf{it.lastSold}.toString(),"Всего продано" to g.projects.sumOf{it.sold}.toString())){val cell=column(metrics,1f);label(cell,title);heading(cell,value)};divider(right);valueRow(right,"В разработке",g.projects.count{it.stage<3}.toString());valueRow(right,"Выпущенные модели",g.projects.count{it.stage==3}.toString());valueRow(right,"Сборочная мощность","${g.capacity} / мес.");if(g.historical)valueRow(right,"Дилерская сеть","${g.dealerCapacity} / мес.");if(g.extendedCatalog){valueRow(right,"Этап развития",GrowthGuide.advise(g).stage.title);operationalSignals(right,g,2);button(right,"Итоги месяца"){operatingReview()};button(right,"Развитие компании"){developmentGuide()};button(right,"Все возможности"){advancedCompany()}};button(right,"Проекты"){products()};button(right,"Предприятия",primary=false){factory()}}
        1->{valueRow(right,"Доступные средства",money(g.cash));label(right,"Фактические денежные потоки за расчётные месяцы. Не чистая прибыль; ручные операции между месяцами не включены.");for(r in g.operationsHistory.asReversed()){heading(right,eventDate(r.month));valueRow(right,"Поступления / расходы",money(r.received)+" / "+money(r.spent));valueRow(right,"Изменение денег",money(r.net));valueRow(right,"Остаток после месяца",money(r.closing))};if(g.operationsHistory.isEmpty())label(right,"Данные появятся после следующего месяца.")}
        else->{valueRow(right,"Начало кампании","Январь ${g.startYear}");for(p in g.projects) valueRow(right,p.name,listOf("Прототипирование","Готов к анонсу","Анонсирован","Выпущен")[p.stage]);button(right,"История технологий"){technologyHistory()}}};label(right,"Данные на момент выбора раздела.")
    }}}
    private fun automotiveMarket(){form("Рынок",fixedBody=true){b->val g=game!!;section(b,listOf("Предложения (${g.inbox().size})","Поставщики","Покупатели","Договоры","Мировой рынок"),fixed=true){index,right->
        when(index){0->{heading(right,"Входящие предложения");val items=g.inbox();if(items.isEmpty())label(right,"Нет новых предложений");for((id,c) in items){val o=c.offer;heading(right,c.proposer);label(right,"${if(o.buyer==g.owner)"Поставка" else "Покупка"} · ${o.product}");label(right,"${o.quantity} шт. × ${money(o.price.toLong())} / мес. · ${c.periods} мес.");val actions=split(right);button(actions,"Отклонить"){g.answerIncoming(id,false);save();refresh();automotiveMarket()};button(actions,"Принять"){g.answerIncoming(id,true);save();refresh();automotiveMarket()};divider(right)};label(right,"Договор вступает в силу только после согласия.")}
        1->{heading(right,"Комплектующие");for((id,price,stock) in g.catalog())valueRow(right,g.catalogLabel(id),"${money(price.toLong())} · доступно $stock · у вас ${g.inventory(id)}");button(right,"Закупить комплектующие"){buyParts()};button(right,"Предложить поставку"){tradeForm(true,false)}}
        2->{heading(right,"Оптовые покупатели");label(right,Game.RIVAL);button(right,"Продать продукцию"){tradeForm(false,true)};button(right,"Предложить контракт"){tradeForm(false,false)}}
        3->{heading(right,"Договоры и разовые сделки");if(g.contracts().isEmpty()&&g.offers().isEmpty())label(right,"Нет договоров и сделок");for((_,c) in g.contracts()){valueRow(right,c.offer.product,"${c.state} · ${c.delivered}/${c.periods} поставок");label(right,"${c.offer.seller} → ${c.offer.buyer} · пропуски ${c.sellerMisses}/${c.buyerMisses}")};for((_,o) in g.offers())valueRow(right,o.product,"${o.quantity} шт. · ${o.state}")}
        else->{heading(right,"Рыночные данные");button(right,"Обзор рынка"){marketOverview()};if(g.historical&&g.home!=Country.LOCAL)button(right,"Мировой рынок",primary=false){worldMarket()};button(right,"Модели конкурента"){rivalCatalog()}}}
    }}}
    private fun automotiveNews(initial:Int=0){form("Новости",fixedBody=true){b->val g=game!!
        val title=if(g.year<1995)"Отраслевая пресса"else "АвтоNet · отраслевые публикации"
        heading(b,title)
        button(b,"Поиск публикаций"){publicationSearch()}
        section(b,listOf("Все события","Важные события","Обзоры моделей","История технологий","Конкурент"),initial,fixed=true){index,right->
            when(index){
                2->{heading(right,"Оценки покупателей");label(right,"Архив оценок симуляции после розничных продаж. Не опросы владельцев и не испытания долговечности.");button(right,"Открыть архив обзоров"){reviewArchive()};val latest=g.publicReviews().take(3);if(latest.isEmpty())label(right,"Обзоры появятся после розничных продаж.");for(review in latest){valueRow(right,review.company+" · "+review.model,eventDate(review.assessment.month));valueRow(right,"Экономные / энтузиасты","${review.assessment.value} / ${review.assessment.enthusiast}");divider(right)}}
                3->{heading(right,"История технологий");button(right,"Открыть реестр"){technologyHistory()}}
                4->{heading(right,"Модели конкурента");button(right,"Открыть каталог"){rivalCatalog()}}
                else->{val items=g.news.asReversed().filter{index==0||it.important}.take(100);if(items.isEmpty())label(right,"Нет событий");for(n in items){label(right,eventDate(n.month));label(right,n.text);divider(right)};label(right,"Последние 100 событий выбранного раздела.")}
            }
        }
    }}
    private fun publicationSearch(query:String="",initial:Int=0,page:Int=0){form("Поиск публикаций",freezeClock=true,fixedBody=true,pinFooter=true){b->
        val g=game!!;val bar=split(b);val field=input(bar,"Компания или модель",query).apply{layoutParams=LinearLayout.LayoutParams(0,-2,3f);contentDescription="Запрос публикаций"}
        var selected=initial
        button(bar,"Найти"){publicationSearch(field.text.toString(),selected,0)}
        button(bar,"Сбросить",primary=false){publicationSearch("",selected,0)}
        section(b,listOf("Все публикации","Первые продажи","Обзоры"),initial,fixed=true){index,right->
            selected=index
            val kind=when(index){1->PublicationKind.COMMERCIAL;2->PublicationKind.REVIEW;else->null}
            val items=g.publicPublications(query,kind);val maxPage=((items.size-1).coerceAtLeast(0))/12;val current=if(index==initial)page.coerceIn(0,maxPage)else 0
            valueRow(right,"Найдено публикаций",items.size.toString());label(right,"Страница ${current+1} из ${maxPage+1}")
            if(items.isEmpty())label(right,"Ничего не найдено.")
            for(p in items.drop(current*12).take(12)){
                heading(right,p.model);label(right,p.company+" · "+eventDate(p.month)+" · "+p.kind.title)
                p.review?.let{q->valueRow(right,"Цена на дату оценки",money(q.price.toLong()));valueRow(right,"Экономные / энтузиасты","${q.value}/100 · ${q.enthusiast}/100")}
                if(p.own)button(right,"Открыть модель",primary=false){modelWorkspace(p.model,3)}
                divider(right)
            }
            if(items.size>12){val pages=split(right);if(current>0)button(pages,"Предыдущая страница",primary=false){publicationSearch(query,index,current-1)};if(current<maxPage)button(pages,"Следующая страница",primary=false){publicationSearch(query,index,current+1)}}
        }
        button(b,"К новостям",primary=false){automotiveNews()}
    }}
    private fun reviewArchive(model:String?=null,initial:Int=0){form("Архив обзоров",freezeClock=true,fixedBody=true,pinFooter=true){b->
        val g=game!!;heading(b,model?:"Автомобильные обзоры");label(b,"Исторические оценки на дату публикации. Цена и ориентир рынка сохранены на ту дату.")
        section(b,if(model==null)listOf("Все модели","Мои автомобили","Конкуренты")else listOf("Моя модель"),initial,fixed=true){index,right->
            val own=if(model!=null)true else when(index){1->true;2->false;else->null}
            val reviews=g.publicReviews(own,model)
            if(reviews.isEmpty())label(right,"Нет обзоров для выбранного раздела.")
            for(entry in reviews.take(100)){
                val q=entry.assessment;val article=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=panelBackground(Color.WHITE);setPadding(dp(12),dp(8),dp(12),dp(8))};right.addView(article,LinearLayout.LayoutParams(-1,-2));heading(article,entry.model);label(article,entry.company+" · "+eventDate(q.month))
                valueRow(article,"Цена на дату оценки",money(q.price.toLong()))
                valueRow(article,"Ориентир рынка на дату оценки",money(q.reference.toLong()))
                measureBar(article,"Экономные покупатели",q.value.toLong(),100L,"${q.value}/100")
                measureBar(article,"Энтузиасты",q.enthusiast.toLong(),100L,"${q.enthusiast}/100")
                valueRow(article,"Расчётное качество / ориентир","${q.quality} / ${q.benchmark}")
                if(entry.own)button(article,"Открыть модель",primary=false){modelWorkspace(entry.model,3)}
                divider(right)
            }
            if(reviews.size>100)label(right,"Показаны 100 последних обзоров из ${reviews.size}.")
        }
        button(b,if(model==null)"К новостям"else "К модели"){if(model==null)automotiveNews(2)else modelWorkspace(model,2)}
    }}
    private fun automotiveHistory(){form("История технологий",fixedBody=true){b->val g=game!!;section(b,listOf("Все записи","Исследования","Продажи"),fixed=true){index,right->
        val items=g.milestones.asReversed().filter{(it.stage=="commercial"||it.company==g.owner)&&(index==0||index==1&&it.stage=="research"||index==2&&it.stage=="commercial")};if(items.isEmpty())label(right,"Нет подтверждённых записей");for(m in items)valueRow(right,"${eventDate(m.month)} · ${m.scope}","${m.company} · ${if(m.stage=="research")"Исследование" else if(m.stage=="commercial")"Продажа" else m.stage}");label(right,"Продажа не доказывает мировое технологическое первенство.");if(!g.verifiedHistory)label(right,"История старого сохранения неполная.")
    }}}
    private fun automotiveSettings(fromPause:Boolean){form("Настройки",fromPause){b->section(b,listOf("Общие","Экран")){index,right->
        if(index==0){valueRow(right,"Язык","Русский");label(right,"Скорость игрового времени не регулируется.");button(right,"Экспорт сохранения"){exportSave()};if(!fromPause)button(right,"Импорт сохранения"){importSave()}}else{heading(right,"Экран");right.addView(CheckBox(this).apply{text="Не выключать экран";isChecked=prefs.getBoolean("keep_screen",false);setOnCheckedChangeListener{_,value->prefs.edit().putBoolean("keep_screen",value).apply();applyScreenSetting()}})};button(right,"Готово"){if(fromPause)automotivePause()else close()}
    }}}
    private fun automotiveEvent(items:List<News>){close();val d=Dialog(this,R.style.GameTheme);val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16);setBackgroundColor(getColor(R.color.game_surface))};heading(root,"Важные события");divider(root);val content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};for(n in items){label(content,eventDate(n.month));label(content,n.text);divider(content)};root.addView(ScrollView(this).apply{addView(content)},LinearLayout.LayoutParams(-1,0,1f));val actions=split(root);button(actions,"Закрыть"){close()};button(actions,"Открыть рынок"){market()};d.setContentView(root);dialog=d;modal=true;clockBlocked=true;clock.rebase(SystemClock.elapsedRealtime());d.setOnDismissListener{if(dialog===d){captureActiveDraft=null;dialog=null;modal=false;clockBlocked=false;clock.rebase(SystemClock.elapsedRealtime())}};d.show();d.window?.setLayout((resources.displayMetrics.widthPixels*.55f).toInt(),(resources.displayMetrics.heightPixels*.65f).toInt());d.window?.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);d.window?.setDimAmount(.32f)
    }
    private fun company(){if(edition==Edition.automotive){automotiveCompany();return};form("Компания"){b->val g=game!!;label(b,g.owner);if(g.historical)label(b,"Страна основания: ${g.territoryName(g.home)}");label(b,"Бюджет: ${money((g.cash).toLong())}");label(b,"В разработке: ${g.projects.count{it.stage<3}}; выпущено: ${g.projects.count{it.stage==3}}");label(b,"Продажи за месяц: ${g.projects.sumOf{it.lastSold}} шт.");button(b,"Проекты"){products()}}}
    private fun pauseMenu(){if(edition==Edition.automotive){automotivePause();return};form("Пауза",true){b->button(b,"Продолжить"){close()};button(b,"Сохранить"){save();Toast.makeText(this,"Игра сохранена",Toast.LENGTH_SHORT).show()};button(b,"Главное меню"){save();close();menu()}}}
    private fun automotivePause(){close();val d=Dialog(this,R.style.GameTheme);val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16);background=android.graphics.drawable.GradientDrawable().apply{setColor(getColor(R.color.game_surface));cornerRadius=6*resources.displayMetrics.density}}
        label(root,"Пауза");divider(root);label(root,"Игровое время остановлено")
        fun action(title:String,primary:Boolean=false,run:()->Unit){val v=flatButton(title,primary=primary).apply{minimumHeight=(44*resources.displayMetrics.density).toInt();setTextSize(16f);setOnClickListener{safe(run)}};root.addView(v,LinearLayout.LayoutParams(-1,-2).apply{setMargins(8,6,8,6)})}
        action("Продолжить",true){close()};action("Сохранить игру"){save();Toast.makeText(this,"Игра сохранена",Toast.LENGTH_SHORT).show()};action("Настройки"){automotiveSettings(true)};action("Главное меню"){save();close();menu()}
        d.setContentView(root);dialog=d;modal=true;clockBlocked=true;clock.rebase(SystemClock.elapsedRealtime());d.setOnDismissListener{if(dialog===d){captureActiveDraft=null;dialog=null;modal=false;clockBlocked=false;clock.rebase(SystemClock.elapsedRealtime())}};d.show();d.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));d.window?.setLayout((resources.displayMetrics.widthPixels*.49f).toInt(),-2);d.window?.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);d.window?.setDimAmount(.32f)
    }
    private fun refreshDate(){val g=game?:return;findViewById<TextView>(R.id.date).text=if(edition==Edition.automotive)"${clock.day(g.month,g.startYear)} ${listOf("января","февраля","марта","апреля","мая","июня","июля","августа","сентября","октября","ноября","декабря")[g.month%12]} ${g.year}" else "%02d.%s".format(clock.day(g.month,g.startYear),g.date)}
    private fun refresh() { val g=game!!;if(!inOffice)return;if(edition==Edition.automotive){
        findViewById<TextView>(R.id.budget).text="$"+g.cash.toString().reversed().chunked(3).joinToString(" ").reversed()
        findViewById<TextView>(R.id.office_status).text=g.projects.sumOf{it.sold}.toString()
        refreshDate();findViewById<TextView>(R.id.headline).text=g.news.lastOrNull()?.text?:"Нет новых событий"
        val history=g.salesHistory;val current=history.lastOrNull()?:0;val previous=history.getOrNull(history.size-2)
        findViewById<TextView>(R.id.sales).text="$current шт./мес."
        findViewById<TextView>(R.id.sales_delta).text=when{previous==null->"Недостаточно данных";previous==0->if(current==0)"Без изменений" else "+$current шт. к прошлому месяцу";else->"%+.0f%% к прошлому месяцу".format((current-previous)*100.0/previous)}
        findViewById<SalesGraph>(R.id.sales_graph).update(history,g.month);val developing=g.projects.filter{it.stage<3};developmentOffice?.apply{visibility=if(developing.isEmpty())View.GONE else View.VISIBLE;text=developing.firstOrNull()?.let{p->val percent=if(p.stage==0)((2-(p.due-g.month)).coerceIn(0,2)*50)else 100;p.name+"\n"+(if(p.stage==0)"Разработка · $percent%" else "Готов к выпуску · 100%")+(if(developing.size>1)"\nЕщё проектов: "+(developing.size-1) else "")}?: "";contentDescription="Разработка проектов: "+text};focusButton?.text=if(g.extendedCatalog)CompanyPulse.current(g).first().focus.title else "Итоги месяца";marketButton?.text=if(g.inbox().isEmpty())"Рынок" else "Рынок (${g.inbox().size})";return
        };findViewById<TextView>(R.id.budget).text="${g.owner}: ${money((g.cash).toLong())}";refreshDate();findViewById<TextView>(R.id.headline).text="Новости  •  "+(g.news.lastOrNull()?.text?:"Нет новых событий");findViewById<TextView>(R.id.sales).text="За месяц: ${g.projects.sumOf{it.lastSold}} шт.\n\n"+g.projects.filter{it.stage==3}.joinToString("\n\n") { "${it.name}\n${it.lastSold} шт.  |  склад ${it.stock}"+(if(g.historical)" · салон ${g.showroom(it.name)}" else "") };findViewById<TextView>(R.id.office_status).text="Проекты: ${g.projects.count{it.stage<3}}   •   Модели: ${g.projects.count{it.stage==3}}";findViewById<SalesGraph>(R.id.sales_graph).update(g.salesHistory);marketButton?.text=if(g.inbox().isEmpty())"Рынок" else "Рынок (${g.inbox().size})" }
    private fun advance() { val important=game!!.advance().filter{it.important};save();refresh();pendingNews.addAll(important) }
    private fun change(action:()->Unit) { action();save();refresh();close() }
    private fun research() { if(edition==Edition.automotive && game!!.historical){automotiveResearch();return};form("Исследования"){b->val g=game!!;label(b,if(g.researched)"Интеграция освоена" else if(g.researchDue>=0)"Осталось ${g.researchDue-g.month} мес." else "Интеграция: 500 USD, 2 месяца");if(g.researchDue<0)button(b,"Исследовать"){change{g.research()}}} }
    private fun products() { if(edition==Edition.automotive && game!!.historical){automotiveProjects();return};form("Продукты"){b->val g=game!!;if(g.historical){button(b,"Собственные кузова"){bodyCatalog()};button(b,"Компоненты и линии"){componentCatalog()}};for(k in edition.kinds)button(b,"Создать: $k"){designer(k)};for(p in g.projects){label(b,p.name+": "+listOf("Прототип","Готов","Анонсирован","Выпущен")[p.stage]);g.vehicleEstimate(p.name)?.let{label(b,"${it.segment(p.price,g.referencePrice)} · ${it.power} л.с. · ${it.mass} кг")};if(p.stage in 1..2)button(b,if(p.stage==1)"Анонс" else "Выпустить"){change{g.progress(p.name)}}}} }
    private fun designer(kind:String) { if(edition==Edition.automotive && game!!.historical && kind=="Автомобиль"){automotiveDesigner();return};form(kind){b->val g=game!!;val n=input(b,"Название модели");val price=input(b,"Цена (USD)",g.referencePrice.toString(),true);val plan=input(b,"План","10",true);if(g.historical){label(b,"Права на кузов: "+g.ownedBodies.joinToString{g.partLabel("Кузов",it)}.ifEmpty{"Нет"});for(i in g.availableModels("Кузов"))if(i !in g.ownedBodies)button(b,"Купить право: ${g.partLabel("Кузов",i)} · ${money(g.bodyRightCost(i))}"){g.buyBody(i);save();refresh();designer(kind)}};val choices=g.roles(kind).mapIndexed { i,r->label(b,r);Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,g.availableModels(r).map{m->val part=g.parts(kind,List(g.roles(kind).size){if(it==i)m else 0})[i];"${part.model} — ${money(part.cost.toLong())}"});b.addView(this) } };if(g.historical)label(b,"Новые позиции поставщиков появляются постепенно. Исследования будут расширять собственные возможности компании.");label(b,"Сборка: ${money((g.assemblyCost).toLong())} на единицу; прототип: ${money((g.prototypeCost).toLong())}, 2 месяца");val own=g.bodyProjects.filter{it.due<=g.month};val body=if(g.historical && own.isNotEmpty())choose(b,listOf("Стандартный кузов")+own.map{it.name})else null;val ownParts=g.roles(kind).map{r->g.componentChoices(r)};val partChoices=ownParts.mapIndexed{i,items->if(items.isEmpty())null else {label(b,g.roles(kind)[i]+" — источник");choose(b,listOf("Поставщик")+items.map{it.name+" / "+g.partLabel(it.role,it.model)})}};val selectedParts:()->Map<String,String> = {partChoices.mapIndexedNotNull{i,c->c?.selectedItemPosition?.takeIf{it>0}?.let{g.roles(kind)[i] to ownParts[i][it-1].name}}.toMap()};val selectedBody:()->String?={body?.selectedItemPosition?.takeIf{it>0}?.let{own[it-1].name}};val tyres=if(g.historical){label(b,"Шины");choose(b,listOf("Узкие","Средние","Широкие"))}else null;val suspension=if(g.historical){label(b,"Подвеска");choose(b,listOf("Комфортная","Сбалансированная","Спортивная"))}else null;val gearing=if(g.historical){label(b,"Передаточные числа");choose(b,listOf("Короткие","Средние","Длинные")).apply{setSelection(1)}}else null;val gear:()->RunningGear?={tyres?.let{RunningGear(it.selectedItemPosition,suspension!!.selectedItemPosition,gearing!!.selectedItemPosition)}};val result=TextView(this);b.addView(result);button(b,"Рассчитать автомобиль"){val m=choices.map{it.selectedItemPosition};val cost=g.designCost(kind,m,selectedBody(),selectedParts(),gear());val e=gear()?.let{g.estimateVehicle(m,selectedBody(),it)};result.text="Себестоимость: $cost USD"+(e?.let{"\n${it.segment(price.text.toString().toInt(),g.referencePrice)} · ${it.power} л.с. · ${it.mass} кг\nСцепление ${it.grip}/100 · комфорт ${it.ride}/100 · торможение ${it.braking}/100\nРасход (оценка): ${it.consumption/10.0} л/100 км"}?:"")};button(b,"Разрабатывать"){change{g.create(n.text.toString(),kind,choices.map{it.selectedItemPosition},price.text.toString().toInt(),plan.text.toString().toInt(),selectedBody(),selectedParts(),gear())}}} }
    private fun column(parent:LinearLayout,weight:Float):LinearLayout=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(8,6,8,6);parent.addView(this,LinearLayout.LayoutParams(0,-2,weight))}
    private fun split(parent:LinearLayout):LinearLayout=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;parent.addView(this,LinearLayout.LayoutParams(-1,-2))}
    private fun divider(parent:LinearLayout){parent.addView(View(this).apply{setBackgroundColor(Color.rgb(218,226,228))},LinearLayout.LayoutParams(-1,1).apply{setMargins(0,dp(5),0,dp(5))})}
    private fun styleSectionTab(v:TextView,active:Boolean){
        v.isSelected=active;v.setTextColor(getColor(if(active)android.R.color.white else R.color.game_ink))
        v.background=if(active)panelBackground(getColor(R.color.game_blue),getColor(R.color.game_blue),4)else null
    }
    private fun tab(parent:LinearLayout,title:String,active:Boolean=false,action:()->Unit):TextView=designText(title,bold=true).apply{setTextSize(16f);maxLines=2;setPadding(dp(12),dp(10),dp(8),dp(10));minimumHeight=dp(46);styleSectionTab(this,active);isClickable=true;isFocusable=true;setOnClickListener{safe(action)};parent.addView(this,LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,dp(2),0,dp(2))})}
    private fun bodyPicture(model:Int):Int=if(model==1)R.drawable.approved_hatch else R.drawable.approved_sedan
    private fun illustration(parent:LinearLayout,model:Int):ImageView=ImageView(this).apply{scaleType=ImageView.ScaleType.FIT_CENTER;setImageResource(bodyPicture(model));contentDescription="Каталожная иллюстрация кузова";parent.addView(this,LinearLayout.LayoutParams(-1,(175*resources.displayMetrics.density).toInt()))}
    /** Existing approved catalogue art is only a reference; changed configurations retain their real schematic. */
    private fun projectArt(parent:LinearLayout,g:Game,p:Product,height:Int){
        val body=g.bodyFor(p.name);val gear=g.gearFor(p.name)?:RunningGear()
        if(body==null&&p.models.first()<2&&gear==RunningGear()){
            illustration(parent,p.models.first()).layoutParams.height=dp(height)
            parent.addView(designText("Каталожный вид",muted=true).apply{textSize=13f;gravity=android.view.Gravity.CENTER},LinearLayout.LayoutParams(-1,-2))
        }else parent.addView(BodyPreview(this).apply{update(body?.shape?:VehicleVisual.stock(p.models[0],p.models[1]),gear)},LinearLayout.LayoutParams(-1,dp(height)))
    }
    private fun starterWorkshop(){currentVehicleDraft(game!!)?.let{automotiveDesigner(draft=it);return};form("Лицензия на автомобиль",freezeClock=true){b->
        val g=game!!;val row=split(b);val left=column(row,1.1f);val right=column(row,1.4f)
        heading(left,"Выберите основу");label(left,"Право приобретается один раз. После покупки вы самостоятельно создаёте автомобили на этой основе.")
        val ids=if(g.projects.isEmpty())g.starterBlueprints.filter{it in g.availableModels("Кузов")}else g.availableModels("Кузов");val body=choose(left,ids.map{g.partLabel("Кузов",it)+(if(it in g.ownedBodies)" · приобретена" else "")})
        val preview=BodyPreview(this);left.addView(preview,LinearLayout.LayoutParams(-1,(230*resources.displayMetrics.density).toInt()));bodyViews(left,preview)
        heading(right,"Право использования");val info=designText("",multiline=true);right.addView(info);valueRow(right,"Разработка модели",money(g.prototypeCost.toLong())+" / 2 мес.")
        label(right,"Базовая лицензия включает изготовление стандартных узлов. Покупные и собственные компоненты можно комбинировать. Исследования не обязательны для первой машины.")
        val action=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};right.addView(action)
        fun update(){val id=ids[body.selectedItemPosition.coerceIn(0,ids.lastIndex)];val m=DesignerGuide.defaults(g,id);val licence=DesignerGuide.licence(g,id);preview.update(VehicleVisual.stock(id,m[1]),RunningGear());info.text=if(licence.owned)"Лицензия приобретена. Повторный платёж: $0." else "Однократная стоимость: "+money(licence.price)+"\nОстаток после покупки: "+money(g.cash-licence.price);action.removeAllViews()
            button(action,if(licence.owned)"Открыть конструктор" else "Купить и открыть конструктор"){if(!licence.owned){g.buyBody(id);save();refresh()};automotiveDesigner(id)}
        }
        body.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{override fun onItemSelected(p:AdapterView<*>?,v:View?,position:Int,id:Long){update()};override fun onNothingSelected(p:AdapterView<*>?){} };update()
        button(right,"К компании"){close()}
    }}
    private fun technologyTree(b:LinearLayout,g:Game,initialRole:String="Двигатель",initialTechnique:EngineTechnique?=null){
        heading(b,"Инженерные технологии")
        label(b,"Сначала базовое семейство, затем конкретные инженерные решения. Выберите узел, чтобы увидеть условия и стоимость.")
        val switch=split(b);val content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};b.addView(content)
        var role=initialRole;var selected=initialTechnique
        fun state(n:TechniqueNode)=when(n.state){
            TechniqueState.MASTERED->"Освоено"
            TechniqueState.IN_PROGRESS->"В работе · "+n.remaining+" мес."
            TechniqueState.NEED_ERA->"Доступно с "+(g.startYear+n.earliestMonth/12)+" г."
            TechniqueState.NEED_BASE->"Требуется базовое семейство"
            TechniqueState.NEED_TECHNIQUE->"Требуется "+(n.prerequisite?.title?:"")
            TechniqueState.AVAILABLE->money(n.technique.cost)+" · "+n.technique.months+" мес."
        }
        fun draw(){
            content.removeAllViews()
            val nodes=TechniqueTree.nodes(g,role);val base=EngineeringRoadmap.research(g,role,0)
            heading(content,role);label(content,"Базовое семейство: "+familyResearchText(g,base));val mastered=nodes.count{it.state==TechniqueState.MASTERED};valueRow(content,"Освоено технологий","$mastered / ${nodes.size}");content.addView(ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=nodes.size.coerceAtLeast(1);progress=mastered;contentDescription="Прогресс освоения технологий"},LinearLayout.LayoutParams(-1,dp(8)))
            if(base.status==StudyStatus.AVAILABLE)button(content,"Освоить базовое семейство · "+money(base.cost)){g.study(role,0);save();refresh();automotiveLearning(6,role,selected)}
            val detail=nodes.firstOrNull{it.technique==selected}
            if(detail!=null){
                divider(content);heading(content,detail.technique.title);label(content,state(detail))
                valueRow(content,"Стоимость / срок",money(detail.technique.cost)+" / "+detail.technique.months+" мес.")
                detail.prerequisite?.let{label(content,"Предварительное исследование: "+it.title)}
                if(detail.state==TechniqueState.AVAILABLE)button(content,"Освоить технологию"){g.studyTechnique(detail.technique);save();refresh();automotiveLearning(6,role,selected)}
                if(detail.state==TechniqueState.MASTERED)button(content,if(role=="Двигатель")"Создать двигатель" else "Создать трансмиссию"){if(role=="Двигатель")engineEditor()else transmissionEditor()}
            }
            divider(content)
            for(branch in TechniqueTree.branches(g,role)){
                val row=split(content);val left=column(row,1f);val right=column(row,1f)
                fun tile(parent:LinearLayout,n:TechniqueNode){
                    val chosen=selected==n.technique
                    val fill=when(n.state){TechniqueState.MASTERED->Color.rgb(225,240,233);TechniqueState.IN_PROGRESS->Color.rgb(230,239,249);TechniqueState.AVAILABLE->Color.WHITE;else->Color.rgb(238,241,242)}
                    val v=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(12),dp(10),dp(12),dp(10));background=panelBackground(fill,if(chosen)getColor(R.color.game_blue)else Color.rgb(197,209,213))}
                    parent.addView(v,LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,dp(4),0,dp(4))})
                    val title=designText(n.technique.title,bold=true,multiline=true).apply{textSize=18f;setPadding(0,0,0,dp(6))};v.addView(title)
                    val status=when(n.state){TechniqueState.MASTERED->"✓ Освоено";TechniqueState.IN_PROGRESS->state(n);TechniqueState.AVAILABLE->"Доступно · "+state(n);else->"Закрыто · "+state(n)}
                    label(v,status);button(v,if(chosen)"Выбрано" else "Подробнее",primary=false){selected=n.technique;draw()}
                }
                tile(left,branch.root)
                if(branch.children.isNotEmpty())for(child in branch.children){label(right,"→  Зависимое исследование");tile(right,child)}
            }
            label(content,"Готовые детали поставщика приобретаются отдельно. Освоение технологий не меняет ранее выпущенные модели.")
        }
        for(r in listOf("Двигатель","Трансмиссия"))button(switch,r,primary=false){role=r;selected=null;draw()}
        draw()
    }
    private fun automotiveLearning(initial:Int=0,treeRole:String="Двигатель",treeSelected:EngineTechnique?=null){form("Исследования и разработки",freezeClock=game!!.extendedCatalog,fixedBody=true){b->val g=game!!;val roles=g.roles("Автомобиль")
        section(b,listOf("Лицензии","Освоение")+roles+listOf("Инженерия"),initial,fixed=true){index,right->
            when(index){
                0->{heading(right,"Лицензии · готовые конструкции");label(right,"Лицензия позволяет выпускать базовую модель. Изучение её узлов открывает собственные разработки.")
                    for(m in g.availableModels("Кузов")){
                        val tile=split(right);tile.background=panelBackground(Color.rgb(246,249,249));val art=column(tile,1f);val detail=column(tile,1.5f)
                        bodyCatalogArt(art,m);heading(detail,g.partLabel("Кузов",m));valueRow(detail,"Лицензия",if(m in g.ownedBodies)"Приобретена"else money(g.bodyRightCost(m)))
                        if(m in g.starterBlueprints)label(detail,g.parts("Автомобиль",g.blueprintModels(m)).drop(1).joinToString(" · "){it.model})
                        if(m !in g.ownedBodies)button(detail,"Купить лицензию"){g.buyBody(m);save();refresh();automotiveLearning(index)}
                        divider(right)
                    }}
                6->{if(g.extendedCatalog)technologyTree(right,g,treeRole,treeSelected)else label(right,"Инженерные технологии расширенного каталога недоступны в этой кампании.")}
                else->{val chosen=if(index==1)null else roles[index-2];heading(right,chosen?:"Освоение известных конструкций");label(right,"Лицензия не равна инженерному знанию. Осваивайте нужные семейства, чтобы создать собственные детали.");val steps=g.researchPath().filter{chosen==null||it.role==chosen}.sortedWith(compareByDescending<ResearchStep>{it.licensed}.thenBy{roles.indexOf(it.role)}.thenBy{it.model});for(x in steps){valueRow(right,x.role+" · "+g.partLabel(x.role,x.model),when{ x.mastered->"Освоено";x.due!=null->"В работе · ${x.due-g.month} мес.";x.licensed->if(x.canStudy)"По лицензии · можно изучить" else "По лицензии · нужна база";else->"Не освоено"});if(x.canStudy)button(right,"Освоить · ${money(g.studyCost(x.role,x.model))} · ${g.studyMonths(x.model)} мес."){g.study(x.role,x.model);save();refresh();automotiveLearning(index)}else if(x.due==null&&!x.mastered)label(right,if(x.role=="Кузов")"Сначала приобретите лицензию" else "Сначала освойте базовое семейство");divider(right)};if(g.extendedCatalog&&g.canDevelopAny("Двигатель"))button(right,"Создать свой двигатель"){engineEditor()};if(g.extendedCatalog&&g.canDevelopAny("Трансмиссия"))button(right,"Создать свою трансмиссию"){transmissionEditor()};if(g.canDevelopAny())button(right,"Собственные компоненты"){componentCatalog()}}
            }
        }
    }}
    private fun automotiveResearch(){if(game!!.starterChoice){automotiveLearning();return};form("Исследования"){b->val g=game!!;val row=split(b);val left=column(row,1f);val right=column(row,3.8f);tab(left,"Все технологии",true){automotiveResearch()};label(right,"Интеграция компонентов");label(right,if(g.researched)"Освоено" else if(g.researchDue>=0)"В работе · осталось ${g.researchDue-g.month} мес." else "Доступно для исследования · 500 USD · 2 мес.");divider(right);label(right,"Открывает собственные разработки кузовов и компонентов.");if(g.researchDue<0)button(right,"Исследовать"){change{g.research()}};label(right,"Показаны только реализованные исследования.")}}
    private fun familyResearchText(g:Game,s:FamilyResearch):String=when(s.status){
        StudyStatus.MASTERED->"Семейство освоено: можно проектировать собственный компонент."
        StudyStatus.IN_PROGRESS->"Освоение в работе · осталось ${maxOf(0,(s.due?:g.month)-g.month)} мес."
        StudyStatus.AVAILABLE->"Собственная разработка требует освоения · "+money(s.cost)+" · "+s.months+" мес."
        StudyStatus.NEED_BASE->"Для собственной разработки сначала освойте базовое семейство."
        StudyStatus.NEED_RIGHT->"Для освоения кузова сначала приобретите право."
    }
    private fun engineeringRoadmap(b:LinearLayout,g:Game,name:String){
        heading(b,"Варианты развития конструкции")
        label(b,"Сравнение с текущей моделью при замене одного семейства поставщика. Собственная деталь этого семейства заменяется стандартной. Исследование открывает собственную разработку, а не изменяет готовый автомобиль.")
        val options=EngineeringRoadmap.alternatives(g,name)
        if(options.isEmpty())label(b,"Пока нет других совместимых семейств в каталоге этой эпохи.")
        fun delta(x:Int)=if(x>0)"+$x" else x.toString()
        for(a in options){
            heading(b,a.role+" · "+g.partLabel(a.role,a.model))
            valueRow(b,"Себестоимость / авто",delta(a.costDelta)+" USD")
            valueRow(b,"Мощность / динамика",delta(a.powerDelta)+" л.с. / "+delta(a.performanceDelta))
            valueRow(b,"Расход / комфорт",String.format(java.util.Locale.US,"%+.1f",a.consumptionDelta/10.0)+" л/100 км / "+delta(a.rideDelta))
            label(b,familyResearchText(g,a.research))
            if(g.projects.first{it.name==name}.stage==3)button(b,"Примерить в конструкторе"){automotiveDesigner(basedOn=name,suggested=a.role to a.model)}
            if(a.research.status==StudyStatus.AVAILABLE)button(b,"Освоить семейство"){g.study(a.role,a.model);save();refresh();modelWorkspace(name,3)}
            divider(b)
        }
    }
    private fun modelWorkspace(name:String,initial:Int=0){form("Управление моделью",freezeClock=true,pinFooter=true,fixedBody=true){b->
        val g=game!!;val s=ModelWorkspaceReader.read(g,name);val p=s.model
        heading(b,p.name);label(b,listOf("Прототипирование","Готов к анонсу","Анонсирован","Выпущен")[p.stage])
        section(b,listOf("Обзор","Выпуск","Рынки","Развитие"),initial,fixed=true){index,right->
            when(index){
                0->{
                    val line=split(right);val art=column(line,1f);val info=column(line,1.3f)
                    art.background=panelBackground(Color.rgb(244,247,247));projectArt(art,g,p,230)
                    g.vehicleEstimate(name)?.let{valueRow(info,"Сегмент",it.segment(p.price,g.referencePrice));valueRow(info,"Мощность","${it.power} л.с.");valueRow(info,"Масса","${it.mass} кг")}
                    valueRow(info,"Цена",money(p.price.toLong()));valueRow(info,"Продано за всё время",p.sold.toString())
                    if(p.stage==0)label(right,"До готовности прототипа: ${maxOf(0,p.due-g.month)} мес.")
                    if(p.stage in 1..2)button(right,if(p.stage==1&&!g.basicManufacturing)"Анонсировать" else "Выпустить"){if(g.extendedCatalog&&g.basicManufacturing){launchSetup(name);return@button};if(p.stage==1&&g.basicManufacturing)g.launchBasic(name)else g.progress(name);save();refresh();modelWorkspace(name)}
                    if(p.stage==3){valueRow(right,"Выпуск / продажи за месяц","${s.made?:0} / ${p.lastSold}");valueRow(right,"Готовые машины",s.stock.toString());button(right,"Настроить цену и выпуск"){productionEdit(name,fromModel=true)};if(g.extendedCatalog&&g.historical)button(right,"Обслуживание автомобилей"){serviceProgram(name)}}
                    for(signal in CompanyPulse.current(g).filter{it.model==name})label(right,signal.detail)
                }
                1->{
                    valueRow(right,"Месячный план",p.plan.toString());valueRow(right,"План с учётом запасов и тиража",s.nextPlan.toString());valueRow(right,"Выпуск прошлого месяца",s.made?.toString()?:"—")
                    valueRow(right,"Целевой запас",s.target?.toString()?:"Без ограничения");s.batch?.let{valueRow(right,"Тираж","${it.produced} / ${it.quantity} · осталось ${it.remaining}")}
                    valueRow(right,"Готовые автомобили",s.stock.toString())
                    for(x in s.warehouses)valueRow(right,x.name,x.quantity.toString())
                    valueRow(right,"У дилеров",s.markets.sumOf{it.stock.toLong()}.toString());valueRow(right,"В пути между заводами",s.plantCargo.toString());valueRow(right,"В пути к дилерам",s.dealerCargo.toString())
                    val sites=g.assemblySites;val selected=choose(right,listOf("Автоматически")+sites.map{it.name+" · "+g.territoryName(it.country)});selected.setSelection(sites.indexOfFirst{it.name==s.assigned}+1)
                    button(right,"Назначить площадку"){g.assignSite(name,sites.getOrNull(selected.selectedItemPosition-1)?.name);save();refresh();modelWorkspace(name,1)}
                    if(p.stage==3){
                        button(right,"Тираж и продажи"){productionEdit(name,fromModel=true)}
                        if(p.plan>0)button(right,"Остановить выпуск",primary=false){
                            AlertDialog.Builder(this).setTitle("Остановить выпуск модели?").setMessage("Новые машины не будут собираться. Остатки продолжают продаваться, договоры и обслуживание сохраняются. Возобновить выпуск можно в настройках тиража.").setNegativeButton("Отмена",null).setPositiveButton("Остановить"){_,_->safe{g.stopProduction(name);save();refresh();modelWorkspace(name,1)}}.show()
                        }else label(right,"Выпуск остановлен. Остатки, договоры и обслуживание сохраняются. Для возобновления задайте новый месячный план.")
                    }
                    button(right,"Предприятия",primary=false){facilityNetwork()};if(g.regionalLogistics)button(right,"Склады и перевозки",primary=false){logisticsEditor()}
                }
                2->{
                    valueRow(right,"Розничные продажи за месяц",s.retail.toString());valueRow(right,"Всего с оптом",p.lastSold.toString());if(p.stage==3&&g.serviceStatus(name).promised>0){valueRow(right,"Доверие к обслуживанию",g.serviceTrust(name).toString()+"%");button(right,"Обслуживание автомобилей",primary=false){serviceProgram(name)}};valueRow(right,"Режим рынков",g.retailMarketsFor(name)?.let{if(it.isEmpty())"Без розницы" else it.joinToString{c->g.territoryName(c)}}?:"Все действующие");button(right,"Выбрать рынки"){modelRetailMarkets(name)};if(p.stage==3){if(g.customerMarkets)button(right,"Маркетинг модели"){modelMarketing(name)};button(right,"Оптовые продажи модели"){modelWholesale(name)}}
                    for(m in s.markets){heading(right,g.territoryName(m.country));valueRow(right,"Продажи модели",if(g.retailMarketEnabled(name,m.country))"Разрешены" else "Остановлены");valueRow(right,"Запас модели у дилеров",m.stock.toString());valueRow(right,"Груз в пути",m.incoming.toString());valueRow(right,"Общая мощность сети",m.capacity.toString());valueRow(right,"Ориентир цены",money(g.marketReference(m.country).toLong()))
                        for((group,score) in g.customerAppeal(name,m.country))valueRow(right,group.title,"$score / 100")
                        button(right,"Требования рынка"){modelLifecycle(name,m.country,true)}
                    }
                    label(right,"Оценки привлекательности не гарантируют продажи. Мощность дилеров общая для всех моделей.")
                    if(g.home!=Country.LOCAL)button(right,"Мировой рынок",primary=false){worldMarket()}
                }
                else->{
                    s.predecessor?.let{valueRow(right,"Предшественник",it);button(right,"Открыть предшественника"){modelWorkspace(it)}}
                    for(next in s.successors){valueRow(right,"Следующее поколение",next);button(right,"Открыть $next"){modelWorkspace(next)}}
                    for(part in g.parts(p.kind,p.models))valueRow(right,part.role,part.model)
                    engineeringRoadmap(right,g,name)
                    if(p.stage==3)button(right,"Разработать новое поколение"){automotiveDesigner(basedOn=name)}
                    button(right,"Исследования"){automotiveResearch()};button(right,"Собственные компоненты"){componentCatalog()}
                    label(right,"Новая модель не заменяет и не прекращает выпуск предыдущей автоматически.")
                }
            }
        };button(b,"К списку проектов",primary=false){automotiveProjects()}
    }}
    private fun automotiveProjects(initial:Int=0){form("Проекты",fixedBody=true){b->
        val g=game!!;val projects=g.projects
        val bar=split(b)
        button(bar,"Новая модель"){if(currentVehicleDraft(g)!=null)automotiveDesigner(draft=currentVehicleDraft(g))else if(g.licensedStart&&g.basicManufacturing)starterWorkshop()else if(g.basicManufacturing)automotiveDesigner()else bodyCatalog()}
        if(simpleCompanyMenus(g))button(bar,"Другие возможности",primary=false){advancedCompany()}else{button(bar,"Кузова",primary=false){bodyCatalog()};button(bar,"Компоненты",primary=false){componentCatalog()}}
        currentVehicleDraft(g)?.let{d->
            val draft=split(b);val info=column(draft,2f);heading(info,"Черновик");label(info,d.name.ifBlank{"Без названия"})
            val actions=column(draft,2f);button(actions,"Продолжить черновик"){automotiveDesigner(draft=d)}
            button(actions,"Удалить черновик",primary=false){AlertDialog.Builder(this).setTitle("Удалить черновик?").setMessage("Начатые исследования и компоненты сохранятся.").setNegativeButton("Отмена",null).setPositiveButton("Удалить"){_,_->safe{g.setVehicleDraft(null);save();automotiveProjects(initial)}}.show()}
        }
        val stats=split(b)
        for((title,n) in listOf("В разработке" to projects.count{it.stage==0},"Готовые прототипы" to projects.count{it.stage in 1..2},"Выпущенные модели" to projects.count{it.stage==3})){
            val cell=column(stats,1f);label(cell,title+" · "+n)
        }
        divider(b)
        section(b,listOf("Все проекты","В разработке","Готовые прототипы","Выпущенные модели"),initial,fixed=true){filter,right->
            val items=g.projects.filter{when(filter){1->it.stage==0;2->it.stage in 1..2;3->it.stage==3;else->true}}
            if(items.isEmpty())label(right,when(filter){1->"Нет моделей в разработке.";2->"Нет готовых прототипов.";3->"Здесь появятся выпущенные автомобили.";else->"Начните с создания первой модели."})
            for(p in items){
                val line=split(right);val art=column(line,1f);val details=column(line,2f)
                art.background=panelBackground(Color.rgb(244,247,247),Color.rgb(218,226,228))
                projectArt(art,g,p,180)
                heading(details,p.name)
                g.predecessor(p.name)?.let{label(details,"Предшественник: $it")}
                label(details,listOf("Прототипирование","Готов к анонсу","Анонсирован","Выпущен")[p.stage])
                g.vehicleEstimate(p.name)?.let{label(details,"${it.segment(p.price,g.referencePrice)} · ${it.power} л.с. · ${it.mass} кг")}
                if(p.stage==0){
                    val remaining=(p.due-g.month).coerceIn(0,2)
                    valueRow(details,"Разработка",((2-remaining)*50).toString()+"% · "+remaining+" мес.")
                    details.addView(ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=2;progress=2-remaining},LinearLayout.LayoutParams(-1,12))
                }
                if(p.stage==3){
                    valueRow(details,"Цена",money(p.price.toLong()))
                    valueRow(details,"Выпуск / продажи за месяц","${g.modelProduced(p.name)?:0} / ${p.lastSold}")
                    valueRow(details,"Продано за всё время",p.sold.toString())
                    if(g.extendedCatalog)valueRow(details,"Запас готовых машин",g.finishedStock(p.name).toString())
                }
                val actions=split(details)
                if(g.extendedCatalog)button(actions,"Открыть модель",primary=false){modelWorkspace(p.name)}
                if(p.stage==3){
                    button(actions,"Тираж и продажи"){productionEdit(p.name)}
                    val more=split(details)
                    if(g.extendedCatalog)button(more,"Оценка рынка",primary=false){modelLifecycle(p.name)}
                    button(more,"Новая модель на этой базе",primary=false){automotiveDesigner(basedOn=p.name)}
                    if(g.starterChoice)button(details,"Исследования и свои детали",primary=false){automotiveLearning(1)}
                }else if(p.stage in 1..2)button(actions,if(p.stage==1&&!g.basicManufacturing)"Анонсировать" else "Выпустить"){
                    if(g.extendedCatalog&&g.basicManufacturing){launchSetup(p.name);return@button}
                    if(p.stage==1&&g.basicManufacturing)g.launchBasic(p.name)else g.progress(p.name)
                    save();refresh();automotiveProjects(filter)
                }
                divider(right)
            }
        }
    }}
    private var captureActiveDraft:(()->Unit)?=null
    private fun currentVehicleDraft(g:Game)=g.vehicleDraft
    private fun automotiveDesigner(initialBody:Int?=null,basedOn:String?=null,suggested:Pair<String,Int>?=null,draft:VehicleDraft?=null){val existing=currentVehicleDraft(game!!);if(draft==null&&existing!=null){if(basedOn==null&&suggested==null){automotiveDesigner(draft=existing);return};AlertDialog.Builder(this).setTitle("Уже есть черновик").setMessage("Продолжить его или заменить новым проектом?").setNegativeButton("Продолжить"){_,_->safe{automotiveDesigner(draft=existing)}}.setPositiveButton("Заменить"){_,_->safe{game!!.setVehicleDraft(null);save();automotiveDesigner(initialBody,basedOn,suggested)}}.show();return};var leave:()->Unit={close()};form("Создание автомобиля",freezeClock=game!!.extendedCatalog||game!!.basicManufacturing&&game!!.projects.isEmpty(),back={leave()},pinFooter=true,pinHeader=true,fixedBody=true){b->val g=game!!;val kind="Автомобиль";val source=g.projects.firstOrNull{it.name==(draft?.predecessor?:basedOn)&&it.stage==3};var advanced=!g.extendedCatalog;val categoryBar=split(b);categoryBar.background=panelBackground(Color.WHITE)
        val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL};b.addView(row,LinearLayout.LayoutParams(-1,0,1f))
        fun designerPane(description:String,weight:Float):Pair<ScrollView,LinearLayout>{
            val pane=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(12),dp(8),dp(12),dp(8))}
            val scroll=ScrollView(this).apply{isFillViewport=true;contentDescription=description;background=panelBackground(Color.WHITE);addView(pane,android.widget.FrameLayout.LayoutParams(-1,-2))}
            row.addView(scroll,LinearLayout.LayoutParams(0,-1,weight));return scroll to pane
        }
        val previewPane=designerPane("Автомобиль и характеристики",1.9f);val center=previewPane.second
        row.addView(View(this),LinearLayout.LayoutParams(dp(10),-1))
        val detailPane=designerPane("Выбор и настройка комплектующих",2.3f);val right=detailPane.second
        if(g.basicManufacturing&&g.projects.isEmpty())label(center,"Время остановлено. Создайте автомобиль в удобном темпе.");val name=input(center,"Название модели",source?.let{it.name.take(37)+" II"}?:"",persistentLabel=true);val live=designText("",bold=true,multiline=true).apply{setTextSize(20f);setPadding(dp(10),dp(8),dp(10),dp(8));background=panelBackground(Color.rgb(233,239,239))};center.addView(live);val readiness=designText("",multiline=true).apply{setTextSize(16f);setPadding(4,2,4,4)};center.addView(readiness);if(source!=null)label(center,"Основа: ${source.name}. Исходная модель не изменяется.");val preview=illustration(center,0);val catalogCaption=designText("Каталожный вид кузова",muted=true,multiline=true).apply{setTextSize(14f);center.addView(this)};var showReference=true;var referenceEligible=false;val referenceControls=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;center.addView(this)};button(referenceControls,"Иллюстрация / схема",primary=false){showReference=!showReference;preview.visibility=if(showReference&&referenceEligible)View.VISIBLE else View.GONE;catalogCaption.visibility=preview.visibility;val schematicView=center.findViewWithTag<View>("design-body-preview");schematicView?.visibility=if(preview.visibility==View.VISIBLE)View.GONE else View.VISIBLE;center.findViewWithTag<View>("design-body-views")?.visibility=schematicView?.visibility?:View.GONE};val schematic=BodyPreview(this).apply{tag="design-body-preview"};center.addView(schematic,LinearLayout.LayoutParams(-1,(220*resources.displayMetrics.density).toInt()));val views=bodyViews(center,schematic).apply{tag="design-body-views"}
        val engineView=EnginePreview(this);center.addView(engineView,LinearLayout.LayoutParams(-1,(200*resources.displayMetrics.density).toInt()));val engineControls=split(center);button(engineControls,"Внешний вид"){engineView.cutaway=false};button(engineControls,"Разрез"){engineView.cutaway=true};val engineShaft=SeekBar(this).apply{max=1080;contentDescription="Поворот вала"};center.addView(engineShaft);engineShaft.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(s:SeekBar?,v:Int,user:Boolean){engineView.phase=v.toDouble()};override fun onStartTrackingTouch(s:SeekBar?){};override fun onStopTrackingTouch(s:SeekBar?){} });val transmissionView=TransmissionPreview(this);center.addView(transmissionView,LinearLayout.LayoutParams(-1,(160*resources.displayMetrics.density).toInt()));val visualInfo=designText("",multiline=true);center.addView(visualInfo)
        label(center,if(g.basicManufacturing)"Измените детали или переходите к расчёту." else "Каталожная иллюстрация и живые схемы конструкции")
        val roleNames=g.roles(kind);val available=roleNames.map{g.availableModels(it)};val groups=mutableListOf<LinearLayout>();val tabs=mutableListOf<TextView>();var selectedTab=0
        var overview=g.extendedCatalog&&!advanced&&draft==null&&suggested==null;var openStep:(Int)->Unit={};var refreshNavigation:()->Unit={};var refreshDraft:()->Unit={};val overviewPanel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;right.addView(this)}
        fun panel(title:String):LinearLayout{val x=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};right.addView(x);heading(x,title);groups+=x;return x}
        val choices=mutableListOf<Spinner>();val ownParts=roleNames.map{g.componentChoices(it)};val partChoices=mutableListOf<Spinner?>();val own=g.bodyProjects.filter{it.due<=g.month};var body:Spinner?=null
        val rights=TextView(this);val rightsButtons=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};val familyPanels=mutableListOf<LinearLayout>();val choicePanels=mutableListOf<LinearLayout>();val technicalChoices=mutableListOf<LinearLayout>();val advancedViews=mutableListOf<View>();val modePanel=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        for((i,role) in roleNames.withIndex()){val x=panel(role);val models=available[i];val quick=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;x.addView(this)};choicePanels+=quick;val technical=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;x.addView(this)};technicalChoices+=technical;choices+=choose(technical,models.map{m->val p=g.parts(kind,List(roleNames.size){if(it==i)m else 0})[i];"${p.model} — ${money(p.cost.toLong())}/шт."});if(i==0){if(initialBody!=null)choices.last().setSelection(models.indexOf(initialBody).coerceAtLeast(0));x.addView(rights);x.addView(rightsButtons);if(own.isNotEmpty()){val extras=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};technical.addView(extras);label(extras,"Собственная модификация");body=choose(extras,listOf("Стандартный кузов")+own.map{it.name})}}
            val items=ownParts[i];partChoices+=if(items.isEmpty())null else{val extras=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};technical.addView(extras);label(extras,"Источник");choose(extras,listOf("Поставщик")+items.map{it.name+" / "+g.partLabel(it.role,it.model)})};familyPanels+=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;x.addView(this)}
        }
        val finishPanel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};groups[0].addView(finishPanel,groups[0].childCount-1);heading(finishPanel,"Материалы и оформление");label(finishPanel,"Оформляйте готовую основу без разработки новой геометрии.");val finishFields=listOf("Цвет кузова" to listOf("Малахит","Синий","Красный","Серебристый","Белый","Графит"),"Фары" to listOf("Прямоугольные","Круглые","Узкие"),"Спойлер" to listOf("Без спойлера","Низкий","Высокий"),"Решётка" to listOf("Горизонтальная","Вертикальная","Сетка"),"Бамперы" to listOf("Стандартные","Усиленные","Аэродинамические"),"Материал кузова" to listOf("Сталь","Лёгкие сплавы","Композитные панели"),"Салон" to listOf("Базовый","Комфорт","Премиум"));val finishChoices=finishFields.map{(title,items)->label(finishPanel,title);choose(finishPanel,items)};val finishInfo=designText("",multiline=true);finishPanel.addView(finishInfo)
        val chassis=panel("Подвеска и колёса");label(chassis,"Шины");val tyres=choose(chassis,listOf("Узкие","Средние","Широкие"));label(chassis,"Подвеска");val suspension=choose(chassis,listOf("Комфортная","Сбалансированная","Спортивная"));label(chassis,"Передаточные числа");val gearing=choose(chassis,listOf("Короткие","Средние","Длинные")).apply{setSelection(1)};val wheelExtras=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};chassis.addView(wheelExtras);if(!g.extendedCatalog)wheelExtras.visibility=View.GONE;label(wheelExtras,"Размер дисков");val rimSize=choose(wheelExtras,listOf("Стандартные","Увеличенные","Спортивные"));label(wheelExtras,"Дизайн дисков");val rimStyle=choose(wheelExtras,listOf("4 спицы","5 спиц","8 спиц"))
        val summaryPanel=panel("Расчёт проекта");val seriesFields=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;summaryPanel.addView(this);visibility=if(g.extendedCatalog)View.GONE else View.VISIBLE};val price=input(seriesFields,"Цена продажи (USD)",g.referencePrice.toString(),true,true);val plan=input(seriesFields,"Машин в месяц","10",true,true);label(seriesFields,"Режим выпуска");val mode=choose(seriesFields,if(g.extendedCatalog)listOf("Непрерывная серия","Ограниченный тираж")else listOf("Непрерывная серия")).apply{if(g.extendedCatalog&&g.projects.isEmpty())setSelection(1)};val quantity=input(seriesFields,"Тираж (машин)","30",true,true);label(seriesFields,"Розничные продажи: автоматически в пределах спроса. Лимит можно задать после создания.");if(g.extendedCatalog)label(summaryPanel,"Сейчас создаётся прототип. Рынок, тираж и цена настраиваются после его готовности.");val result=TextView(this).apply{setTextColor(getColor(R.color.game_ink));setTextSize(16f);setPadding(4,8,4,8)};summaryPanel.addView(result)
        if(source!=null){choices.forEachIndexed{i,c->c.setSelection(available[i].indexOf(source.models[i]).coerceAtLeast(0))};body?.setSelection(own.indexOfFirst{it.name==g.bodyFor(source.name)?.name}+1);partChoices.forEachIndexed{i,c->c?.setSelection(ownParts[i].indexOfFirst{it.name==g.componentSelection(source.name)[roleNames[i]]}+1)};g.gearFor(source.name)?.let{v->tyres.setSelection(v.tyre);suspension.setSelection(v.suspension);gearing.setSelection(v.gearing);rimSize.setSelection(v.rimSize);rimStyle.setSelection(v.rimStyle);finishChoices.forEachIndexed{i,c->c.setSelection(v.finish.values[i])}};price.setText(source.price.toString());plan.setText(source.plan.toString())}else if(g.extendedCatalog){val id=initialBody?:g.ownedBodies.firstOrNull{it in available[0]}?:available[0].first();DesignerGuide.defaults(g,id).forEachIndexed{i,m->choices[i].setSelection(available[i].indexOf(m))}}
        if(suggested!=null){val i=roleNames.indexOf(suggested.first);require(i>=0&&suggested.second in available[i]);selectedTab=i;choices[i].setSelection(available[i].indexOf(suggested.second));partChoices[i]?.setSelection(0)}
        if(draft!=null){
            advanced=draft.advanced;selectedTab=draft.tab;name.setText(draft.name);price.setText(if(g.extendedCatalog&&draft.price.toIntOrNull()?.let{it in 1..1000000}!=true)g.referencePrice.toString()else draft.price);plan.setText(if(g.extendedCatalog&&draft.plan.toIntOrNull()?.let{it in 0..10000}!=true)"10" else draft.plan);quantity.setText(if(g.extendedCatalog&&draft.batch.toIntOrNull()?.let{it in 1..1000000}!=true)"30" else draft.batch);mode.setSelection(if(draft.limited)1 else 0)
            choices.forEachIndexed{i,c->c.setSelection(available[i].indexOf(draft.models[i]).coerceAtLeast(0))}
            body?.setSelection(own.indexOfFirst{it.name==draft.body}+1)
            partChoices.forEachIndexed{i,c->c?.setSelection(ownParts[i].indexOfFirst{it.name==draft.components[roleNames[i]]}+1)}
            val v=draft.gear;tyres.setSelection(v.tyre);suspension.setSelection(v.suspension);gearing.setSelection(v.gearing);rimSize.setSelection(v.rimSize);rimStyle.setSelection(v.rimStyle);finishChoices.forEachIndexed{i,c->c.setSelection(v.finish.values[i])}
        }
        fun models()=choices.mapIndexed{i,v->available[i][v.selectedItemPosition.coerceIn(0,available[i].lastIndex)]}
        fun bodyName()=body?.selectedItemPosition?.takeIf{it>0}?.let{own[it-1].name}
        fun parts()=partChoices.mapIndexedNotNull{i,v->v?.selectedItemPosition?.takeIf{it>0}?.let{roleNames[i] to ownParts[i][it-1].name}}.toMap()
        fun gear()=RunningGear(tyres.selectedItemPosition.coerceIn(0,2),suspension.selectedItemPosition.coerceIn(0,2),gearing.selectedItemPosition.coerceIn(0,2),if(g.extendedCatalog)rimSize.selectedItemPosition.coerceIn(0,2)else 0,if(g.extendedCatalog)rimStyle.selectedItemPosition.coerceIn(0,2)else 0,if(g.extendedCatalog&&bodyName()==null)BodyFinish.decode(finishChoices.map{it.selectedItemPosition.coerceAtLeast(0)})else BodyFinish())
        fun rightsRefresh(){val id=models()[0];rightsButtons.removeAllViews();if(g.extendedCatalog){val l=DesignerGuide.licence(g,id);rights.text=if(l.owned||"Кузов" in parts())"Право использования: приобретено" else "Лицензия: "+money(l.price)+" · один раз";if(!l.owned&&"Кузов" !in parts())button(rightsButtons,"Приобрести лицензию"){g.buyBody(id);save();refresh();refreshDraft()};if(l.basicProduction)label(rightsButtons,"Базовые узлы можно изготавливать в мастерской.")}else{rights.text="Права: "+g.ownedBodies.joinToString{g.partLabel("Кузов",it)}.ifEmpty{"нет"};if(id !in g.ownedBodies)button(rightsButtons,"Купить право · "+money(g.bodyRightCost(id))){g.buyBody(id);save();refresh();rightsRefresh()}}}
        fun captureDraft()=VehicleDraft(name.text.toString(),models().toList(),bodyName(),parts().toMap(),gear(),price.text.toString(),plan.text.toString(),quantity.text.toString(),mode.selectedItemPosition==1,advanced,selectedTab,source?.name)
        fun rememberDraft():VehicleDraft=captureDraft().also{g.setVehicleDraft(it)}
        // Direct selections in the ordinary mode use the same draft controls as engineering mode.
        // Explicitly selecting a source changes its family, not unrelated components.
        fun chooseStandard(i:Int,id:Int){
            choices[i].setSelection(available[i].indexOf(id))
            partChoices[i]?.setSelection(0)
            if(i==0)body?.setSelection(0)
        }
        fun chooseOwn(i:Int,index:Int){
            val item=ownParts[i][index]
            choices[i].setSelection(available[i].indexOf(item.model))
            if(i==0)body?.setSelection(0)
            partChoices[i]?.setSelection(index+1)
        }
        fun chooseShape(index:Int){
            val item=own[index]
            choices[0].setSelection(available[0].indexOf(item.shape.base))
            partChoices[0]?.setSelection(0)
            body?.setSelection(index+1)
        }
        fun quickChoices(){
            technicalChoices.forEach{it.visibility=if(!g.extendedCatalog)View.VISIBLE else View.GONE}
            choicePanels.forEach{it.visibility=if(g.extendedCatalog)View.VISIBLE else View.GONE}
            val i=selectedTab
            if(overview||!g.extendedCatalog||i !in roleNames.indices)return
            val role=roleNames[i];val box=choicePanels[i];box.removeAllViews()
            val m=models()[i];val selected=parts()[role];val current=captureDraft();val baseline=DesignerComparison.effect(g,current)
            label(box,"Выберите готовую деталь")
            fun effectText(candidate:VehicleDraft):String{
                val e=DesignerComparison.effect(g,candidate)
                if(!e.compatible)return "Нужны изменения других узлов: "+e.problem+(if(e.licence>0)" · лицензия "+money(e.licence) else "")
                val before=baseline.estimate;val after=e.estimate!!
                fun delta(n:Int)=if(n>0)"+$n" else n.toString()
                val price=if(baseline.cost!=null)money(e.cost!!.toLong())+" ("+(if(e.cost>=baseline.cost)"+" else "−")+money(kotlin.math.abs(e.cost.toLong()-baseline.cost))+"/авто)" else money(e.cost!!.toLong())+"/авто"
                val detail=if(before==null)"${after.power} л.с. · ${after.consumption/10.0} л/100 км · комфорт ${after.ride}/100" else "Мощность "+delta(after.power-before.power)+" л.с. · расход "+(if(after.consumption>=before.consumption)"+" else "")+((after.consumption-before.consumption)/10.0)+" л · комфорт "+delta(after.ride-before.ride)
                return price+"\n"+detail+(if(e.licence>0)"\nЛицензия "+money(e.licence)+" один раз" else "")
            }
            fun card(title:String,active:Boolean,candidate:VehicleDraft,select:()->Unit){
                val cell=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(10),dp(8),dp(10),dp(8));background=panelBackground(if(active)Color.rgb(225,240,233)else Color.WHITE,if(active)getColor(R.color.game_blue)else Color.rgb(197,209,213));box.addView(this,LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,dp(4),0,dp(4))})}
                val t=designText((if(active)"✓ " else "")+title,bold=true,multiline=true).apply{setTextSize(17f);setPadding(4,4,4,2)};cell.addView(t)
                val metrics=designText(effectText(candidate),muted=true,multiline=true).apply{setTextSize(16f);setPadding(dp(4),0,dp(4),dp(4))};cell.addView(metrics)
                cell.minimumHeight=(56*resources.displayMetrics.density).toInt();cell.isClickable=true;cell.isFocusable=true;cell.contentDescription=t.text.toString();cell.setOnClickListener{safe(select)}
            }
            for(id in available[i]){
                val p=g.parts(kind,List(roleNames.size){if(it==i)id else 0})[i]
                val active=m==id&&selected==null&&(i!=0||bodyName()==null)
                card(p.model,active,DesignerComparison.candidate(g,current,role,id)){chooseStandard(i,id)}
            }
            if(ownParts[i].isNotEmpty()||i==0&&own.isNotEmpty()){
                divider(box);label(box,"Собственные разработки")
                for((index,item) in ownParts[i].withIndex()){
                    val active=selected==item.name
                    card(item.name+" · свой узел",active,DesignerComparison.candidate(g,current,role,item.model,line=item.name)){chooseOwn(i,index)}
                }
                if(i==0)for((index,item) in own.withIndex()){
                    val active=bodyName()==item.name
                    card(item.name+" · свой кузов",active,DesignerComparison.candidate(g,current,role,item.shape.base,shape=item.name)){chooseShape(index)}
                }
            }
        }
        fun showFamilyResearch(){
            if(!g.extendedCatalog)return
            val i=selectedTab;if(overview||i !in roleNames.indices)return
            val panel=familyPanels[i];panel.removeAllViews();val role=roleNames[i];val model=models()[i];val progress=DesignerProgress.read(g,role,model);val s=progress.research
            label(panel,if(progress.canDesign)"Собственная разработка доступна" else "Стандартный компонент · "+familyResearchText(g,s))
            for((part,due) in progress.pending)label(panel,part+" · готовность через "+(due-g.month)+" мес.")
            val next=if(s.status==StudyStatus.NEED_BASE)EngineeringRoadmap.research(g,role,0)else s
            if(next.status==StudyStatus.AVAILABLE)button(panel,"Освоить "+g.partLabel(role,next.model)+" · "+money(next.cost)){g.study(role,next.model);rememberDraft();save();refresh();showFamilyResearch()}
            else if(next.status==StudyStatus.IN_PROGRESS&&next.model!=model)label(panel,familyResearchText(g,next))
            if(progress.pending.isNotEmpty()||next.status==StudyStatus.IN_PROGRESS){label(panel,"В конструкторе время остановлено. Вернитесь в офис, чтобы разработка продолжилась.");button(panel,"Сохранить проект и вернуться в офис"){rememberDraft();save();close()}}
            if(progress.canDesign)button(panel,"Создать собственный компонент"){
                val saved=rememberDraft();save()
                val resume:()->Unit={automotiveDesigner(draft=saved)}
                when(role){
                    "Кузов"->bodyEditor(model,resume)
                    "Двигатель"->engineEditor(model,resume)
                    "Трансмиссия"->transmissionEditor(model,resume)
                    "Платформа"->platformEditor(model,bodyName()?.let{g.bodyProjects.first{p->p.name==it}.shape.wheelbase}?:VehicleVisual.stock(models()[0],models()[1]).wheelbase,resume)
                    else->componentEditor(role to model,resume)
                }
            }
        }
        fun secondaryAction(parent:LinearLayout,title:String,action:()->Unit):Button{
            val v=flatButton(title).apply{
                minimumHeight=(48*resources.displayMetrics.density).toInt()
                setTextSize(15f);maxLines=2;ellipsize=null;setPadding(8,4,8,4)
                val shape=android.graphics.drawable.GradientDrawable().apply{setColor(getColor(R.color.game_surface));setStroke((resources.displayMetrics.density).toInt().coerceAtLeast(1),Color.rgb(197,209,213));cornerRadius=4*resources.displayMetrics.density}
                background=android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22344750),shape,null)
                setOnClickListener{safe(action)}
            }
            parent.addView(v,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(3,3,3,3)})
            return v
        }
        fun overviewCard(title:String,action:()->Unit){
            val v=tab(overviewPanel,title,false,action)
            v.setTextSize(17f);v.maxLines=3;v.ellipsize=null
            v.minimumHeight=dp(62)
            v.setPadding(dp(14),dp(8),dp(12),dp(8))
            val shape=panelBackground(Color.rgb(246,249,249),Color.rgb(197,209,213))
            v.background=android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22344750),shape,null)
            v.layoutParams=LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,4,0,4)}
        }
        fun drawOverview(){
            overviewPanel.visibility=if(overview)View.VISIBLE else View.GONE
            if(!overview)return
            overviewPanel.removeAllViews()
            heading(overviewPanel,"Комплектация автомобиля")
            label(overviewPanel,"Нажмите на деталь, чтобы изменить её.")
            val m=models();val selected=parts()
            for(i in roleNames.indices){
                val role=roleNames[i];val line=ownParts[i].firstOrNull{it.name==selected[role]}
                val shape=if(i==0)own.firstOrNull{it.name==bodyName()}else null
                val standard=g.parts(kind,m)[i]
                val title=line?.name?:shape?.name?:standard.model
                val cost=line?.unitCost?:standard.cost+(shape?.shape?.extraCost?:0)
                overviewCard(role+": "+title+"\n"+money(cost.toLong())+"/шт.  ·  Изменить ›"){openStep(i)}
            }
            overviewCard("Подвеска и колёса  ›"){openStep(4)}
        }
        fun recalc(){groups.forEachIndexed{j,v->v.visibility=if(!overview&&j==selectedTab)View.VISIBLE else View.GONE};drawOverview();refreshNavigation();quickChoices();showFamilyResearch();rightsRefresh();advancedViews.forEach{it.visibility=if(advanced)View.VISIBLE else View.GONE};quantity.visibility=if(mode.selectedItemPosition==1)View.VISIBLE else View.GONE;seriesFields.getChildAt(seriesFields.indexOfChild(quantity)-1).visibility=quantity.visibility;val m=models();val ownBody=bodyName()?.let{n->own.first{it.name==n}};val finish=gear().finish;finishPanel.visibility=if(g.extendedCatalog&&ownBody==null)View.VISIBLE else View.GONE;finishInfo.text="Доплата за машину: "+money(finish.extraCost.toLong())+" · изменение массы "+finish.massDelta+" кг · комфорт "+(finish.cabin*5)+" п.";referenceEligible=m[0]<2 && ownBody==null&&gear()==RunningGear();referenceControls.visibility=if(advanced&&(overview||selectedTab<2))View.VISIBLE else View.GONE;val catalogArt=referenceEligible&&((!advanced&&(overview||selectedTab!=4&&selectedTab!=0))||(advanced&&showReference&&(overview||selectedTab<2)));preview.visibility=if(catalogArt)View.VISIBLE else View.GONE;catalogCaption.visibility=preview.visibility;val viewportDp=resources.configuration.screenHeightDp.takeIf{it>0}?: (resources.displayMetrics.heightPixels/resources.displayMetrics.density).toInt();val visualHeight=(viewportDp*(if(compactGameScreen()).28f else .32f)).toInt().coerceIn(110,285);val artHeight=dp(if(advanced)minOf(visualHeight,200)else visualHeight);preview.layoutParams.height=artHeight;schematic.layoutParams.height=dp(visualHeight);preview.setImageResource(bodyPicture(m.first()));schematic.visibility=if(catalogArt||!overview&&advanced&&(selectedTab==2||selectedTab==3))View.GONE else View.VISIBLE;views.visibility=if(advanced||!overview&&selectedTab in listOf(0,4)||!finish.isStandard)schematic.visibility else View.GONE;schematic.update(ownBody?.shape?:VehicleVisual.stock(m[0],m[1]),gear());val engine=parts()["Двигатель"]?.let{n->ownParts[2].first{it.name==n}.engine};val transmission=parts()["Трансмиссия"]?.let{n->ownParts[3].first{it.name==n}.transmission};engineView.visibility=if(!overview&&advanced&&selectedTab==2)View.VISIBLE else View.GONE;engineControls.visibility=if(advanced)engineView.visibility else View.GONE;engineShaft.visibility=engineControls.visibility;engineView.update(engine?:stockEngine(m[2]));transmissionView.visibility=if(!overview&&advanced&&selectedTab==3)View.VISIBLE else View.GONE;transmissionView.update(transmission?:stockTransmission(m[3]));visualInfo.visibility=if(advanced&&!overview)View.VISIBLE else View.GONE;visualInfo.text=when(selectedTab){2->if(engine==null)"Условная схема семейства поставщика" else "Собственный двигатель · ${engine.power} л.с. · ${engine.torque} Н·м";3->if(transmission==null)"Условная схема семейства поставщика" else "${transmission.type.title} · ${transmission.torqueLimit} Н·м";else->"Шины ${VehicleVisual(ownBody?.shape?:VehicleVisual.stock(m[0],m[1]),gear()).tyreWidth} мм · условный клиренс ${VehicleVisual(ownBody?.shape?:VehicleVisual.stock(m[0],m[1]),gear()).clearance} мм"}
            live.text=runCatching{val e=g.estimateVehicle(m,bodyName(),gear(),parts());val c=g.designCost(kind,m,bodyName(),parts(),gear());"${e.power} л.с.  •  ${e.consumption/10.0} л/100 км\nСебестоимость "+money(c.toLong())}.getOrElse{"Проверьте совместимость выбранных компонентов"}
            if(g.extendedCatalog){val check=DesignerReadiness.assess(g,captureDraft());readiness.text=if(check.ready)"Проект готов к разработке" else check.issues.first().message;readiness.setTextColor(getColor(if(check.ready)R.color.game_blue else R.color.game_ink))}
            result.text=runCatching{val m=models();val c=g.designCost(kind,m,bodyName(),parts(),gear());if(g.extendedCatalog){val e=g.estimateVehicle(m,bodyName(),gear(),parts());return@runCatching "Разработка прототипа: "+money(g.prototypeCost.toLong())+" / 2 мес.\nСебестоимость машины: "+money(c.toLong())+"\n"+e.power+" л.с. · "+e.mass+" кг\nКомфорт "+e.ride+"/100 · расход "+(e.consumption/10.0)+" л/100 км\nПосле разработки настройте коммерческий выпуск."};val monthly=plan.text.toString().toInt();require(monthly in 0..10000);val batch=if(mode.selectedItemPosition==1)quantity.text.toString().toInt().also{require(it in 1..1000000)}else null;val n=minOf(monthly,g.capacity,batch?:Int.MAX_VALUE);val e=g.estimateVehicle(m,bodyName(),gear(),parts());"Себестоимость: ${money(c.toLong())}\n${e.segment(price.text.toString().toInt(),g.referencePrice)} · ${e.power} л.с. · ${e.mass} кг\nСцепление ${e.grip}/100 · комфорт ${e.ride}/100\nРасход: ${e.consumption/10.0} л/100 км\nПодготовка: ${money((g.prototypeCost).toLong())} / 2 мес.\nЛицензия при создании: ${money(if("Кузов" in parts())0L else g.basicLicenceCost(m[0]))}\nПлан до $n машин/мес. · затраты ${money(n.toLong()*c)}\nВыручка при продаже всех: ${money(n.toLong()*price.text.toString().toInt())}\n${batch?.let{"Тираж $it · минимум "+(if(n>0)"${(it+n-1)/n} мес." else "—") }?:"Непрерывная серия"}\nСбыт от $100/шт.; содержание отдельно. Не прогноз продаж."}.getOrElse{it.message?:"Проверьте параметры"}}
        fun topOfContent(){
            // Category selection changes the right-hand content, not the car/name viewport.
            detailPane.first.scrollTo(0,0)
            detailPane.first.post{detailPane.first.scrollTo(0,0)}
        }
        fun show(i:Int){overview=false;selectedTab=i;recalc();topOfContent()}
        openStep={show(it)}
        fun showOverview(){overview=true;recalc();topOfContent()}
        refreshDraft={recalc()}
        fun category(title:String,action:()->Unit):TextView=tab(categoryBar,title,false,action).apply{
            gravity=android.view.Gravity.CENTER
            setPadding(dp(4),dp(5),dp(4),dp(5))
            minimumHeight=dp(44)
            if(compactGameScreen())setTextSize(14f)
            layoutParams=LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(2),dp(2),dp(2),dp(2))}
            contentDescription="Раздел: "+title
        }
        val overviewTab=category("Обзор"){showOverview()}
        val categoryNames=listOf("Кузов","Платформа","Двигатель","КПП","Ходовая","Расчёт")
        for((i,title) in categoryNames.withIndex())tabs+=category(title){show(i)}
        fun modeRefresh(){modePanel.removeAllViews();if(g.extendedCatalog)secondaryAction(modePanel,if(advanced)"Обычный режим" else "Инженерный режим"){advanced=!advanced;modeRefresh();recalc()}}
        modeRefresh()
        val listener=object:AdapterView.OnItemSelectedListener{override fun onItemSelected(p:AdapterView<*>?,v:View?,position:Int,id:Long){recalc()};override fun onNothingSelected(p:AdapterView<*>?){} }
        (choices+partChoices.filterNotNull()+finishChoices+listOfNotNull(body,tyres,suspension,gearing,rimSize,rimStyle,mode)).forEach{it.onItemSelectedListener=listener};listOf(name,price,plan,quantity).forEach{it.addTextChangedListener(object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){recalc()};override fun afterTextChanged(s:android.text.Editable?){}})};rightsRefresh()
        if(g.extendedCatalog){leave={rememberDraft();save();close()};captureActiveDraft={rememberDraft()}};button(summaryPanel,"Рассчитать"){recalc()};divider(b);val bottom=split(b);if(g.extendedCatalog){bottom.addView(modePanel,LinearLayout.LayoutParams(0,-2,1f));secondaryAction(bottom,"Сохранить черновик"){leave()}};button(bottom,"К расчёту"){show(groups.lastIndex)};val calculation=bottom.getChildAt(bottom.childCount-1);button(bottom,"Начать разработку"){if(overview||selectedTab!=groups.lastIndex){show(groups.lastIndex);return@button};if(g.extendedCatalog){val preflight=DesignerReadiness.assess(g,captureDraft());if(!preflight.ready){val issue=preflight.issues.first();show(issue.tab);require(false){issue.message}}};val n=if(mode.selectedItemPosition==1)quantity.text.toString().toInt().also{require(it in 1..1000000)}else null;val pr=price.text.toString().toInt();val pl=plan.text.toString().toInt();if(g.extendedCatalog&&models()[0] !in g.ownedBodies&&"Кузов" !in parts()){show(0);require(false){"Сначала приобретите лицензию на выбранный кузов"}};g.create(name.text.toString().trim(),kind,models(),pr,pl,bodyName(),parts(),gear(),if(g.extendedCatalog)source?.name else null);if(g.extendedCatalog)g.setVehicleDraft(null);if(n!=null)g.configureSeries(name.text.toString().trim(),pr,pl,n);save();refresh();if(g.extendedCatalog)close()else if(g.basicManufacturing)automotiveProjects()else close()}
        val launch=bottom.getChildAt(bottom.childCount-1)
        refreshNavigation={
            fun mark(v:TextView,active:Boolean){styleSectionTab(v,active)}
            mark(overviewTab,overview)
            tabs.forEachIndexed{j,v->mark(v,!overview&&j==selectedTab)}
            calculation.visibility=if(overview||selectedTab!=groups.lastIndex)View.VISIBLE else View.GONE
            launch.visibility=if(!overview&&selectedTab==groups.lastIndex)View.VISIBLE else View.GONE
        }
        recalc()
    }}
    private fun bodyCatalog(initial:Int=0){form("Выбор кузова"){b->val g=game!!
        section(b,listOf("Каталог","Собственные","Мои права"),initial){index,right->
            if(index==1){heading(right,"Собственные разработки");if(g.bodyProjects.isEmpty())label(right,"Пока нет разработок");for(p in g.bodyProjects){val row=split(right);val art=column(row,1f);art.addView(BodyPreview(this).apply{update(p.shape)},LinearLayout.LayoutParams(-1,(120*resources.displayMetrics.density).toInt()));val details=column(row,2f);heading(details,p.name);label(details,if(p.due<=g.month)"Готов" else "Осталось ${p.due-g.month} мес.");valueRow(details,"Масса","${p.shape.mass} кг");divider(right)}
                if(!g.canDevelopAny("Кузов"))button(right,"Перейти к исследованиям"){research()}else if(g.ownedBodies.isEmpty())button(right,"Приобрести основу"){bodyCatalog()}else button(right,"Создать кузов"){bodyEditor()}
            }else{heading(right,if(index==0)"Доступные основы" else "Приобретённые права");val models=g.availableModels("Кузов").filter{index==0||it in g.ownedBodies};if(models.isEmpty())label(right,"Нет приобретённых прав");for(model in models){val row=split(right);val art=column(row,1f);bodyCatalogArt(art,model);val details=column(row,1.5f);heading(details,g.partLabel("Кузов",model));label(details,if(model in g.ownedBodies)"Право приобретено" else "Право не приобретено");button(details,"Подробнее"){bodyRights(model)};divider(right)}}
            button(right,"К созданию автомобиля"){automotiveDesigner()}
        }
    }}
    private fun bodyRights(model:Int){form("Приобретение кузова"){b->val g=game!!;require(model in g.availableModels("Кузов"));val row=split(b);val left=column(row,2f);val right=column(row,1f);heading(left,g.partLabel("Кузов",model));bodyCatalogArt(left,model);heading(right,"Право использования");val cost=g.bodyRightCost(model);valueRow(right,"Платёж за право",money(cost));valueRow(right,"Использование","Повторное");label(right,if(g.basicManufacturing&&model in g.starterBlueprints)"Лицензия включает изготовление базовых деталей в мастерской. Материалы оплачиваются за каждую машину." else "Физические кузова закупаются или производятся на собственной линии.");if(model in g.ownedBodies)label(right,"Право уже приобретено")else{valueRow(right,"Остаток после покупки",money(g.cash-cost));button(right,"Купить право"){g.buyBody(model);save();refresh();bodyRights(model)}};divider(b);button(b,"К каталогу"){bodyCatalog()};if(model in g.ownedBodies)button(b,"Выбрать для автомобиля"){automotiveDesigner(model)}
    }}
    private fun bodyCatalogArt(parent:LinearLayout,model:Int){if(model<2)illustration(parent,model) else parent.addView(BodyPreview(this).apply{update(VehicleVisual.stock(model,1))},LinearLayout.LayoutParams(-1,(175*resources.displayMetrics.density).toInt()))}
    private fun bodyViews(parent:LinearLayout,preview:BodyPreview):LinearLayout {val row=split(parent);listOf("Профиль","Спереди","Сзади","Салон").forEachIndexed{i,title->button(row,title,primary=false){preview.angle=i}};return row}
    private fun bodyEditor(initialModel:Int?=null,back:(()->Unit)?=null){form("Создание кузова",freezeClock=back!=null,back=back){b->val g=game!!;val name=input(b,"Название кузова")
        val bases=g.ownedBodies.filter{g.canDevelop("Кузов",it)}.sorted();label(b,"Основа");val base=choose(b,bases.map{g.partLabel("Кузов",it)}).apply{setSelection((initialModel?.let{bases.indexOf(it)}?:-1).coerceAtLeast(0))}
        val row=split(b);val sidebar=column(row,1f);val left=column(row,2f);val right=column(row,1.6f)
        val preview=BodyPreview(this);left.addView(preview,LinearLayout.LayoutParams(-1,(230*resources.displayMetrics.density).toInt()));bodyViews(left,preview)
        val summary=TextView(this).apply{textSize=16f;setTextColor(getColor(R.color.game_ink))};left.addView(summary)
        val proportions=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};right.addView(proportions);heading(proportions,"Размеры кузова");val details=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};right.addView(details);heading(details,"Крылья, двери и крыша");val finish=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};right.addView(finish);heading(finish,"Итог");label(finish,"Проверьте геометрию, совместимость и стоимость по расчёту слева.")
        label(details,"Цвет кузова");val paintChoice=choose(details,listOf("Малахит","Синий","Красный","Серебристый","Белый","Графит"));label(details,"Фары");val lamps=choose(details,listOf("Прямоугольные","Круглые","Узкие"));label(details,"Спойлер");val spoiler=choose(details,listOf("Без спойлера","Низкий","Высокий"));label(details,"Решётка");val grille=choose(details,listOf("Горизонтальная","Вертикальная","Сетка"));label(details,"Бамперы");val bumper=choose(details,listOf("Стандартные","Усиленные","Аэродинамические"));label(details,"Материал кузова");val material=choose(details,listOf("Сталь","Лёгкие сплавы","Композитные панели"));label(details,"Салон");val cabin=choose(details,listOf("Базовый","Комфорт","Премиум"))
        val controls=mutableListOf<SeekBar>();val minima=listOf(3500,1550,1150,2250,0,0,0);val maxima=listOf(5100,2000,1950,3100,2,1,2);val defaults=listOf(4200,1690,1410,2520,0,1,0)
        fun shape():BodyShape{val v=controls.mapIndexed{i,s->s.progress+minima[i]};return BodyShape(bases[base.selectedItemPosition],v[0],v[1],v[2],v[3],v[4],2+v[5]*2,v[6],paintChoice.selectedItemPosition,lamps.selectedItemPosition,spoiler.selectedItemPosition,if(g.extendedCatalog)grille.selectedItemPosition else 0,if(g.extendedCatalog)bumper.selectedItemPosition else 0,if(g.extendedCatalog)material.selectedItemPosition else 0,if(g.extendedCatalog)cabin.selectedItemPosition else 0)}
        fun update(){if(controls.size!=7)return;val s=runCatching{shape()}.getOrNull();preview.update(s);summary.text=if(s==null)"Несогласованные размеры кузова" else "Масса: ${s.mass} кг\nИндекс сопротивления: ${s.dragIndex}\nДоработка единицы: ${money((s.extraCost).toLong())}\nРазработка: ${money((s.developmentCost).toLong())} / 3 мес.\nСовместимые платформы: "+(g.availableModels("Платформа").filter{s.fits(it)}.joinToString{g.partLabel("Платформа",it)}.ifEmpty{"Нет"})}
        for((i,title) in listOf("Длина, мм","Ширина, мм","Высота, мм","Колёсная база, мм","Крылья","Двери","Форма крыши").withIndex()){
            val panel=if(i<4)proportions else details;val text=TextView(this).apply{setTextColor(getColor(R.color.game_ink))};panel.addView(text);val seek=SeekBar(this).apply{max=maxima[i]-minima[i];progress=defaults[i]-minima[i]};controls+=seek;panel.addView(seek)
            fun caption(v:Int){text.text="$title: "+if(i==5)"${2+v*2}" else "$v"};caption(defaults[i]);seek.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(s:SeekBar,value:Int,fromUser:Boolean){caption(value+minima[i]);update()};override fun onStartTrackingTouch(s:SeekBar){};override fun onStopTrackingTouch(s:SeekBar){}})
        }
        val styleListener=object:android.widget.AdapterView.OnItemSelectedListener{override fun onItemSelected(p:AdapterView<*>?,v:View?,position:Int,id:Long){update()};override fun onNothingSelected(p:AdapterView<*>?){} };listOf(paintChoice,lamps,spoiler,grille,bumper,material,cabin).forEach{it.onItemSelectedListener=styleListener};base.onItemSelectedListener=object:android.widget.AdapterView.OnItemSelectedListener{override fun onItemSelected(p:android.widget.AdapterView<*>?,v:View?,position:Int,id:Long){val d=VehicleVisual.stock(bases[position],1);val values=listOf(d.length,d.width,d.height,d.wheelbase,d.wings,(d.doors-2)/2,d.roof);controls.forEachIndexed{i,v->v.progress=values[i]-minima[i]};update()};override fun onNothingSelected(p:android.widget.AdapterView<*>?){}}
        val panels=listOf(proportions,details,finish);val tabs=mutableListOf<TextView>();fun select(index:Int){panels.forEachIndexed{i,v->v.visibility=if(i==index)View.VISIBLE else View.GONE};tabs.forEachIndexed{i,v->v.setBackgroundColor(if(i==index)Color.rgb(217,232,226) else Color.TRANSPARENT)}}
        listOf("Размеры и пропорции","Крылья, двери и крыша","Итог").forEachIndexed{i,title->tabs+=tab(sidebar,title,i==0){select(i)}};select(0);update();divider(b);val actions=split(b);button(actions,if(back!=null)"К автомобилю" else "К каталогу"){if(back!=null)back()else bodyCatalog(1)};button(actions,"Начать разработку"){g.developBody(name.text.toString().trim(),shape());save();refresh();if(back!=null)back()else bodyCatalog(1)}
    }}
    private fun componentCatalog(){form("Компоненты и линии"){b->val g=game!!
        if(!g.canDevelopAny())button(b,"Исследования"){research()} else button(b,"Новый компонент"){componentEditor()}
        if(g.extendedCatalog&&g.componentLines.any{it.engine!=null&&it.due<=g.month})button(b,"Лицензирование двигателей"){technologyLicensingScreen()}
        if(g.extendedCatalog&&g.engineDesignModels.any{g.canDevelop("Двигатель",it)})button(b,"Конструктор двигателя"){engineEditor()}
        if(g.extendedCatalog&&g.availableModels("Трансмиссия").any{g.canDevelop("Трансмиссия",it)})button(b,"Конструктор трансмиссии"){transmissionEditor()}
        for(l in g.componentLines){label(b,"${l.name} · ${l.role} · "+if(l.due>g.month)"Ввод через ${l.due-g.month} мес." else "Склад ${g.inventory(l.id)}, продано ${l.sold}");l.engine?.let{label(b,"${it.displacement} см³ · ${it.power} л.с. · ${it.torque} Н·м · надёжность ${it.reliability}/100");button(b,"Осмотреть двигатель"){engineInspection(l)}};l.transmission?.let{d->label(b,"${d.type.title} · ${d.torqueLimit} Н·м · ${d.reliability}/100");button(b,"Осмотреть трансмиссию"){form(l.name){x->x.addView(TransmissionPreview(this).apply{update(d)},LinearLayout.LayoutParams(-1,(240*resources.displayMetrics.density).toInt()));label(x,"${d.type.title} · ${d.torqueLimit} Н·м · ${d.ratios.joinToString { String.format(java.util.Locale.US,"%.2f",it) }}");button(x,"К компонентам"){componentCatalog()}}}};val price=input(b,"Цена (USD)",l.price.toString(),true);val plan=input(b,"План (до 20)",l.plan.toString(),true);button(b,"Применить"){g.configureComponent(l.name,price.text.toString().toInt(),plan.text.toString().toInt());save();refresh();componentCatalog()}}
    }}
    private fun technologyLicensingScreen(){form("Лицензирование двигателей",freezeClock=true){b->
        val g=game!!;label(b,"Предложите право изготовлять собственный двигатель для будущих моделей независимых производителей. Оплата за каждый фактически изготовленный по лицензии двигатель. Принятые условия сохраняются для конкретной модели.")
        for(l in g.componentLines.filter{it.engine!=null&&it.due<=g.month}){
            heading(b,l.name);valueRow(b,"Семейство",g.partLabel(l.role,l.model));valueRow(b,"Себестоимость двигателя",money(l.unitCost.toLong()))
            val fee=input(b,"Роялти за двигатель (USD), пусто — закрыть предложение",g.technologyRoyalty(l.name)?.toString()?:"",true,true)
            button(b,"Сохранить предложение"){g.setTechnologyRoyalty(l.name,fee.text.toString().trim().takeIf{it.isNotEmpty()}?.toInt());save();refresh();technologyLicensingScreen()}
            val deals=g.technologyLicenses().filter{it.component==l.name}
            valueRow(b,"Изготовлено по лицензии",deals.sumOf{it.units}.toString());valueRow(b,"Получено роялти",money(deals.sumOf{it.revenue}))
            for(d in deals){heading(b,d.model);label(b,d.company);valueRow(b,"Роялти / двигатель",money(d.royalty.toLong()));valueRow(b,"Изготовлено",d.units.toString());valueRow(b,"Получено",money(d.revenue))}
            divider(b)
        }
        button(b,"К компонентам",primary=false){componentCatalog()}
    }}
    private fun platformEditor(initialModel:Int?=null,initialWheelbase:Int?=null,back:(()->Unit)?=null){form("Конструктор платформы",freezeClock=back!=null,back=back){b->
        val g=game!!;val row=split(b);val left=column(row,1f);val right=column(row,1f);heading(left,"Геометрия и конструкция")
        val ids=g.availableModels("Платформа").filter{g.canDevelop("Платформа",it)};require(ids.isNotEmpty());val name=input(left,"Название платформы");label(left,"Семейство");val family=choose(left,ids.map{g.partLabel("Платформа",it)}).apply{setSelection((initialModel?.let{ids.indexOf(it)}?:-1).coerceAtLeast(0))}
        val wheelbase=input(left,"Колёсная база, мм",(initialWheelbase?:listOf(2500,2700,2900)[ids[family.selectedItemPosition]]).toString(),true)
        label(left,"Жёсткость конструкции");val rigidity=choose(left,listOf("Лёгкая","Сбалансированная","Усиленная")).apply{setSelection(1)}
        label(left,"Виброизоляция");val isolation=choose(left,listOf("Базовая","Сбалансированная","Повышенная")).apply{setSelection(1)}
        label(left,"Материалы");val material=choose(left,listOf("Сталь","Облегчённая конструкция"))
        heading(right,"Расчёт платформы");val info=designText("",multiline=true);right.addView(info);val price=input(right,"Цена продажи (USD)","900",true);val plan=input(right,"План выпуска","10",true)
        fun design()=PlatformDesign(wheelbase.text.toString().toInt(),rigidity.selectedItemPosition,isolation.selectedItemPosition,material.selectedItemPosition==1)
        fun update(){info.text=runCatching{val d=design();g.validatePlatform(ids[family.selectedItemPosition],d);"Масса относительно стандартной: ${d.massDelta} кг\nСцепление: ${d.gripDelta} п. · комфорт: ${d.rideDelta} п.\nСебестоимость: "+money(d.unitCost.toLong())+"\nРазработка: "+money(d.investment)+" · "+d.months+" мес."}.getOrElse{it.message?:"Проверьте параметры"}}
        val listener=object:AdapterView.OnItemSelectedListener{override fun onItemSelected(p:AdapterView<*>?,v:View?,position:Int,id:Long){update()};override fun onNothingSelected(p:AdapterView<*>?){} };listOf(family,rigidity,isolation,material).forEach{it.onItemSelectedListener=listener}
        wheelbase.addTextChangedListener(object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){update()};override fun afterTextChanged(s:android.text.Editable?){}});update()
        label(right,"Колёсная база должна соответствовать кузову. Масса, жёсткость и изоляция влияют на характеристики автомобиля. Это игровые инженерные оценки.")
        button(right,"Начать разработку"){g.developPlatform(name.text.toString().trim(),ids[family.selectedItemPosition],design(),price.text.toString().toInt(),plan.text.toString().toInt());save();refresh();if(back!=null)back()else componentCatalog()}
        if(back!=null)button(right,"К автомобилю"){back()}
    }}
    private fun componentEditor(initial:Pair<String,Int>?=null,back:(()->Unit)?=null){form("Новый компонент",freezeClock=back!=null,back=back){b->val g=game!!;val name=input(b,"Название");val options=g.roles("Автомобиль").flatMap{r->g.availableModels(r).filter{g.canDevelop(r,it)}.map{m->r to m}};require(options.isNotEmpty());label(b,"Освоенная технология");val option=choose(b,options.map{(r,m)->r+" · "+g.parts("Автомобиль",g.roles("Автомобиль").map{if(it==r)m else 0}).first{it.role==r}.model}).apply{setSelection((initial?.let{options.indexOf(it)}?:-1).coerceAtLeast(0))};val price=input(b,"Цена продажи (USD)","900",true);val plan=input(b,"План выпуска","10",true);label(b,"Разработка и линия: 30 000 USD / 4 мес. Мощность 20 в месяц, расходы 400 USD в месяц. Сырьё включено в расчётную себестоимость.");button(b,"Начать проект"){g.developComponent(name.text.toString(),options[option.selectedItemPosition].first,options[option.selectedItemPosition].second,price.text.toString().toInt(),plan.text.toString().toInt());save();refresh();if(back!=null)back()else componentCatalog()}}}
    private fun stockEngine(model:Int)=when(model){1->EngineDesign(bore=86,stroke=86);2->EngineDesign(bore=83,stroke=83,turbo=true);3->EngineDesign(bore=85,stroke=85,compression=180,rpm=4000,turbo=true,fuel=EngineFuel.DIESEL);4->EngineDesign(bore=86,stroke=86,layout=EngineLayout.V8);5->EngineDesign(bore=90,stroke=90,layout=EngineLayout.V8,turbo=true);else->EngineDesign()}
    private fun stockTransmission(model:Int)=when(model){1->TransmissionDesign(gears=5);2->TransmissionDesign(type=TransmissionType.AUTOMATIC);3->TransmissionDesign(gears=6);4->TransmissionDesign(torqueLimit=600);else->TransmissionDesign()}
    private fun transmissionEditor(initialModel:Int?=null,back:(()->Unit)?=null){form("Конструктор трансмиссии",freezeClock=back!=null,back=back){b->val g=game!!;val row=split(b);val left=column(row,1.3f);val center=column(row,1.7f);val right=column(row,1.2f);val name=input(left,"Название");val ids=g.availableModels("Трансмиссия").filter{g.canDevelop("Трансмиссия",it)};require(ids.isNotEmpty());label(left,"Семейство");val family=choose(left,ids.map{g.partLabel("Трансмиссия",it)}).apply{setSelection((initialModel?.let{ids.indexOf(it)}?:-1).coerceAtLeast(0))};val types=TransmissionType.entries.filter{it.technique?.let{t->g.techniqueReady(t)}?:true};label(left,"Тип");val type=choose(left,types.map{it.title});label(left,"Количество передач (CVT: только диапазон)");val gears=choose(left,listOf("4","5","6"));label(left,"Первая передача ×100");val first=input(left,"Первая передача","350",true);label(left,"Последняя передача ×100");val last=input(left,"Последняя передача","100",true);label(left,"Главная пара ×100");val finalDrive=input(left,"Главная пара","390",true);label(left,"Допустимый момент, Н·м");val torque=input(left,"Момент","220",true);val preview=TransmissionPreview(this);center.addView(preview,LinearLayout.LayoutParams(-1,(240*resources.displayMetrics.density).toInt()));val result=designText("",multiline=true);right.addView(result);val price=input(right,"Цена USD","1000",true);val plan=input(right,"План выпуска","10",true)
        fun design()=TransmissionDesign(types[type.selectedItemPosition],if(types[type.selectedItemPosition]==TransmissionType.CVT)4 else gears.selectedItemPosition+4,first.text.toString().toInt(),last.text.toString().toInt(),finalDrive.text.toString().toInt(),torque.text.toString().toInt())
        fun update(){val d=runCatching{design()}.getOrNull();preview.update(d);result.text=runCatching{val x=design();g.validateTransmission(ids[family.selectedItemPosition],x);"${x.type.title} · ${x.torqueLimit} Н·м\n${x.ratios.joinToString { String.format(java.util.Locale.US,"%.2f",it) }}\nНадёжность ${x.reliability}/100\nСебестоимость ${money(x.unitCost.toLong())}\nРазработка ${money(x.investment)} / ${x.months} мес."}.getOrElse{it.message?:"Проверьте параметры"}}
        val watcher=object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){update()};override fun afterTextChanged(s:android.text.Editable?){}};listOf(first,last,finalDrive,torque).forEach{it.addTextChangedListener(watcher)};val listener=object:AdapterView.OnItemSelectedListener{override fun onItemSelected(p:AdapterView<*>?,v:View?,position:Int,id:Long){update()};override fun onNothingSelected(p:AdapterView<*>?){} };listOf(family,type,gears).forEach{it.onItemSelectedListener=listener};update();button(right,"Начать разработку"){g.developTransmission(name.text.toString(),ids[family.selectedItemPosition],design(),price.text.toString().toInt(),plan.text.toString().toInt());save();refresh();if(back!=null)back()else componentCatalog()}
    }}
    private fun engineEditor(initialModel:Int?=null,back:(()->Unit)?=null){form("Конструктор двигателя",freezeClock=true,back=back,pinFooter=true){b->val g=game!!;val row=split(b);val left=column(row,1.1f);val center=column(row,1.8f);val right=column(row,1.1f);heading(left,"Конструкция двигателя");val name=input(left,"Название двигателя",persistentLabel=true);val ids=g.engineDesignModels.filter{g.canDevelop("Двигатель",it)};require(ids.isNotEmpty());label(left,"Семейство совместимости");val family=choose(left,ids.map{when(it){0->"1.0–1.6 л · атмосферный";1->"1.6–2.3 л · атмосферный";2->"1.4–2.4 л · Turbo";3->"1.6–2.4 л · турбодизель";4->"2.3–7.0 л · атмосферный";else->"2.4–7.0 л · Turbo"}}).apply{setSelection((initialModel?.let{ids.indexOf(it)}?:-1).coerceAtLeast(0))};val detail=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;visibility=View.GONE};var detailed=false;val detailButton=flatButton("Точная настройка").apply{minimumHeight=(48*resources.displayMetrics.density).toInt();left.addView(this,LinearLayout.LayoutParams(-1,-2))};val layouts=EngineLayout.entries.filter{it.technique?.let{t->g.techniqueReady(t)}?:true};label(left,"Компоновка");val layout=choose(left,layouts.map{it.name});label(left,"Наддув");val boost=choose(left,if(g.techniqueReady(EngineTechnique.TURBO))listOf("Атмосферный","Turbo")else listOf("Атмосферный"));val cams=CamLayout.entries.filter{it.technique?.let{t->g.techniqueReady(t)}?:true};label(detail,"ГРМ");val cam=choose(detail,cams.map{it.title});val vvt=choose(detail,if(g.techniqueReady(EngineTechnique.VVT))listOf("Фиксированные фазы","VVT")else listOf("Фиксированные фазы"));val pressures=if(g.techniqueReady(EngineTechnique.BOOST_CONTROL))listOf(60,30,90,120)else listOf(60);label(detail,"Давление наддува, кПа");val pressure=choose(detail,pressures.map{it.toString()});val bore=input(left,"Диаметр цилиндра / радиус ротора, мм","75",true,true);val stroke=input(left,"Ход поршня / ширина ротора, мм","74",true,true);val compression=input(detail,"Степень сжатия ×10","90",true,true);val rpm=input(left,"Обороты мощности, об/мин","5500",true,true);label(detail,"Клапаны на цилиндр");val valves=choose(detail,if(g.techniqueReady(EngineTechnique.MULTIVALVE))listOf("2","4")else listOf("2"));label(detail,"Подача топлива");val injection=choose(detail,listOf("Карбюратор / ТНВД","EFI / Common Rail"));label(detail,"Электронный впрыск требует соответствующего исследования. Для R2 ГРМ не применяется.");left.removeView(detailButton);left.addView(detailButton);left.addView(detail);heading(right,"Характеристики и выпуск");val price=input(right,"Цена продажи (USD)","1300",true,true);val plan=input(right,"План выпуска","10",true,true);label(right,"Двигатели будут выпускаться после завершения разработки.");val result=designText("",multiline=true);right.addView(result)
        heading(center,"Модель двигателя");val preview=EnginePreview(this);center.addView(preview,LinearLayout.LayoutParams(-1,(240*resources.displayMetrics.density).toInt()));val modes=split(center);button(modes,"Внешний вид"){preview.cutaway=false};button(modes,"Разрез"){preview.cutaway=true};val crankLabel=designText("Поворот вала");center.addView(crankLabel);val crank=SeekBar(this).apply{max=1080;contentDescription="Угол вала"};center.addView(crank);crank.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(s:SeekBar?,p:Int,user:Boolean){preview.phase=p.toDouble()};override fun onStartTrackingTouch(s:SeekBar?){};override fun onStopTrackingTouch(s:SeekBar?){} })
        fun design()=EngineDesign(bore.text.toString().toInt(),stroke.text.toString().toInt(),compression.text.toString().toInt(),rpm.text.toString().toInt(),if(valves.selectedItemPosition==0)2 else 4,injection.selectedItemPosition==1,layouts[layout.selectedItemPosition],boost.selectedItemPosition==1,cams[cam.selectedItemPosition],vvt.selectedItemPosition==1,if(boost.selectedItemPosition==1)pressures[pressure.selectedItemPosition] else 60,if(ids[family.selectedItemPosition]==3)EngineFuel.DIESEL else EngineFuel.GASOLINE)
        fun current():EngineDesign=design().also{g.validateEngine(ids[family.selectedItemPosition],it)}
        val dyno=EngineDynoView(this);center.addView(dyno,LinearLayout.LayoutParams(-1,(150*resources.displayMetrics.density).toInt()))
        fun update(){val d=runCatching{design()}.getOrNull();preview.update(d);dyno.update(d);result.text=runCatching{val d=current();"Объём: ${d.displacement} см³\nМощность: ${d.power} л.с.\nМомент: ${d.torque} Н·м\nВлияние на расход автомобиля: ${d.consumptionDelta/10.0} л/100 км\nНадёжность: ${d.reliability}/100\nСебестоимость: ${money(d.unitCost.toLong())}\nРазработка: ${money(d.investment)} / ${d.months} мес."}.getOrElse{it.message?:"Проверьте параметры"}}
        fun showDetails(){
            detail.visibility=if(detailed)View.VISIBLE else View.GONE
            modes.visibility=detail.visibility;crank.visibility=detail.visibility;crankLabel.visibility=detail.visibility;dyno.visibility=detail.visibility
            detailButton.text=if(detailed)"Скрыть точную настройку" else "Точная настройка"
        }
        detailButton.setOnClickListener{detailed=!detailed;showDetails()}
        fun applyGeometry(d:EngineDesign){
            layout.setSelection(layouts.indexOf(d.layout));boost.setSelection(if(d.turbo)1 else 0)
            cam.setSelection(cams.indexOf(d.cam));vvt.setSelection(if(d.vvt)1 else 0);pressure.setSelection(pressures.indexOf(d.boostKpa))
            valves.setSelection(if(d.valves==4)1 else 0);injection.setSelection(if(d.injection)1 else 0)
            bore.setText(d.bore.toString());stroke.setText(d.stroke.toString());compression.setText(d.compression.toString());rpm.setText(d.rpm.toString())
            update()
        }
        val initialGeometry=EngineStartingPoint.design(g,ids[family.selectedItemPosition.coerceIn(0,ids.lastIndex)])
        initialGeometry?.let{applyGeometry(it)}
        label(left,"Характер двигателя определяется вашими настройками. При смене семейства проверьте совместимость.")
        val watcher=object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){update()};override fun afterTextChanged(s:android.text.Editable?){} }
        listOf(bore,stroke,compression,rpm).forEach{it.addTextChangedListener(watcher)}
        val listener=object:AdapterView.OnItemSelectedListener{override fun onItemSelected(p:AdapterView<*>?,v:View?,position:Int,id:Long){update()};override fun onNothingSelected(p:AdapterView<*>?){} }
        listOf(family,valves,injection,layout,boost,cam,vvt,pressure).forEach{it.onItemSelectedListener=listener}
        showDetails();update()
        label(detail,"Высокооборотная ЦПГ для бензиновых поршневых двигателей. Дизель: 14–22:1, 2500–5000 об/мин. R2: размеры ротора, без ГРМ. Характеристики — игровые оценки.")
        val bottom=split(b);button(bottom,if(back!=null)"К автомобилю" else "Назад"){if(back!=null)back()else componentCatalog()}
        button(bottom,"Начать разработку"){g.developEngine(name.text.toString().trim(),ids[family.selectedItemPosition],current(),price.text.toString().toInt(),plan.text.toString().toInt());save();refresh();if(back!=null)back()else componentCatalog()}
    }}
    private fun engineInspection(line:ComponentLine){form(line.name){b->val d=requireNotNull(line.engine);val p=EnginePreview(this);b.addView(p,LinearLayout.LayoutParams(-1,(340*resources.displayMetrics.density).toInt()));p.update(d);val modes=split(b);button(modes,"Внешний вид"){p.cutaway=false};button(modes,"Разрез"){p.cutaway=true};label(b,"Поворот вала");val shaft=SeekBar(this).apply{max=if(d.rotary)1080 else 360;contentDescription="Угол вала"};b.addView(shaft);shaft.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(s:SeekBar?,v:Int,user:Boolean){p.phase=v.toDouble()};override fun onStartTrackingTouch(s:SeekBar?){};override fun onStopTrackingTouch(s:SeekBar?){} });label(b,"${d.layout.name} · ${EngineVisual(d).valveLabel} · ${EngineVisual(d).fuelLabel} · ${d.cam.title}${if(d.vvt)" · VVT" else ""}${if(d.turbo)" · ${d.boostKpa} кПа" else ""} · ${d.displacement} см³ · ${d.power} л.с. · ${d.torque} Н·м");val dyno=EngineDynoView(this);b.addView(dyno,LinearLayout.LayoutParams(-1,(150*resources.displayMetrics.density).toInt()));dyno.update(d);button(b,"К компонентам"){componentCatalog()}}}
    private fun factory(){val g=game!!;if(g.historical){if(simpleCompanyMenus(g))automotiveProduction()else facilityNetwork()}else productionPlans()}
    private fun facilityNetwork(){form("Заводы"){b->val g=game!!
        val header=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=android.view.Gravity.CENTER_VERTICAL};b.addView(header)
        header.addView(TextView(this).apply{text="${g.date}  •  ${money((g.cash).toLong())}";textSize=16f;setTextColor(getColor(R.color.game_ink))},LinearLayout.LayoutParams(0,-2,3f))
        button(header,"+ Новый объект"){facilityEditor()}
        val split=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;setPadding(0,12,0,0)};b.addView(split)
        val sidebar=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};split.addView(sidebar,LinearLayout.LayoutParams(0,-2,1f))
        fun tab(name:String,active:Boolean=false,action:()->Unit){sidebar.addView(TextView(this).apply{text=name;textSize=14f;setTextColor(getColor(if(active)R.color.game_blue else R.color.game_ink));setPadding(10,12,8,12);if(active)setBackgroundColor(Color.rgb(217,232,226));isClickable=true;isFocusable=true;setOnClickListener{safe(action)}})}
        tab("Все предприятия",true){facilityNetwork()};tab("Строительство"){facilityEditor()};tab("Планы выпуска"){if(g.extendedCatalog)automotiveProduction(true)else productionPlans()};tab("Склады и сбыт"){dealer()};tab("Компоненты"){componentCatalog()}
        val content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(12,0,0,0)};split.addView(View(this).apply{setBackgroundColor(Color.rgb(197,209,213))},LinearLayout.LayoutParams(1,-1));split.addView(content,LinearLayout.LayoutParams(0,-2,3f))
        label(content,"Мощность сборочной сети");content.addView(TextView(this).apply{text=(g.lastAssemblyOutput?.let{"$it / "}?:"")+"${g.capacity} машин в месяц";textSize=22f;setTextColor(getColor(R.color.game_ink));setTypeface(null,android.graphics.Typeface.BOLD)})
        g.lastAssemblyOutput?.let{n->content.addView(ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=g.capacity;progress=n;contentDescription="Фактический выпуск $n из ${g.capacity}"},LinearLayout.LayoutParams(-1,12))}
        label(content,"Сбыт: до ${g.dealerCapacity} машин в месяц");if(g.extendedCatalog){valueRow(content,"Сборка с учётом штата","${g.staffedAssemblyCapacity} / мес.");valueRow(content,"Сбыт с учётом штата","${g.staffedDealerCapacity} / мес.")}
        fun row(name:String,cap:String,state:String,heading:Boolean=false){val line=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;setPadding(0,8,0,8)};content.addView(line);for((i,value) in listOf(name,cap,state).withIndex()){line.addView(TextView(this).apply{text=value;textSize=if(heading)12f else 14f;setTextColor(getColor(if(heading)R.color.game_muted else if(i==2)R.color.game_blue else R.color.game_ink));if(i==0&&!heading)setTypeface(null,android.graphics.Typeface.BOLD)},LinearLayout.LayoutParams(0,-2,if(i==0)2f else 1f))};content.addView(View(this).apply{setBackgroundColor(Color.rgb(197,209,213))},LinearLayout.LayoutParams(-1,1))}
        row("Предприятие","Мощность","Состояние",true);row("Мастерская · "+g.territoryName(g.home),(g.siteOutput("Мастерская")?.let{"$it / "}?:"")+"10 / мес.","Введена");row("Первый автосалон · "+g.territoryName(g.home),"10 / мес.","Введён")
        for(f in g.facilityProjects){
            row(f.name+" · "+f.kind.title+" · "+g.territoryName(f.country),if(f.due<=g.month)(g.siteOutput(f.name)?.let{"$it / "}?:"")+"${f.units} / мес." else "—",if(f.due<=g.month)f.expansionDue?.let{"Расширение: ${it-g.month} мес."}?:"Введён" else "${f.due-g.month} мес.")
            if(g.extendedCatalog&&f.due<=g.month){
                label(content,"Содержание: "+money(f.runningCost.toLong())+"/мес. · зарплаты включены: "+money(f.payroll))
                label(content,"Персонал: ${f.staff} / ${f.units} · мощность с учётом штата: ${f.staffedUnits} / мес.")
                button(content,"Управление персоналом · "+(if(f.staffTarget==null)"авто" else "вручную")){staffEditor(f.name)}
                if(f.trained)label(content,"Квалификация: +25% производительность штата, в пределах оборудования")
                else if(f.trainingDue!=null)label(content,"Обучение: осталось ${f.trainingDue-g.month} мес.")
                else button(content,"Обучить персонал · "+money(f.trainingCost)){AlertDialog.Builder(this).setTitle("Обучение персонала").setMessage("Инвестиция "+money(f.trainingCost)+" · "+f.trainingMonths+" мес. После завершения +25% производительность штатной единицы, без превышения мощности оборудования.").setNegativeButton("Отмена",null).setPositiveButton("Инвестировать"){_,_->safe{g.trainFacility(f.name);save();refresh();facilityNetwork()}}.show()}
                if(f.kind==FacilityKind.ASSEMBLY){
                    if(f.modernized)label(content,"Модернизация: экономия "+money(f.assemblySaving.toLong())+"/машину")
                    else if(f.modernizationDue!=null)label(content,"Модернизация: осталось ${f.modernizationDue-g.month} мес.")
                    else button(content,"Модернизировать · "+money(f.modernizationCost)){AlertDialog.Builder(this).setTitle("Модернизация линии").setMessage("Инвестиция "+money(f.modernizationCost)+" · "+f.modernizationMonths+" мес. После ввода экономия $100 на сборке каждой машины. Текущий выпуск продолжается.").setNegativeButton("Отмена",null).setPositiveButton("Инвестировать"){_,_->safe{g.modernizeFacility(f.name);save();refresh();facilityNetwork()}}.show()}
                }
                if(f.expansionDue==null)button(content,"Расширить · +10 / мес. · "+money(f.expansionCost)){
                    AlertDialog.Builder(this).setTitle("Расширить "+f.name+"?").setMessage("Инвестиция "+money(f.expansionCost)+" · "+f.expansionMonths+" мес.\nДополнительное содержание: "+money(f.expansionOverhead.toLong())+"/мес. после ввода. Текущие мощности продолжат работу.").setNegativeButton("Отмена",null).setPositiveButton("Инвестировать"){_,_->safe{g.expandFacility(f.name);save();refresh();facilityNetwork()}}.show()
                }
            }
        }
        if(g.extendedCatalog){label(content,if(g.regionalLogistics)"Выпуск и раздельные склады предприятий" else "Выпуск по предприятиям · общий склад компании");button(content,"Назначить производство"){siteEditor()};button(content,"Склады и перевозки",primary=false){logisticsEditor()}}else label(content,"Снимок на момент открытия. Сборка объединена; дилерские запасы разделены по рынкам.");button(content,"Обновить",primary=false){facilityNetwork()}
    }}
    private fun staffEditor(name:String){form("Персонал"){b->val g=game!!;val f=g.facilityProjects.first{it.name==name}
        heading(b,f.name);valueRow(b,"Мощность оборудования",f.units.toString()+"/мес.")
        valueRow(b,"Штат",f.staff.toString()+" / "+f.units);valueRow(b,"Месячный фонд зарплат",money(f.payroll));valueRow(b,"Общее содержание",money(f.runningCost.toLong()))
        label(b,"Условные единицы персонала. Базовая производительность — одна машина в месяц на единицу; обучение повышает её на 25%. Фонд зарплат входит в содержание, не списывается повторно. Настройка действует со следующего расчётного месяца.")
        val n=input(b,"Численность штата",f.staff.toString(),true)
        val preview=designText("");b.addView(preview)
        fun update(){preview.text=runCatching{val count=n.text.toString().toInt();require(count in 0..f.units);val next=f.copy(staffTarget=count);"Мощность ${next.staffedUnits} / мес. · зарплаты "+money(next.payroll)+" · содержание "+money(next.runningCost.toLong())}.getOrElse{"Допустимый штат: 0–${f.units}"}}
        n.addTextChangedListener(object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){update()};override fun afterTextChanged(s:android.text.Editable?){}});update()
        button(b,"Установить штат"){g.configureStaff(name,n.text.toString().toInt());save();refresh();staffEditor(name)}
        button(b,"Автоматически комплектовать штат"){g.configureStaff(name,null);save();refresh();staffEditor(name)}
        button(b,"К предприятиям"){facilityNetwork()}
    }}
    private fun logisticsEditor(){form("Склады и перевозки"){b->val g=game!!
        if(!g.regionalLogistics){label(b,"Раздельные склады: новые заводы получают детали только после доставки. Готовые автомобили отправляются обратно на центральный склад для продажи. Активация необратима для этой кампании.");button(b,"Включить раздельные склады"){AlertDialog.Builder(this).setTitle("Включить логистику?").setMessage("Старые запасы останутся на центральном складе. Заводам понадобится доставка деталей.").setNegativeButton("Отмена",null).setPositiveButton("Включить"){_,_->safe{g.enableRegionalLogistics();save();refresh();logisticsEditor()}}.show()}}
        else{button(b,if(g.autoLogistics)"Автопополнение: включено" else "Автопополнение: выключено"){g.setAutoLogistics(!g.autoLogistics);save();refresh();logisticsEditor()};label(b,"Автопополнение работает для моделей, закреплённых за заводом. Учитывает запасы и грузы в пути; использует бюджет компании.");button(b,if(g.automaticFinishedFreight)"Автосбор готовых машин: включён" else "Автосбор готовых машин: выключен"){g.setAutomaticFinishedFreight(!g.automaticFinishedFreight);save();refresh();logisticsEditor()};label(b,"При включении остатки готовых машин отправляются на центральный склад за счёт бюджета после снабжения заводов. Перевозки занимают обычное время. Отключение не отменяет грузы в пути.");button(b,if(g.directDealerSupply)"Прямые местные поставки: включены" else "Прямые местные поставки: выключены"){g.setDirectDealerSupply(!g.directDealerSupply);save();refresh();logisticsEditor()};label(b,"Завод снабжает работающие салоны в своей стране до общей месячной мощности и целевого запаса, с учётом спроса и лимита продаж. Местная перевозка оплачивается, поступление в том же расчётном месяце. Остатки возвращаются на центральный склад только при включённом автосборе.");if(g.home!=Country.LOCAL){button(b,if(g.internationalDealerSupply)"Прямые международные поставки: включены" else "Прямые международные поставки: выключены"){g.setInternationalDealerSupply(!g.internationalDealerSupply);save();refresh();logisticsEditor()};label(b,"Региональные заводы отправляют готовые машины напрямую в другие страны с действующей дилерской сетью. Срок и тариф определяются маршрутом; учитываются запас и оплаченные партии в пути. Местные поставки имеют приоритет, если включены. Отключение не отменяет грузы.")};val sites=g.assemblySites.map{it.name};val goods=g.logisticsGoods();fun title(id:String)=g.catalogLabel(id).removePrefix("model:").removePrefix("own:")
            for(site in sites){heading(b,site);val stock=goods.filter{g.siteInventory(site,it)>0};if(stock.isEmpty())label(b,"Пусто");for(id in stock)label(b,title(id)+" · "+g.siteInventory(site,id))}
            heading(b,"В пути");if(g.inTransit.isEmpty())label(b,"Нет грузов");for(x in g.inTransit)label(b,"${x.from} → ${x.to} · ${title(x.id)} × ${x.quantity} · ${maxOf(0,x.due-g.month)} мес.")
            heading(b,"Грузы к дилерам");if(g.dealerInTransit.isEmpty())label(b,"Нет грузов");for(x in g.dealerInTransit)label(b,"${x.from} → ${g.territoryName(x.country)} · ${x.model} × ${x.quantity} · "+if(x.due<=g.month)"ожидает разгрузки" else "${x.due-g.month} мес.")
            if(sites.size>1&&goods.isNotEmpty()){heading(b,"Новая перевозка");label(b,"Откуда");val from=choose(b,sites);label(b,"Куда");val to=choose(b,sites).apply{setSelection(1)};label(b,"Груз");val item=choose(b,goods.map{title(it)});val qty=input(b,"Количество","10",true);val info=designText("",multiline=true);b.addView(info)
                fun update(){info.text=runCatching{val a=sites[from.selectedItemPosition];val z=sites[to.selectedItemPosition];val r=g.route(a,z);val n=qty.text.toString().toInt();"На складе ${g.siteInventory(a,goods[item.selectedItemPosition])} · ${r.first} мес. · ${money(n.toLong()*r.second)}"}.getOrElse{"Выберите разные склады и количество"}}
                val listener=object:AdapterView.OnItemSelectedListener{override fun onItemSelected(p:AdapterView<*>?,v:View?,position:Int,id:Long){update()};override fun onNothingSelected(p:AdapterView<*>?){} };listOf(from,to,item).forEach{it.onItemSelectedListener=listener};qty.addTextChangedListener(object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){update()};override fun afterTextChanged(s:android.text.Editable?){}});update();button(b,"Отправить груз"){g.dispatch(sites[from.selectedItemPosition],sites[to.selectedItemPosition],goods[item.selectedItemPosition],qty.text.toString().toInt());save();refresh();logisticsEditor()}}
        };button(b,"К предприятиям"){facilityNetwork()}
    }}
    private fun siteEditor(){form("Назначение производства"){b->val g=game!!;val sites=g.assemblySites;val names=listOf("Автоматически")+sites.map{it.name+" · "+g.territoryName(it.country)};for(p in g.projects){label(b,p.name+" · план ${p.plan}/мес.");val select=choose(b,names);select.setSelection(sites.indexOfFirst{it.name==g.assignedSite(p.name)}+1);button(b,"Применить для ${p.name}"){g.assignSite(p.name,sites.getOrNull(select.selectedItemPosition-1)?.name);save();refresh();siteEditor()}};if(g.projects.isEmpty())label(b,"Сначала создайте проект автомобиля");label(b,"При назначении завод не передаёт остаток плана другим площадкам. В режиме раздельных складов завод потребляет только доставленные детали.")}}
    private fun facilityEditor(initial:Country?=null){form("Строительство"){b->val g=game!!;label(b,"Доступные средства: ${money((g.cash).toLong())}");val name=input(b,"Название объекта");val kinds=FacilityKind.entries;val selection=choose(b,kinds.map{it.title});val countries=if(g.home==Country.LOCAL)listOf(g.home)else g.marketCountries();label(b,if(g.extendedCatalog)"Страна объекта · зарубежная сборка с логистическими затратами" else "Страна объекта (зарубежные — только автосалоны)");val country=choose(b,countries.map{g.territoryName(it)}).apply{setSelection(countries.indexOf(initial?:g.home).coerceAtLeast(0))};if(initial!=null&&initial!=g.home)selection.setSelection(1);for(k in kinds)label(b,"${k.title}: +${k.units} машин/мес. · ${money((k.investment).toLong())} · ${k.months} мес. · содержание ${money(k.overhead.toLong())}/мес.");button(b,"Начать строительство"){g.buildFacility(name.text.toString().trim(),kinds[selection.selectedItemPosition],countries[country.selectedItemPosition]);save();refresh();facilityNetwork()}}}
    private fun productionPlans() { if(edition==Edition.automotive&&game!!.historical){automotiveProduction();return};form("Производство"){b->val g=game!!;label(b,"Общая мощность: ${g.capacity} за месяц");if(g.historical)button(b,"Склад и сбыт"){dealer()} ;for(p in g.projects.filter{it.stage==3}){label(b,"${p.name}: склад ${p.stock}, всего продано ${p.sold}");val price=input(b,"Цена (USD)",p.price.toString(),true);val plan=input(b,"План",p.plan.toString(),true);button(b,"Применить"){change{g.configure(p.name,price.text.toString().toInt(),plan.text.toString().toInt())}}}} }
    private fun automotiveProduction(full:Boolean=false,initial:Int=0){form("Производство",fixedBody=true){b->
        val g=game!!;val simple=!full&&simpleCompanyMenus(g);var activeTab=initial
        val toolbar=split(b);button(toolbar,"Все предприятия",primary=false){facilityNetwork()};button(toolbar,"Расширить сеть"){facilityEditor()};button(toolbar,"Обновить",primary=false){automotiveProduction(full,activeTab)}
        if(g.extendedCatalog){
            val s=ProductionNetworkReader.read(g);val metrics=split(b)
            for((name,value) in listOf("Выпуск / мощность" to ((s.actual?.toString()?:"—")+" / "+s.staffed),"Готовый запас" to s.finished.toString(),"Продажи за месяц" to (s.retail+s.wholesale).toString())){
                metricTile(metrics,name,value)
            }
        }
        divider(b)
        section(b,if(simple)listOf("Планы выпуска")else listOf("Планы выпуска","Комплектующие","Сбыт"),initial,fixed=true){index,right->
        activeTab=index
        when(index){0->{
            val items=g.projects.filter{it.stage==3}
            heading(right,"Автомобили в производстве")
            if(items.isEmpty())label(right,"Сначала выпустите автомобиль")
            for(p in items){
                val row=split(right);row.background=panelBackground(Color.rgb(246,249,249));val art=column(row,1f);projectArt(art,g,p,165)
                val data=column(row,2.1f);heading(data,p.name)
                val metrics=split(data)
                metricTile(metrics,"План / месяц",p.plan.toString())
                metricTile(metrics,"Выпущено",g.modelProduced(p.name)?.toString()?:"—")
                metricTile(metrics,"Продано",p.lastSold.toString(),money(p.price.toLong()))
                if(g.extendedCatalog){valueRow(data,"Готовый запас (все склады)",g.finishedStock(p.name).toString());valueRow(data,"План с учётом тиража и запаса",g.operatingPlan(p.name).toString());valueRow(data,"Площадка",g.assignedSite(p.name)?:"Общая сеть");g.stockTarget(p.name)?.let{valueRow(data,"Целевой запас",it.toString())}}
                g.batchFor(p.name)?.let{batch->measureBar(data,"Тираж",batch.produced.toLong(),batch.quantity.toLong(),"${batch.produced} / ${batch.quantity} · осталось ${batch.remaining}")}
                valueRow(data,"Розница / опт за прошлый месяц","${g.retailLast(p.name)} / ${(p.lastSold-g.retailLast(p.name)).coerceAtLeast(0)}")
                valueRow(data,"Завод / салон","${p.stock} / ${g.showroom(p.name)}")
                val actions=split(data);button(actions,"Тираж и продажи"){productionEdit(p.name)};if(g.extendedCatalog)button(actions,"Открыть модель",primary=false){modelWorkspace(p.name,1)}
                divider(right)
            }
            heading(right,"Сборочная сеть")
            val actual=g.lastAssemblyOutput
            if(actual!=null)measureBar(right,"Фактический выпуск",actual.toLong(),g.capacity.toLong(),"$actual / ${g.capacity} машин")
            else valueRow(right,"Фактический выпуск","— / ${g.capacity} машин")
            if(g.extendedCatalog){
                val s=ProductionNetworkReader.read(g)
                measureBar(right,"Оборудование / с учётом штата",s.staffed.toLong(),s.equipment.toLong(),"${s.equipment} / ${s.staffed}")
                valueRow(right,"Запрошенный / скорректированный план","${s.requested} / ${s.adjusted}")
                if(s.capacityShortfall>0)label(right,"План превышает общую доступную мощность на ${s.capacityShortfall} авто. Проверьте планы моделей или расширьте сеть.")
                for(site in g.assemblySites){val output=g.siteOutput(site.name);val cap=g.staffedSiteCapacity(site.name);measureBar(right,site.name+" · "+g.territoryName(site.country),(output?:0).toLong(),cap.toLong(),(output?.toString()?:"—")+" / $cap авто")}
                label(right,"Скорректированный план учитывает тираж и запас, но не гарантирует выпуск: деньги, детали и назначение площадок могут ограничить сборку.")
                if(!simple)button(right,"Назначить производство"){siteEditor()}
            }
            if(simple){label(right,GrowthGuide.advise(g).explanation);button(right,"Расширенное управление",primary=false){automotiveProduction(true)}}
            if(g.extendedCatalog&&!simple){label(right,if(g.basicManufacturing)"Мастерская: базовые детали изготавливаются по лицензии. Купленные остатки используются первыми." else "Недостающие детали закупаются автоматически.");button(right,if(g.basicManufacturing)"Базовое производство: включено" else "Базовое производство: выключено",primary=false){g.setBasicManufacturing(!g.basicManufacturing);save();refresh();automotiveProduction(true)}}
            if(!simple)button(right,"Закупки"){buyParts()}
        }
        1->{heading(right,"Запасы комплектующих");for((id,price,stock) in g.catalog())valueRow(right,g.catalogLabel(id),"у вас ${g.inventory(id)} · у поставщика $stock");button(right,"Закупить"){buyParts()};button(right,"Собственные компоненты"){componentCatalog()}}
        else->{heading(right,"Склад и сбыт");valueRow(right,"Мощность сети","${g.dealerCapacity} / мес.");if(g.extendedCatalog){val s=ProductionNetworkReader.read(g);valueRow(right,"Розница / опт за месяц","${s.retail} / ${s.wholesale}");valueRow(right,"Готовые машины во всей сети",s.finished.toString());button(right,"Склады и перевозки",primary=false){logisticsEditor()}};button(right,"Управлять сбытом"){dealer()};button(right,"Мировой рынок",primary=false){if(g.home==Country.LOCAL)marketOverview()else worldMarket()}}
        }
    }}}
    private fun retailMarketPicker(parent:LinearLayout,g:Game,name:String):()->Set<Country>?{
        heading(parent,"Рынки сбыта")
        val previous=g.retailMarketsFor(name)
        val available=(listOf(g.home)+g.marketCountries().filter{g.marketCapacity(it)>0}+previous.orEmpty()).distinct()
        val checks=linkedMapOf<Country,android.widget.CheckBox>()
        val auto=android.widget.CheckBox(this).apply{text="Все действующие рынки";isChecked=previous==null;setTextColor(getColor(R.color.game_ink));parent.addView(this)}
        for(c in available){
            val cap=g.marketCapacity(c)
            val item=android.widget.CheckBox(this).apply{
                text=g.territoryName(c)+" · "+if(cap>0)"$cap авто/мес." else "Нет действующей сети"
                isChecked=previous?.contains(c)?:true
                isEnabled=!auto.isChecked
                setTextColor(getColor(R.color.game_ink))
                parent.addView(this)
            };checks[c]=item
        }
        auto.setOnCheckedChangeListener{_,checked->checks.values.forEach{it.isEnabled=!checked}}
        label(parent,"Отключённые рынки не получают новые машины и не продают остатки этой модели. Запасы и ранее отправленные грузы сохраняются. Без выбранных стран возможен оптовый сбыт.")
        label(parent,"Для новых стран нужна дилерская сеть. При автоматическом выборе будущие сети подключаются сами.")
        return {if(auto.isChecked)null else checks.filterValues{it.isChecked}.keys.toSet()}
    }
    private fun modelRetailMarkets(name:String){form("Рынки модели",freezeClock=true,pinFooter=true){b->
        val g=game!!;heading(b,name);val selection=retailMarketPicker(b,g,name)
        val actions=split(b);button(actions,"Назад"){modelWorkspace(name,2)};button(actions,"Применить"){g.setRetailMarkets(name,selection());save();refresh();modelWorkspace(name,2)}
    }}
    private fun modelMarketing(name:String){form("Маркетинг модели",freezeClock=true,pinFooter=true){b->
        val g=game!!;heading(b,name);valueRow(b,"Бюджет компании",money(g.cash))
        label(b,"Реклама повышает заметность автомобиля среди выбранной аудитории. Не меняет качество, цену, запасы и предельный спрос.")
        if(g.campaignHistory(name).isNotEmpty())button(b,"История кампаний"){marketingHistory(name)}
        for(c in g.campaigns(name)){
            heading(b,g.territoryName(c.country)+" · "+c.audience.title)
            valueRow(b,"Оплачено",money(c.budget));valueRow(b,"Осталось месяцев",(c.end-g.month).coerceAtLeast(0).toString())
            valueRow(b,"Заметность в текущем месяце","+ "+g.marketingLift(name,c.country,c.audience)+"%")
            valueRow(b,"Продано целевой аудитории",c.audienceSales.toString());valueRow(b,"Выручка аудитории",money(c.audienceRevenue))
        }
        val markets=g.marketingCountries(name)
        if(markets.isEmpty()){label(b,"Нет доступного розничного рынка. Откройте сеть и разрешите продажи модели.");button(b,"Назад"){modelWorkspace(name,2)};return@form}
        heading(b,"Новая кампания");label(b,"Страна");val market=choose(b,markets.map{g.territoryName(it)})
        label(b,"Аудитория");val audience=choose(b,CustomerGroup.entries.map{it.title})
        val budget=input(b,"Бюджет за весь срок (USD)", "1000",true,true);val duration=input(b,"Месяцев (1–12)","3",true,true)
        label(b,"Бюджет списывается один раз при запуске. Реклама начнётся в следующем игровом месяце. Отключение рынка не возвращает деньги. Продажи не гарантированы.")
        val actions=split(b);button(actions,"Назад"){modelWorkspace(name,2)};button(actions,"Запустить кампанию"){g.startMarketing(name,markets[market.selectedItemPosition],CustomerGroup.entries[audience.selectedItemPosition],budget.text.toString().toLong(),duration.text.toString().toInt());save();refresh();modelMarketing(name)}
    }}
    private fun marketingHistory(name:String){form("История кампаний",freezeClock=true,pinFooter=true){b->
        val g=game!!;heading(b,name)
        label(b,"Фактические продажи выбранной аудитории за наблюдаемые месяцы. Это не дополнительные продажи от рекламы и не чистая прибыль.")
        for(c in g.campaignHistory(name)){
            heading(b,g.territoryName(c.country)+" · "+c.audience.title)
            valueRow(b,"Статус",when{g.month<c.start->"Запланирована";g.month>=c.end->"Завершена";else->"Идёт"})
            valueRow(b,"Игровые месяцы","${c.start}–${c.end}")
            valueRow(b,"Оплаченный бюджет",money(c.budget));valueRow(b,"Месяцы с данными","${c.observedMonths} / ${minOf(c.months,(g.month-c.start+1).coerceAtLeast(0))}")
            valueRow(b,"Продано целевой аудитории",c.audienceSales.toString());valueRow(b,"Выручка аудитории",money(c.audienceRevenue))
            if(c.observedMonths<minOf(c.months,(g.month-c.start+1).coerceAtLeast(0)))label(b,"Часть кампании прошла в прежней версии без сбора этой статистики.")
            divider(b)
        }
        button(b,"Назад"){modelMarketing(name)}
    }}
    private fun launchSetup(name:String){form("Подготовка выпуска",freezeClock=true,pinFooter=true){b->
        val g=game!!;val p=g.projects.first{it.name==name};require(p.stage in 1..2)
        val row=split(b);val left=column(row,1f);val right=column(row,1f)
        heading(left,name);label(left,"Прототип готов. Настройте выпуск и продажи.")
        val shape=g.bodyFor(name)?.shape?:VehicleVisual.stock(p.models[0],p.models[1]);left.addView(BodyPreview(this).apply{update(shape,g.gearFor(name)?:RunningGear())},LinearLayout.LayoutParams(-1,(175*resources.displayMetrics.density).toInt()))
        val selection=retailMarketPicker(left,g,name)
        val price=input(right,"Цена продажи (USD)",p.price.toString(),true,true)
        val plan=input(right,"Выпуск в месяц",p.plan.toString(),true,true)
        val batch=g.batchFor(name);label(right,"Режим выпуска")
        val mode=choose(right,listOf("Непрерывная серия","Ограниченный тираж")).apply{setSelection(if(batch!=null)1 else 0)}
        val qty=input(right,"Тираж (машин)",(batch?.quantity?:30).toString(),true,true)
        val protect=android.widget.CheckBox(this).apply{text="Ограничивать запас двумя месячными планами";isChecked=true;setTextColor(getColor(R.color.game_ink));right.addView(this)}
        label(right,"При достижении запаса сборка автоматически замедлится. Можно отключить защиту и выпускать на склад.")
        val info=designText("",multiline=true);right.addView(info)
        fun update(){
            qty.visibility=if(mode.selectedItemPosition==1)View.VISIBLE else View.GONE
            right.getChildAt(right.indexOfChild(qty)-1).visibility=qty.visibility
            info.text=runCatching{
                val pr=price.text.toString().toInt();val pl=plan.text.toString().toInt();val n=if(mode.selectedItemPosition==1)qty.text.toString().toInt().also{require(it in 1..1000000)}else null
                val e=g.salesEstimate(name,pr,pl,n)
                val chosen=selection()
                val countries=(listOf(g.home)+g.marketCountries()).distinct().filter{g.marketCapacity(it)>0&&(chosen==null||it in chosen)}
                val ceiling=if(g.customerMarkets)countries.sumOf{g.retailPotential(name,it,pr).toLong()}else null
                val margin=pr.toLong()-e.unitCost
                val reserve=if(protect.isChecked)minOf(pl.toLong()*2,n?.toLong()?:Long.MAX_VALUE).toString()+" авто" else "Без ограничения"
                "Возможный выпуск: "+e.monthly+" авто/мес.\nЗатраты на выпуск: "+money(e.productionCost)+"\nЦена минус себестоимость / авто: "+money(margin)+"\nПредел розницы до конкуренции: "+(ceiling?.toString()?:"—")+" авто/мес.\nЦелевой запас: "+reserve+"\n"+(if(ceiling!=null&&ceiling<e.monthly)"Риск непроданных машин. Проверьте цену, выпуск и рынки.\n" else "")+"Это не прогноз продаж или прибыли. Сбыт и содержание оплачиваются отдельно."

            }.getOrElse{"Проверьте цену, план и тираж."}
        }
        val watcher=object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){update()};override fun afterTextChanged(s:android.text.Editable?){}}
        listOf(price,plan,qty).forEach{it.addTextChangedListener(watcher)}
        protect.setOnCheckedChangeListener{_,_->update()}
        fun watchMarkets(view:android.view.View){if(view is android.widget.CheckBox){view.setOnClickListener{update()}}else if(view is android.view.ViewGroup){for(i in 0 until view.childCount)watchMarkets(view.getChildAt(i))}}
        watchMarkets(left)
        mode.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{override fun onItemSelected(p:AdapterView<*>?,v:View?,position:Int,id:Long){update()};override fun onNothingSelected(p:AdapterView<*>?){}}
        update()
        val bottom=split(b);button(bottom,"К проектам"){automotiveProjects()}
        button(bottom,"Начать продажи"){val pr=price.text.toString().toInt();val pl=plan.text.toString().toInt();val n=if(mode.selectedItemPosition==1)qty.text.toString().toInt().also{require(it in 1..1000000)}else null;g.configureSeries(name,pr,pl,n);g.setRetailMarkets(name,selection());g.setStockTarget(name,if(protect.isChecked)minOf(pl*2,n?:Int.MAX_VALUE)else null);if(p.stage==1)g.launchBasic(name)else g.progress(name);save();refresh();close()}
    }}
    private fun productionEdit(name:String,fromReview:Boolean=false,fromModel:Boolean=false){form("Тираж и продажи",freezeClock=true){b->val g=game!!;val p=g.projects.first{it.name==name};heading(b,p.name)
        val price=input(b,"Цена продажи (USD)",p.price.toString(),true,true);val plan=input(b,"Выпуск в месяц",p.plan.toString(),true,true);valueRow(b,"Мощность общей сети",g.capacity.toString());valueRow(b,"Розничная цена рынка",money(g.referencePrice.toLong()));valueRow(b,"Выпущено / продано за прошлый месяц","${g.modelProduced(name)?.toString()?:"—"} / ${g.retailLast(name)}")
        if(!g.extendedCatalog){button(b,"Применить"){g.configure(name,price.text.toString().toInt(),plan.text.toString().toInt());save();refresh();automotiveProduction()}}else{
            val batch=g.batchFor(name);label(b,batch?.let{"Текущий тираж: ${it.produced} / ${it.quantity} · осталось ${it.remaining}"}?:"Текущий режим: непрерывная серия");val mode=choose(b,listOf("Сохранить текущий тираж","Непрерывная серия","Начать новый тираж"));val qty=input(b,"Размер нового тиража","30",true);val limit=input(b,"Лимит розничных продаж/мес. (пусто — без лимита, 0 — пауза)",g.retailLimit(name)?.toString()?:"",true);val stockTarget=input(b,"Целевой запас готовых машин (пусто — без ограничения)",g.stockTarget(name)?.toString()?:"",true);val info=designText("",multiline=true);b.addView(info);val appealPreview=designText("",multiline=true);b.addView(appealPreview)
            fun update(){
                qty.visibility=if(mode.selectedItemPosition==2)View.VISIBLE else View.GONE
                info.text=runCatching{
                    val n=when(mode.selectedItemPosition){0->batch?.remaining;1->null;else->qty.text.toString().toInt().also{require(it in 1..1000000)}}
                    val pr=price.text.toString().toInt();val pl=plan.text.toString().toInt()
                    val lim=limit.text.toString().trim().takeIf{it.isNotEmpty()}?.toInt()
                    val st=stockTarget.text.toString().trim().takeIf{it.isNotEmpty()}?.toInt()
                    if(p.stage!=3){
                        val e=g.salesEstimate(name,pr,pl,n)
                        "После выпуска: до ${e.monthly} машин / мес. · затраты "+money(e.productionCost)+"\nНе прогноз продаж."
                    }else{
                        val e=OperatingPlanner.preview(g,name,pr,pl,n,lim,st)
                        val recovery=e.cashRecoverySales?.let{if(it>e.localSalesLimit)"Недостижимо в этом сценарии ($it авто)" else "$it авто"}?:"Недостижимо при такой цене"
                        "План / возможный выпуск: ${e.planned} / ${e.potentialOutput}\nЗапас сейчас: ${e.stock}\nРасчёт затрат на новый выпуск: "+money(e.productionCost)+"\nПокрытие затрат нового выпуска: "+recovery+
                            "\n\nЕсли продать из нового выпуска на домашнем рынке:\n"+e.scenarios.joinToString("\n"){s->"${s.sold} авто · поступления "+money(s.revenue)+" · остаток после выпуска и доставки "+money(s.cashAfterNewOutput)}+
                            "\n\nСодержание всей действующей сети: "+money(e.knownFacilityOverhead)+" / мес. (отдельно).\nРасчёт при текущих мощностях. Не учитывает продажу старых запасов, экспорт, опт, конкуренцию, наличие деталей, задержки и расходы на доставку непроданных машин. Не прогноз прибыли."
                    }
                }.getOrElse{"Проверьте параметры выпуска, цены, лимита и запаса."}
                appealPreview.text=runCatching{val pr=price.text.toString().toInt();require(pr in 1..1000000);val current=g.customerAppeal(name,g.home);val proposed=g.customerAppeal(name,g.home,pr);"Реакция покупателей · "+g.territoryName(g.home)+"\n"+CustomerGroup.entries.joinToString("\n"){it.title+": "+current.getValue(it)+" → "+proposed.getValue(it)+" / 100"}+"\nСравнительная привлекательность, не прогноз количества продаж."}.getOrElse{""}}
            val watcher=object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){update()};override fun afterTextChanged(s:android.text.Editable?){}};listOf(price,plan,qty,limit,stockTarget).forEach{it.addTextChangedListener(watcher)};mode.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{override fun onItemSelected(p:AdapterView<*>?,v:View?,position:Int,id:Long){update()};override fun onNothingSelected(p:AdapterView<*>?){} };update()
            label(b,"Продажи идут из реальных запасов. Лимит действует на розницу во всех странах вместе, оптовые договоры отдельно. Завершение тиража не прекращает продажу остатков.")
            button(b,"Применить"){val pr=price.text.toString().toInt();val pl=plan.text.toString().toInt();val lim=limit.text.toString().trim().takeIf{it.isNotEmpty()}?.toInt();val st=stockTarget.text.toString().trim().takeIf{it.isNotEmpty()}?.toInt();require(st==null||st in 0..1000000);when(mode.selectedItemPosition){0->g.updateSeries(name,pr,pl,lim);1->g.configureSeries(name,pr,pl,null,lim);else->g.configureSeries(name,pr,pl,qty.text.toString().toInt().also{require(it in 1..1000000)},lim)};g.setStockTarget(name,st);save();refresh();if(fromModel)modelWorkspace(name,1)else if(fromReview)operatingReview()else automotiveProduction()}
        };button(b,if(fromModel)"К модели" else if(fromReview)"К итогам месяца" else "Назад"){if(fromModel)modelWorkspace(name,1)else if(fromReview)operatingReview()else automotiveProduction()}}}
    private fun dealer(){form("Склад и сбыт"){b->val g=game!!
        label(b,"Сеть: до ${g.dealerCapacity} машин в месяц. Внутренний фрахт 100, экспортный 250–450 USD. Выручка только после продажи.")
        if(g.extendedCatalog){button(b,if(g.automaticDealerSupply)"Снабжение по мощности: включено" else "Снабжение по мощности: выключено"){g.setAutomaticDealerSupply(!g.automaticDealerSupply);save();refresh();dealer()};label(b,"Автоматический режим заполняет салоны в пределах мощности каждой страны, бюджета и готовых запасов.")}
        val target=input(b,"Целевой запас на модель (0–${g.dealerCapacity})",g.dealerTarget.toString(),true)
        button(b,"Применить"){g.configureDealer(target.text.toString().toInt());if(g.extendedCatalog)g.setAutomaticDealerSupply(false);save();refresh();dealer()}
        for(p in g.projects.filter{it.stage==3}){label(b,"${p.name}: завод ${p.stock} · внутренний салон ${g.showroom(p.name)} · продано за месяц ${p.lastSold}");for(c in g.marketCountries().filter{it!=g.home&&g.marketCapacity(it)>0})label(b,"${g.territoryName(c)}: запас ${g.marketStock(p.name,c)}") }
    }}
    private fun market() { if(edition==Edition.automotive){if(simpleCompanyMenus(game!!))guidedMarket()else automotiveMarket();return};form("Рынок и контракты"){b->val g=game!!
        if(g.historical){button(b,"Обзор рынка"){marketOverview()};if(g.home!=Country.LOCAL)button(b,"Мировой рынок",primary=false){worldMarket()}}
        button(b,"Входящие предложения (${g.inbox().size})"){inbox()}
        button(b,"Закупить комплектующие"){buyParts()}
        button(b,"Предложить поставку комплектующих"){tradeForm(true,false)}
        button(b,"Продать продукцию компании"){tradeForm(false,true)}
        button(b,"Предложить долгосрочный контракт"){tradeForm(false,false)}
        for((id,c) in g.contracts())label(b,"$id: ${c.offer.product}, ${c.state}, поставок ${c.delivered}/${c.periods}, пропуски ${c.sellerMisses}/${c.buyerMisses}")
        for((id,o) in g.offers())label(b,"$id: ${o.product}, ${o.quantity} шт., ${o.state}")
    } }
    private fun worldMarket(){form("Мировой рынок"){b->val g=game!!;label(b,g.date+"  •  Условные адресуемые рынки");if(g.historicalWorld)button(b,"История и торговые условия"){historicalTimeline()};if(g.extendedCatalog&&!g.internationalMarkets)button(b,"Включить международную конкуренцию"){g.enableInternationalMarkets();save();refresh();worldMarket()}
        val split=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL};b.addView(split)
        val sidebar=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};split.addView(sidebar,LinearLayout.LayoutParams(0,-2,1f))
        val content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(12,0,0,0)};split.addView(content,LinearLayout.LayoutParams(0,-2,4f))
        fun draw(mode:Int){content.removeAllViews();label(content,"Страна / спрос / доступ / мои продажи")
            for(c in g.marketCountries().filter{mode==0 || (g.marketCapacity(it)>0)==(mode==1)}){val cap=g.marketCapacity(c);val demand=g.addressableDemand(c);button(content,"${g.territoryName(c)} · $demand · ${if(cap>0)"$cap/мес." else "Нет сети"} · ${if(g.retailReportAvailable)g.marketSales(c).toString() else "—"}"){countryMarket(c)}}
        };button(sidebar,"Все страны"){draw(0)};button(sidebar,"Мои рынки"){draw(1)};button(sidebar,"Новые рынки"){draw(2)};draw(0)
    }}
    private fun historicalTimeline(){form("Исторический мир"){b->val g=game!!;label(b,"Юрисдикция компании: "+g.jurisdiction(g.home));label(b,"Исторические даты, игровые экономические коэффициенты. Действуют для всех компаний.");for(e in g.worldEvents().asReversed()){heading(b,e.date+" · "+e.title);label(b,e.effect);divider(b)};if(g.worldEvents().isEmpty())label(b,"Исторические события ещё не произошли.");button(b,"Мировой рынок",primary=false){worldMarket()}}}
    private fun countryMarket(country:Country){form(game!!.territoryName(country)){b->val g=game!!;if(g.historicalWorld){valueRow(b,"Юрисдикция",g.jurisdiction(country));valueRow(b,"Перевозка между заводами",g.tradeDuration(g.home,country).toString()+" мес.")};label(b,"Ориентир цены: ${money((g.marketReference(country)).toLong())}");label(b,"Адресуемый спрос: ${g.addressableDemand(country)} / мес.");label(b,"Дилерская мощность: ${g.marketCapacity(country)} / мес. · доставка ${money((g.tradeFreight(g.home,country)).toLong())}");for(p in g.projects.filter{it.stage==3})label(b,"${p.name}: запас ${g.marketStock(p.name,country)}");if(g.extendedCatalog)button(b,"Покупатели и пригодность моделей"){customerProfile(country)};if(g.internationalMarkets){heading(b,"Продажи компаний за месяц");val shares=g.marketShare(country);val total=g.worldRetail(country);if(!g.retailReportAvailable||total==0)label(b,"Нет завершённых розничных продаж для расчёта доли.");for(s in shares){val part=s.tenthsPercent?.let{(it/10).toString()+","+(it%10)+"%"}?:"—";measureBar(b,s.company+(if(s.own)" · ваша компания"else ""),s.units.toLong(),total.toLong(),"${s.units} авто · $part",if(s.own)getColor(R.color.game_blue)else Color.rgb(101,132,147))};valueRow(b,"Всего на рынке",total.toString());label(b,"Доля от фактических продаж, а не от всего потенциального спроса. Опт не учитывается.")};if(g.extendedCatalog&&g.customerMarkets)button(b,"Сравнить автомобили"){marketComparisonScreen(country)};button(b,"Открыть автосалон"){facilityEditor(country)};button(b,"Все страны"){worldMarket()}}}
    private fun modelLifecycle(name:String,country:Country=game!!.home,fromModel:Boolean=false){form("Модель и требования рынка",freezeClock=fromModel){b->val g=game!!;heading(b,name+" · "+g.territoryName(country));g.predecessor(name)?.let{label(b,"Предшественник: $it")};label(b,"Требования растут с эпохой. Возраст модели сам по себе не штрафуется; цена и спрос рассчитываются отдельно.");for(group in CustomerGroup.entries){val fit=g.modelFit(name,group);heading(b,group.title+" · соответствие "+fit.percent+"%");for(q in fit.requirements)valueRow(b,q.name,q.actual.toString()+" / ориентир "+q.target+(if(q.lowerBetter)" (не выше)" else " (не ниже)"));if(g.projects.first{it.name==name}.stage==3)button(b,"Подобрать улучшения: "+group.title){audienceDevelopment(name,country,group,fromModel)};divider(b)};if(!g.lifecycleMarkets)label(b,"Справочная оценка: новые требования в этой кампании не включены.");if(g.projects.first{it.name==name}.stage==3){button(b,"Новая модель на этой базе",primary=false){automotiveDesigner(basedOn=name)};button(b,"Тираж и продажи"){productionEdit(name,fromModel=fromModel)}};button(b,"Исследования"){automotiveResearch()};button(b,if(fromModel)"К модели" else "Проекты"){if(fromModel)modelWorkspace(name,2)else automotiveProjects()}}}
    private fun audienceDevelopment(name:String,country:Country,group:CustomerGroup,fromModel:Boolean){form("Развитие под аудиторию",freezeClock=true,pinFooter=true){b->
        val g=game!!;heading(b,name+" · "+g.territoryName(country));heading(b,group.title)
        valueRow(b,"Покупателей на рынке / мес.",g.customerDemand(country).getValue(group).toString())
        valueRow(b,"Текущее соответствие",g.modelFit(name,group).percent.toString()+"%")
        label(b,"Сравнение готовых совместимых семейств. Требования группы общие для стран, размер аудитории различается. Улучшение не гарантирует продажи; цена и наличие учитываются отдельно.")
        val options=EngineeringRoadmap.forAudience(g,name,group)
        if(options.isEmpty())label(b,"Нет готовой замены, уменьшающей отставание от требований. Можно оставить модель, изменить позиционирование или разработать собственные детали.")
        for(o in options){
            val a=o.alternative;heading(b,a.role+" · "+g.partLabel(a.role,a.model))
            valueRow(b,"Соответствие","${o.before}% → ${o.after}%")
            valueRow(b,"Себестоимость / авто",(if(a.costDelta>0)"+" else "")+a.costDelta+" USD")
            if(o.improvements.isNotEmpty())label(b,"Улучшает: "+o.improvements.joinToString())
            if(o.regressions.isNotEmpty())label(b,"Компромисс: "+o.regressions.joinToString())
            label(b,familyResearchText(g,a.research))
            button(b,"Примерить в конструкторе"){automotiveDesigner(basedOn=name,suggested=a.role to a.model)}
            if(a.research.status==StudyStatus.AVAILABLE)button(b,"Освоить семейство"){g.study(a.role,a.model);save();refresh();audienceDevelopment(name,country,group,fromModel)}
            divider(b)
        }
        button(b,"Назад"){modelLifecycle(name,country,fromModel)}
    }}
    private fun customerProfile(country:Country=game!!.home){form("Покупатели · "+game!!.territoryName(country)){b->val g=game!!;heading(b,"Кто покупает автомобили");label(b,"Это распределение доступного спроса, а не гарантированные продажи.");if(g.extendedCatalog&&!g.competitivePricing)button(b,"Включить обновлённую ценовую конкуренцию"){AlertDialog.Builder(this).setTitle("Обновить правила рынка?").setMessage("Цена будет влиять на привлекательность во всех группах покупателей. Действующие модели, деньги и запасы сохраняются. Изменение действует на последующие расчёты и не отменяется в этой кампании.").setNegativeButton("Отмена",null).setPositiveButton("Включить"){_,_->safe{g.enableCompetitivePricing();save();refresh();customerProfile(country)}}.show()};for((group,n) in g.customerDemand(country))valueRow(b,group.title,"$n / мес.")
        for(p in g.projects){divider(b);heading(b,p.name);for((group,score) in g.customerAppeal(p.name,country))valueRow(b,group.title,"$score / 100");if(g.extendedCatalog)button(b,"Требования к модели"){modelLifecycle(p.name,country)};if(p.stage==3)button(b,"Тираж и продажи"){productionEdit(p.name)}}
        if(g.extendedCatalog&&!g.customerMarkets)button(b,"Включить рынок с разными покупателями"){g.enableCustomerMarkets();save();refresh();customerProfile(country)};if(g.extendedCatalog&&!g.lifecycleMarkets)button(b,"Включить изменяемые требования рынка"){g.enableLifecycleMarkets();save();refresh();customerProfile(country)};if(!g.customerMarkets)label(b,"Старый режим кампании: оценки пока справочные. Включение меняет будущие продажи, не списывает деньги.");button(b,"Исследования"){automotiveResearch()};button(b,"Проекты"){automotiveProjects()}
    }}
    private fun marketComparisonScreen(country:Country,initial:Int=0){form("Сравнение автомобилей",freezeClock=true,fixedBody=true,pinFooter=true){b->
        val g=game!!;heading(b,g.territoryName(country));label(b,"Текущие цены и пригодность для покупателей. Все выпущенные модели, в том числе без местной сети. Реклама, наличие и мощность сбыта не включены в оценки.");if(g.competitivePricing)label(b,"Конкуренты меняют цены и планы по своим продажам и запасам. Новые поколения не уничтожают старый запас.")
        section(b,CustomerGroup.entries.map{it.title},initial,fixed=true){index,right->
            val group=CustomerGroup.entries[index]
            valueRow(right,"Адресуемый спрос группы / мес.",g.customerDemand(country).getValue(group).toString())
            val rows=g.marketComparison(country,group)
            if(rows.isEmpty())label(right,"Пока нет выпущенных автомобилей.")
            for(m in rows){
                heading(right,m.model);label(right,m.company+(if(m.own)" · ваша модель"else ""))
                valueRow(right,"Текущая цена",money(m.price.toLong()))
                measureBar(right,"Привлекательность с учётом цены",m.appeal.toLong(),100L,"${m.appeal} / 100",if(m.own)getColor(R.color.game_blue)else Color.rgb(101,132,147))
                measureBar(right,"Соответствие требованиям",m.fit.toLong(),100L,"${m.fit}%")
                if(g.retailReportAvailable)valueRow(right,"Розница за прошлый месяц (весь мир)",m.worldRetail.toString())
                if(m.own){val actions=split(right);button(actions,"Тираж и продажи"){productionEdit(m.model)};button(actions,"Подобрать улучшения"){audienceDevelopment(m.model,country,group,false)}}
                divider(right)
            }
        }
        button(b,"К обзору рынка"){if(country==g.home)marketOverview()else countryMarket(country)}
    }}
    private fun marketOverview(){form("Обзор рынка"){b->val g=game!!
        label(b,"${g.territoryName(g.home)} · ${g.date} · внутренний спрос ${g.demandAt()} машин/мес.");if(g.extendedCatalog){button(b,"Покупатели и пригодность моделей"){customerProfile()};if(g.customerMarkets)button(b,"Сравнить автомобили"){marketComparisonScreen(g.home)};if(edition==Edition.automotive)button(b,"Архив обзоров",primary=false){reviewArchive()}}
        if(!g.retailReportAvailable)label(b,"Нет данных последнего рыночного расчёта") else {
            label(b,"Фактическая розница всех активных рынков: ${g.retailTotal}")
            for(p in g.projects.filter{it.stage==3})label(b,"${g.owner} · ${p.name} · текущая цена ${money(p.price.toLong())} · розница ${g.retailLast(p.name)}")
            for(p in g.rivalProjects.filter{it.stage==3})label(b,"${Game.RIVAL} · ${p.name} · текущая цена ${money(p.price.toLong())} · розница ${g.retailLast(p.name,true)}");if(g.wholesaleResaleEnabled)for(p in g.projects.filter{it.stage==3&&g.wholesaleResoldLast(it.name)>0})label(b,"${Game.RIVAL} · ${p.name} · перепродажа ${g.wholesaleResoldLast(p.name)}")
            for(f in g.automakerReports())for(p in f.models.filter{it.stage==3})label(b,"${f.name} · ${p.name} · ${money(p.price.toLong())} · розница ${g.automakerRetail(f.name,p.name)}")
        };label(b,"Оптовые поставки не входят в розничный отчёт.")
    }}
    private fun inbox(){form("Входящие предложения"){b->val g=game!!;if(g.inbox().isEmpty())label(b,"Нет новых предложений");for((id,c) in g.inbox()){val o=c.offer;label(b,"${c.proposer}: ${if(o.buyer==g.owner)"Поставка" else "Покупка"} ${o.product}\n${o.quantity} шт. × ${money((o.price).toLong())} / месяц, ${c.periods} мес.");button(b,"Принять"){change{g.answerIncoming(id,true)}};button(b,"Отклонить"){change{g.answerIncoming(id,false)}}}}}
    private fun choose(b:LinearLayout,values:List<String>):Spinner=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,values);b.addView(this) }
    private fun buyParts(){if(edition==Edition.automotive&&game!!.historical){automotiveBuyParts();return};form("Закупка"){b->val g=game!!;val catalog=g.catalog();for((id,price,stock) in catalog)label(b,"$id: ${money(price.toLong())}, у поставщика $stock, у вас ${g.inventory(id)}")
        val choice=choose(b,catalog.map{it.first});val qty=input(b,"Целевой запас","10",true);val price=input(b,"Максимальная цена (USD)",(catalog.maxOfOrNull{it.second}?:45).toString(),true)
        button(b,"Закупить"){change{g.buy(choice.selectedItem.toString(),qty.text.toString().toInt(),price.text.toString().toInt())}}
    }}
    private fun automotiveBuyParts(){form("Закупка комплектующих"){b->val g=game!!;val catalog=g.catalog();val row=split(b);val left=column(row,2f);val right=column(row,1f);heading(left,"Каталог комплектующих");heading(right,"Закупка");if(g.extendedCatalog&&!g.independentSuppliers)button(left,"Открыть независимых поставщиков"){g.enableIndependentSuppliers();save();refresh();automotiveBuyParts()};if(catalog.isEmpty()){label(left,"Нет доступных позиций");return@form};val tabs=mutableListOf<TextView>();var selected=0
        fun show(){tabs.forEachIndexed{i,v->v.setBackgroundColor(if(i==selected)Color.rgb(217,232,226) else Color.TRANSPARENT)};right.removeAllViews();val(id,price,stock)=g.catalog().first{it.first==catalog[selected].first};heading(right,g.catalogLabel(id));val quotes=g.supplierQuotes(id);label(right,"Поставщики · цена / запас");for(q in quotes)valueRow(right,q.seller+" · "+g.territoryName(q.country),money(q.price.toLong())+" / "+q.stock);val supplier=choose(right,listOf("Автоматически · выгодная цена")+quotes.map{it.seller});valueRow(right,"У вас",g.inventory(id).toString());val qty=input(right,"Целевой запас",maxOf(10,g.inventory(id)).toString(),true);val limit=input(right,"Максимальная цена (USD)",price.toString(),true);button(right,"Закупить"){val units=if(supplier.selectedItemPosition==0)g.buy(id,qty.text.toString().toInt(),limit.text.toString().toInt())else g.buyFrom(quotes[supplier.selectedItemPosition-1].seller,id,qty.text.toString().toInt(),limit.text.toString().toInt());save();refresh();Toast.makeText(this,"Куплено: $units шт.",Toast.LENGTH_SHORT).show();show()}}
        catalog.forEachIndexed{i,(id,price,_)->tabs+=tab(left,"${g.catalogLabel(id)} · ${money(price.toLong())}",i==0){selected=i;show()}};show();divider(b);button(b,"К производству"){automotiveProduction()}
    }}
    private fun serviceProgram(name:String){form("Обслуживание автомобилей",freezeClock=true,pinFooter=true){b->
        val g=game!!;val state=g.serviceStatus(name);heading(b,name)
        label(b,"Программа бесплатного планового обслуживания через 6 игровых месяцев после розничной продажи. Производитель оплачивает услугу. Это не моделирование поломок или гарантии.")
        valueRow(b,"Новые продажи",if(state.enabled)"Включены в программу"else "Без программы")
        valueRow(b,"Расчётная стоимость на автомобиль",money(g.serviceUnitCost(name).toLong()))
        valueRow(b,"Обещано обслуживания",state.promised.toString())
        valueRow(b,"Обслужено",state.completed.toString())
        valueRow(b,"Ожидает обслуживания",state.outstanding.toString())
        valueRow(b,"Просрочено",state.overdue(g.month).toString())
        valueRow(b,"Обязательства по расходам",money(state.outstandingCost))
        valueRow(b,"Уже оплачено",money(state.spent))
        valueRow(b,"Доверие к обслуживанию",g.serviceTrust(name).toString()+"% от базовой привлекательности")
        label(b,"Учитываются фактически выполненные услуги и просроченные обязательства прошлых месяцев. Само включение программы не повышает спрос. Это расчётная реакция рынка, не опрос владельцев.")
        for(c in state.pending.take(12))valueRow(b,eventDate(c.due),"${c.units} авто · "+money(c.units.toLong()*c.unitCost))
        if(state.pending.size>12)label(b,"Первые 12 периодов; итоги учитывают все обязательства.")
        label(b,"Отключение действует только на новые продажи. Старые обязательства сохраняются; при нехватке средств выполняются позднее.")
        button(b,if(state.enabled)"Отключить для новых продаж"else "Включить обслуживание"){g.setServiceProgram(name,!state.enabled);save();serviceProgram(name)}
        button(b,"К модели",primary=false){modelWorkspace(name)}
    }}
    private fun modelWholesale(name:String){form("Оптовые продажи модели",freezeClock=true,pinFooter=true){b->
        val g=game!!;val p=g.projects.first{it.name==name&&it.stage==3}
        heading(b,name);valueRow(b,"Покупатель",Game.RIVAL)
        valueRow(b,"Доступно на центральном складе",p.stock.toString())
        valueRow(b,"Запас во всей сети",g.finishedStock(name).toString())
        valueRow(b,"Розница / опт за прошлый месяц","${g.retailLast(name)} / ${(p.lastSold-g.retailLast(name)).coerceAtLeast(0)}")
        valueRow(b,"Ориентир цены покупателя",money(g.referencePrice.toLong()));if(g.competitivePricing){valueRow(b,"Свободная потребность покупателя",g.wholesaleRoom().toString()+" авто");label(b,"Учитываются уже закупленные автомобили и оставшиеся поставки по действующим договорам.");if(g.wholesaleResaleEnabled){valueRow(b,"Запас у покупателя",g.boughtProduct(Game.RIVAL,name).toString());valueRow(b,"Перепродано за прошлый месяц",g.wholesaleResoldLast(name).toString());valueRow(b,"Розничная цена покупателя",money(g.wholesaleResalePrice(name).toLong()));label(b,"Перепродажа на домашнем рынке использует общий спрос и дилерскую мощность покупателя. Доход от неё получает покупатель.")}else label(b,"Перепродажа доступна в режиме международной ценовой конкуренции.")}
        label(b,"Опт возможен без дилерской сети и при отключённой рознице. Сделки исполняются с центрального склада до очередной сборки; готовый запас у дилеров не доступен для оптовой поставки.")
        val product="model:$name"
        for((_,c) in g.contracts().filterValues{it.offer.seller==g.owner&&it.offer.product==product}){
            valueRow(b,"Договор · "+c.offer.buyer,"${c.offer.quantity} шт./мес. × "+money(c.offer.price.toLong()))
            valueRow(b,"Состояние",tradeState(c.state));valueRow(b,"Поставки / срок","${c.delivered} / ${c.periods}")
            if(c.state=="active"){valueRow(b,"Следующая поставка",eventDate(c.due));valueRow(b,"Пропуски поставщика / покупателя","${c.sellerMisses} / ${c.buyerMisses}")}
        }
        for((_,o) in g.offers().filterValues{it.seller==g.owner&&it.product==product})valueRow(b,"Разовая сделка · ${o.quantity} шт.",tradeState(o.state))
        val actions=split(b);button(actions,"Разовая продажа"){tradeForm(false,true,name)};button(actions,"Новый договор"){tradeForm(false,false,name)}
        button(b,"К модели",primary=false){modelWorkspace(name,2)}
    }}
    private fun tradeState(state:String)=when(state){"open","proposed"->"Ожидает ответа";"accepted"->"Исполнена";"active"->"Действует";"fulfilled"->"Выполнен";"ended_with_misses"->"Завершён с пропусками";"rejected"->"Отклонён";else->state}
    private fun tradeForm(supply:Boolean,spot:Boolean,model:String?=null){form(if(spot)"Коммерческое предложение" else "Контракт"){b->val g=game!!;val items=if(supply)g.catalog().map{it.first}else g.projects.filter{it.stage==3&&(model==null||it.name==model)}.map{it.name}
        if(items.isEmpty()){label(b,"Сначала выпустите продукт");return@form}
        val item=choose(b,if(supply)items.map{g.catalogLabel(it)}else items);val qty=input(b,"Количество","10",true);val price=input(b,"Цена единицы (USD)",if(supply)(g.catalog().maxOfOrNull{it.second}?:45).toString() else g.referencePrice.toString(),true);val periods=if(spot)null else input(b,"Месяцев","3",true)
        if(!supply){label(b,"Покупатель: "+Game.RIVAL+". Оптовый покупатель оценивает цену, объём и собственные средства. Договор не гарантирует поставку без запаса.");if(g.competitivePricing&&g.historical)valueRow(b,"Свободная потребность покупателя",g.wholesaleRoom().toString()+" авто");if(model!=null)valueRow(b,"Доступно на центральном складе",g.projects.first{it.name==model}.stock.toString())}
        button(b,"Отправить"){change{val id=java.util.UUID.randomUUID().toString();val name=items[item.selectedItemPosition];val q=qty.text.toString().toInt();val p=price.text.toString().toInt();if(spot)g.offerSale(id,name,q,p)else if(supply)g.proposeSupply(id,name,q,p,periods!!.text.toString().toInt())else g.proposeSale(id,name,q,p,periods!!.text.toString().toInt())};if(model!=null)modelWholesale(model)}
    }}
    private fun news() { if(edition==Edition.automotive){automotiveNews();return};form("Новости"){b->button(b,"История технологий"){technologyHistory()};button(b,"Модели конкурента"){rivalCatalog()};game!!.news.asReversed().take(100).forEach{label(b,it.text)}} }
    private fun technologyHistory(){if(edition==Edition.automotive){automotiveHistory();return};form("История технологий"){b->val g=game!!;if(g.historical)label(b,"Продажи в кампании не подтверждают мировое технологическое первенство. Старые сообщения сохранены как архив прототипа.");if(!g.verifiedHistory)label(b,"История до перехода на новый формат неполная. Первенство по отраслям не утверждается.");for(m in g.milestones.asReversed().filter{it.stage=="commercial"||it.company==g.owner})label(b,"%02d.%d — %s: %s / %s".format(m.month%12+1,g.startYear+m.month/12,m.company,if(m.stage=="research")"исследование" else "подтверждённая продажа",m.scope))}}
    private fun rivalCatalog(){form("Автопроизводители"){b->val g=game!!;if(g.extendedCatalog&&!g.autonomousIndustry)button(b,"Включить независимых автопроизводителей"){g.enableAutonomousIndustry();save();refresh();rivalCatalog()};for(f in g.automakerReports()){heading(b,f.name+" · "+g.territoryName(f.country));label(b,f.strategy+" · заявленная сборочная мощность "+f.capacity+" / мес.");if(g.internationalMarkets){label(b,"Домашний рынок: "+g.territoryName(f.country));g.automakerNetwork(f.name)?.let{(c,due)->label(b,"Зарубежная сеть: "+g.territoryName(c)+if(due>g.month)" · открытие через ${due-g.month} мес." else " · работает")}};for(p in f.models){label(b,p.name+" · "+g.partLabel("Кузов",p.models[0])+" · "+(when(p.stage){0->"Разработка";2->"Анонс";else->"Выпуск"})+" · "+money(p.price.toLong())+" · продано "+p.sold+" · план "+p.plan);if(p.stage==3)b.addView(BodyPreview(this).apply{update(VehicleVisual.stock(p.models[0],p.models[1]))},LinearLayout.LayoutParams(-1,(120*resources.displayMetrics.density).toInt()))}};heading(b,Game.RIVAL);for(p in g.rivalProjects.filter{it.stage==3}){label(b,"${p.name}: цена ${money(p.price.toLong())}, продано ${p.sold}, остаток ${p.stock}");g.reviews.lastOrNull{it.product=="rival:${p.name}"}?.let{label(b,"Экономные: ${it.value}/100; энтузиасты: ${it.enthusiast}/100")}}}}
    @Deprecated("Legacy navigation for API 24+") override fun onBackPressed() { if(inOffice){safe{pauseMenu()}}else super.onBackPressed() }
}

/** Actual saved monthly unit sales, not mockup numbers. */
class SalesGraph(context:android.content.Context,attrs:android.util.AttributeSet?):View(context,attrs){
    private var series:List<Int> = emptyList()
    private var endingMonth:Int?=null
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    fun update(values:List<Int>,month:Int?=null){endingMonth=month;series=values.takeLast(if(month==null)12 else 6);contentDescription=if(series.isEmpty())"Нет данных о продажах" else "Продажи по месяцам: "+series.joinToString();invalidate()}
    private fun drawLegacy(canvas:Canvas){val w=width.toFloat();val h=height.toFloat();if(w<8||h<8)return;paint.strokeWidth=1f;paint.color=Color.rgb(197,209,213);for(i in 1..3)canvas.drawLine(4f,h*i/4,w-4,h*i/4,paint);if(series.isEmpty())return;paint.color=Color.rgb(54,135,119);paint.strokeWidth=3f;val maximum=(series.maxOrNull()?:0).coerceAtLeast(1);val x:(Int)->Float={i->4+(w-8)*i/11};val y:(Int)->Float={v->h-5-(h-10)*v/maximum};for(i in 1 until series.size)canvas.drawLine(x(i-1),y(series[i-1]),x(i),y(series[i]),paint);for(i in series.indices)canvas.drawCircle(x(i),y(series[i]),3f,paint)}
    override fun onDraw(canvas:Canvas){super.onDraw(canvas);if(endingMonth==null){drawLegacy(canvas);return};val w=width.toFloat();val h=height.toFloat();if(w<8||h<8)return
        val auto=endingMonth!=null;val bottom=if(auto)h*.74f else h-5;val top=4f;val count=if(auto)6 else 12
        paint.strokeWidth=1f;paint.color=Color.rgb(197,209,213);for(i in 0..2){val y=top+(bottom-top)*i/2;canvas.drawLine(1f,y,w-1,y,paint)}
        val maximum=(series.maxOrNull()?:0).coerceAtLeast(1);val x:(Int)->Float={i->2+(w-4)*i/(count-1)};val y:(Int)->Float={v->bottom-(bottom-top)*v/maximum};val start=count-series.size
        paint.color=Color.rgb(54,135,119);paint.strokeWidth=(w/100f).coerceAtLeast(1f)
        for(i in 1 until series.size)canvas.drawLine(x(start+i-1),y(series[i-1]),x(start+i),y(series[i]),paint)
        if(series.size==1)canvas.drawCircle(x(count-1),y(series[0]),paint.strokeWidth,paint)
        if(auto){val names=listOf("Янв","Фев","Мар","Апр","Май","Июн","Июл","Авг","Сен","Окт","Ноя","Дек");paint.textSize=w/18;paint.color=Color.rgb(98,116,125);for(i in 0 until series.size){val m=endingMonth!!-series.size+i;val label=names[Math.floorMod(m,12)];val pos=(x(start+i)-paint.measureText(label)/2).coerceIn(0f,(w-paint.measureText(label)).coerceAtLeast(0f));canvas.drawText(label,pos,h-2,paint)}}
    }
}

/** Engineering side-view schematic; not the final vehicle artwork. */
class BodyPreview(context:android.content.Context):View(context){
    private var shape:BodyShape?=null
    private var gear=RunningGear()
    var angle=0;set(value){require(value in 0..3);field=value;describe();invalidate()}
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private fun describe(){contentDescription=shape?.let{"Схема кузова ${it.length} на ${it.width} мм, ${it.doors} двери, цвет ${it.paint+1} · "+listOf("Профиль","Спереди","Сзади","Салон")[angle]}?:"Несогласованные размеры"}
    fun update(s:BodyShape?,g:RunningGear=RunningGear()){shape=s?.let{if(g.finish.isStandard)it else g.finish.apply(it)};gear=g;describe();invalidate()}
    private fun tint(rgb:Int,mix:Int,amount:Float):Int{
        fun component(a:Int,b:Int)= (a+(b-a)*amount).toInt().coerceIn(0,255)
        return Color.rgb(component(Color.red(rgb),Color.red(mix)),component(Color.green(rgb),Color.green(mix)),component(Color.blue(rgb),Color.blue(mix)))
    }
    private fun fill(c:Canvas,path:android.graphics.Path,color:Int){paint.shader=null;paint.style=Paint.Style.FILL;paint.color=color;c.drawPath(path,paint)}
    private fun stroke(c:Canvas,path:android.graphics.Path,color:Int,thickness:Float){paint.shader=null;paint.style=Paint.Style.STROKE;paint.color=color;paint.strokeWidth=thickness;paint.strokeJoin=Paint.Join.ROUND;paint.strokeCap=Paint.Cap.ROUND;c.drawPath(path,paint);paint.style=Paint.Style.FILL}
    override fun onDraw(c:Canvas){
        super.onDraw(c);val s=shape?:return
        if(angle!=0){drawAlternate(c,s);return}
        val v=VehicleVisual(s,gear);val l=s.length.toFloat();val h=s.height.toFloat()
        val a=v.axleFront.toFloat();val z=v.axleRear.toFloat();val r=v.wheelRadius.toFloat()
        val scale=minOf(width/(l+520f),height/(h+520f));if(scale<=0)return
        val bodyOffset=(180-v.clearance).toFloat()
        c.save();c.translate((width-l*scale)/2f,(height+(h-bodyOffset)*scale)/2f-35f*scale);c.scale(scale,scale)
        val ink=Color.rgb(39,53,60)
        val base=listOf(0x368777,0x426D9C,0xB34B48,0xB3C1C4,0xE2E5E3,0x384950)[s.paint] or (0xff shl 24)
        paint.style=Paint.Style.FILL;paint.shader=null;paint.color=Color.argb(35,25,40,48)
        c.drawOval(-100f,-45f,l+100f,110f,paint)
        for(x in listOf(a,z)){
            paint.color=Color.rgb(36,43,47);c.drawCircle(x,-r,r,paint)
            paint.color=Color.rgb(66,76,80);c.drawCircle(x,-r,r*.90f,paint)
            paint.color=Color.rgb(35,43,47);c.drawCircle(x,-r,r*.80f,paint)
            val rim=v.rimRadius.toFloat().coerceAtMost(r*.79f)
            paint.shader=android.graphics.LinearGradient(x-rim,-r-rim,x+rim,-r+rim,intArrayOf(Color.rgb(226,233,234),Color.rgb(119,139,145),Color.rgb(204,214,216)),null,android.graphics.Shader.TileMode.CLAMP)
            c.drawCircle(x,-r,rim,paint);paint.shader=null
            paint.color=ink;c.drawCircle(x,-r,rim*.79f,paint)
            paint.color=Color.rgb(192,205,209);paint.strokeWidth=(rim*.16f).coerceAtLeast(10f);paint.strokeCap=Paint.Cap.ROUND
            for(i in 0 until v.spokes){val t=i*2*Math.PI/v.spokes;c.drawLine(x,-r,x+(rim*.83f*kotlin.math.cos(t)).toFloat(),-r+(rim*.83f*kotlin.math.sin(t)).toFloat(),paint)}
            paint.color=Color.rgb(201,211,213);c.drawCircle(x,-r,rim*.28f,paint)
            paint.color=Color.rgb(77,94,101);c.drawCircle(x,-r,rim*.10f,paint)
        }
        c.save();c.translate(0f,bodyOffset)
        val roof=s.roofProfile;val top=-h+if(s.base==4)360f else 0f
        val shoulder=if(s.base in 5..7)minOf(1050f,h*.70f)else minOf(800f,h*.62f)
        val sill=-330f
        val arch=(r+38f+s.wings*12f).coerceAtMost(minOf(a-45f,l-z-45f,(z-a)/2f-25f)).coerceAtLeast(180f)
        val archTop=-2*r-bodyOffset-42f
        val outline=android.graphics.Path().apply{
            moveTo(0f,sill);quadTo(-5f,-530f,62f,-650f);quadTo(l*.09f,-shoulder,l*roof[0],-shoulder)
            quadTo(l*(roof[1]-.03f),top+45f,l*roof[1],top)
            quadTo(l*((roof[1]+roof[2])/2),top-28f,l*roof[2],top+s.roof*55f)
            quadTo(l*(roof[3]-.03f),-shoulder-65f,l*roof[3],-shoulder-20f)
            quadTo(l-25f,-shoulder-10f,l-12f,-630f);quadTo(l+8f,-470f,l,sill)
            lineTo(z+arch,sill);cubicTo(z+arch,-650f,z+arch*.48f,archTop,z,archTop)
            cubicTo(z-arch*.48f,archTop,z-arch,-650f,z-arch,sill)
            lineTo(a+arch,sill);cubicTo(a+arch,-650f,a+arch*.48f,archTop,a,archTop)
            cubicTo(a-arch*.48f,archTop,a-arch,-650f,a-arch,sill);close()
        }
        paint.color=base;paint.shader=android.graphics.LinearGradient(0f,top,0f,sill,intArrayOf(tint(base,Color.WHITE,.52f),base,tint(base,Color.BLACK,.36f)),floatArrayOf(0f,.46f,1f),android.graphics.Shader.TileMode.CLAMP)
        c.drawPath(outline,paint);paint.shader=null
        c.save();c.clipPath(outline)
        paint.color=tint(base,Color.BLACK,.20f);c.drawRect(0f,-470f,l,sill,paint)
        paint.color=tint(base,Color.WHITE,.29f);paint.strokeWidth=18f;c.drawLine(l*.035f,-shoulder+42f,l*.965f,-shoulder+42f,paint)
        paint.color=tint(base,Color.BLACK,.24f);paint.strokeWidth=13f;c.drawLine(l*.05f,-shoulder+108f,l*.94f,-shoulder+108f,paint)
        c.restore()
        stroke(c,outline,ink,17f)
        if(s.base!=4){
            val glassBottom=-shoulder-38f
            val glass=android.graphics.Path().apply{moveTo(l*(roof[0]+.026f),glassBottom);lineTo(l*(roof[1]+.014f),top+67f);lineTo(l*(roof[2]-.014f),top+s.roof*55f+67f);lineTo(l*(roof[3]-.024f),glassBottom);close()}
            paint.shader=android.graphics.LinearGradient(0f,top,0f,glassBottom,intArrayOf(Color.rgb(186,212,222),Color.rgb(77,110,125),Color.rgb(40,61,73)),null,android.graphics.Shader.TileMode.CLAMP)
            c.drawPath(glass,paint);paint.shader=null;stroke(c,glass,ink,18f)
            c.save();c.clipPath(glass)
            paint.color=Color.argb(55,255,255,255)
            val shine=android.graphics.Path().apply{moveTo(l*.31f,top);lineTo(l*.40f,top);lineTo(l*.54f,glassBottom);lineTo(l*.46f,glassBottom);close()}
            c.drawPath(shine,paint)
            paint.color=ink;paint.strokeWidth=42f
            val pillar=l*(roof[1]+roof[2])/2f;c.drawLine(pillar-30f,top,pillar+16f,glassBottom,paint)
            c.restore()
        }else{paint.color=Color.rgb(116,155,172);paint.strokeWidth=35f;c.drawLine(l*.29f,-shoulder,l*.39f,-h,paint)}
        c.save();c.clipPath(outline)
        paint.color=ink;paint.strokeWidth=13f
        for(i in 1..s.doors/2){
            val x=l*(if(s.doors==2).67f else .39f+i*.17f)
            c.drawLine(x,-shoulder+12f,x-20f,sill-20f,paint)
            paint.color=tint(base,Color.BLACK,.55f);c.drawRoundRect(x-120f,-shoulder+110f,x-36f,-shoulder+134f,10f,10f,paint)
            paint.color=ink
        }
        for(x in listOf(a,z)){
            val trim=android.graphics.Path().apply{moveTo(x-arch-18f,sill);cubicTo(x-arch-18f,-660f,x-arch*.5f,archTop-20f,x,archTop-20f);cubicTo(x+arch*.5f,archTop-20f,x+arch+18f,-660f,x+arch+18f,sill)}
            stroke(c,trim,tint(base,Color.BLACK,.48f),15f+s.wings*8f)
        }
        c.restore()
        paint.color=ink;c.drawRoundRect(l*(roof[0]+.018f),-shoulder-44f,l*(roof[0]+.06f),-shoulder+12f,12f,12f,paint)
        paint.color=Color.rgb(248,242,196)
        when(s.lights){0->c.drawRoundRect(30f,-665f,225f,-575f,12f,12f,paint);1->c.drawCircle(117f,-620f,61f,paint);else->c.drawRoundRect(25f,-658f,280f,-614f,9f,9f,paint)}
        paint.color=Color.rgb(181,51,43);c.drawRoundRect(l-175f,-670f,l-25f,-585f,10f,10f,paint)
        paint.color=Color.rgb(77,91,97);c.drawRoundRect(0f,-406f,140f+s.bumper*55f,-345f,9f,9f,paint);c.drawRoundRect(l-140f-s.bumper*55f,-406f,l,-345f,9f,9f,paint)
        if(s.spoiler>0){paint.color=ink;paint.strokeWidth=28f;val sy=-shoulder-95f-s.spoiler*100;c.drawLine(l*.90f,-shoulder,l*.90f,sy,paint);c.drawLine(l*.83f,sy,l*.99f,sy,paint)}
        c.restore();c.restore();paint.shader=null;paint.style=Paint.Style.FILL
    }
    private fun drawAlternate(c:Canvas,s:BodyShape){
        val v=VehicleVisual(s,gear);val scale=minOf(width/540f,height/320f);if(scale<=0)return
        c.save();c.translate((width-540*scale)/2,(height-320*scale)/2);c.scale(scale,scale)
        val ink=Color.rgb(39,53,60)
        val base=listOf(0x368777,0x426D9C,0xB34B48,0xB3C1C4,0xE2E5E3,0x384950)[s.paint] or (0xff shl 24)
        fun rounded(x:Float,y:Float,w:Float,h:Float,color:Int,radius:Float=6f){
            if(w<=0||h<=0)return
            paint.shader=null;paint.style=Paint.Style.FILL;paint.color=color;c.drawRoundRect(x,y,x+w,y+h,radius,radius,paint)
        }
        fun line(x:Float,y:Float,z:Float,w:Float,color:Int,thick:Float=3f){
            paint.shader=null;paint.style=Paint.Style.FILL;paint.color=color;paint.strokeWidth=thick;paint.strokeCap=Paint.Cap.ROUND;c.drawLine(x,y,z,w,paint)
        }
        fun gradient(path:android.graphics.Path,y1:Float,y2:Float,colors:IntArray){
            paint.style=Paint.Style.FILL;paint.color=colors[0];paint.shader=android.graphics.LinearGradient(0f,y1,0f,y2,colors,null,android.graphics.Shader.TileMode.CLAMP)
            c.drawPath(path,paint);paint.shader=null
        }
        if(angle==3){
            val trim=listOf(0x667B84,0x9E8A72,0xB8A58A)[s.cabin] or (0xff shl 24)
            val cabinWidth=s.width*.195f;val left=(540f-cabinWidth)/2;val right=540f-left
            val cabin=android.graphics.Path().apply{moveTo(left+26,26f);quadTo(left,29f,left,65f);lineTo(left,264f);quadTo(left,286f,left+25,286f);lineTo(right-25,286f);quadTo(right,286f,right,264f);lineTo(right,65f);quadTo(right,29f,right-26,26f);close()}
            gradient(cabin,26f,286f,intArrayOf(Color.rgb(101,116,122),ink));stroke(c,cabin,ink,2f)
            rounded(left+14,42f,cabinWidth-28,42f,tint(trim,Color.BLACK,.24f),11f)
            rounded(left+23,48f,96f,19f,ink)
            for(i in 0..2){paint.color=Color.rgb(188,211,217);c.drawCircle(left+40+i*26,57f,6f,paint)}
            paint.style=Paint.Style.STROKE;paint.color=Color.rgb(27,35,39);paint.strokeWidth=7f;c.drawCircle(left+69,90f,24f,paint);paint.style=Paint.Style.FILL
            line(left+46,90f,left+92,90f,ink,5f);line(left+69,90f,left+69,111f,ink,5f)
            paint.color=tint(trim,Color.BLACK,.4f);c.drawCircle(left+69,90f,8f,paint)
            val seatW=(cabinWidth-86f)/2f
            for(sx in listOf(left+19,right-19-seatW)){
                rounded(sx,122f,seatW,73f,tint(trim,Color.BLACK,.30f),12f)
                rounded(sx+7,130f,seatW-14,57f,trim,10f)
                rounded(sx+12,109f,seatW-24,24f,tint(trim,Color.WHITE,.12f),8f)
                line(sx+12,143f,sx+seatW-12,143f,tint(trim,Color.BLACK,.22f),1.5f)
                line(sx+12,163f,sx+seatW-12,163f,tint(trim,Color.BLACK,.22f),1.5f)
            }
            rounded(left+19,217f,cabinWidth-38,53f,tint(trim,Color.BLACK,.25f),12f)
            rounded(left+27,224f,cabinWidth-54,36f,trim,8f)
            for(i in 1..2){val sx=left+27+(cabinWidth-54)*i/3f;line(sx,225f,sx,259f,tint(trim,Color.BLACK,.27f),2f)}
            rounded(251f,102f,38f,96f,Color.rgb(65,77,83),7f)
            rounded(261f,113f,18f,31f,ink,3f);line(270f,128f,270f,112f,Color.rgb(183,195,198),3f)
            if(s.cabin>0)rounded(256f,157f,28f,29f,tint(trim,Color.WHITE,.12f),5f)
            if(s.cabin==2)rounded(243f,51f,54f,24f,Color.rgb(99,159,181),4f)
        }else{
            val front=angle==1
            val bw=s.width*.19f;val x=(540f-bw)/2f;val right=x+bw
            val floor=265f-v.clearance*.12f
            val roofY=(floor-s.height*.105f).coerceIn(34f,125f)
            val shoulder=(roofY+(floor-roofY)*.57f).coerceIn(roofY+45f,floor-52f)
            val wheelW=(v.tyreWidth*.12f).coerceIn(20f,42f)
            val wheelH=(v.wheelRadius*2f*.105f).coerceIn(48f,85f)
            val ground=(floor+v.clearance*.12f)
            paint.color=Color.argb(35,25,40,48);c.drawOval(x-18,ground-6,right+18,ground+12,paint)
            for(wx in listOf(x+4,right-wheelW-4)){
                rounded(wx,ground-wheelH,wheelW,wheelH,Color.rgb(32,40,45),8f)
                for(i in 1..3)line(wx+5,ground-wheelH+12*i,wx+wheelW-5,ground-wheelH+12*i,Color.rgb(57,66,70),1.2f)
            }
            val inset=if(s.base in 5..7)30f else 42f
            val cabin=android.graphics.Path().apply{
                moveTo(x+12,shoulder+9);quadTo(x+inset,roofY+4,x+inset+18,roofY)
                lineTo(right-inset-18,roofY+s.roof*2f);quadTo(right-inset,roofY+4,right-12,shoulder+9);close()
            }
            gradient(cabin,roofY,shoulder,intArrayOf(tint(base,Color.WHITE,.48f),base));stroke(c,cabin,ink,2f)
            val glass=android.graphics.Path().apply{
                moveTo(x+23,shoulder-3);quadTo(x+inset+7,roofY+10,x+inset+23,roofY+10)
                lineTo(right-inset-23,roofY+10+s.roof*2f);quadTo(right-inset-7,roofY+10,right-23,shoulder-3);close()
            }
            gradient(glass,roofY,shoulder,intArrayOf(Color.rgb(188,214,223),Color.rgb(78,112,127),Color.rgb(46,65,76)));stroke(c,glass,ink,2f)
            c.save();c.clipPath(glass);line(x+inset+29,roofY+4,x+inset+70,shoulder+5,Color.argb(75,255,255,255),13f);c.restore()
            if(front){line(270f,shoulder-5,235f,shoulder-17,ink,2f);line(281f,shoulder-5,316f,shoulder-17,ink,2f)}
            rounded(x-13,shoulder-14,34f,16f,tint(base,Color.BLACK,.18f));rounded(right-21,shoulder-14,34f,16f,tint(base,Color.BLACK,.18f))
            val body=android.graphics.Path().apply{
                moveTo(x+8,shoulder);quadTo(x,shoulder+14,x,shoulder+32);lineTo(x+3,floor-9)
                quadTo(x+5,floor,x+18,floor);lineTo(right-18,floor);quadTo(right-5,floor,right-3,floor-9);lineTo(right,shoulder+32);quadTo(right,shoulder+14,right-8,shoulder);close()
            }
            gradient(body,shoulder,floor,intArrayOf(tint(base,Color.WHITE,.38f),base,tint(base,Color.BLACK,.38f)));stroke(c,body,ink,2f)
            line(x+14,shoulder+12,right-14,shoulder+12,tint(base,Color.WHITE,.35f),2f)
            val bumperH=12f+s.bumper*4f
            rounded(x+9,floor-bumperH-3,bw-18,bumperH,Color.rgb(52,65,71),5f)
            if(front){
                val grillW=(bw*.31f);val gx=(540-grillW)/2
                rounded(gx,shoulder+25,grillW,28f,ink,4f)
                if(s.grille!=1)for(i in 1..4)line(gx+5,shoulder+25+i*5,gx+grillW-5,shoulder+25+i*5,Color.rgb(147,168,174),1.4f)
                if(s.grille!=0)for(i in 1..8)line(gx+i*grillW/9,shoulder+29,gx+i*grillW/9,shoulder+49,Color.rgb(147,168,174),1.4f)
            }else{
                line(x+17,shoulder+28,right-17,shoulder+28,tint(base,Color.BLACK,.33f),2f)
                if(s.spoiler>0)rounded(x+8,shoulder-8-s.spoiler*7,bw-16,8f,ink,4f)
            }
            val lampW=bw*.18f
            for(lx in listOf(x+17,right-17-lampW)){
                val lamp=if(front)Color.rgb(245,238,194)else Color.rgb(183,48,42)
                val ly=shoulder+23
                if(s.lights==1){paint.color=ink;c.drawCircle(lx+lampW/2,ly+13,17f,paint);paint.color=lamp;c.drawCircle(lx+lampW/2,ly+13,14f,paint)}
                else{val lh=if(s.lights==2)11f else 23f;rounded(lx-2,ly-2,lampW+4,lh+4,ink,5f);rounded(lx,ly,lampW,lh,lamp,4f);line(lx+4,ly+3,lx+lampW-4,ly+3,tint(lamp,Color.WHITE,.55f),1.5f)}
            }
            rounded(240f,floor-bumperH-22,60f,14f,Color.rgb(220,227,229),2f)
            if(!front)rounded(right-48,floor+1,19f,5f,Color.rgb(92,105,109),2f)
        }
        paint.shader=null;paint.style=Paint.Style.FILL;paint.color=ink;paint.textSize=13f;paint.textAlign=Paint.Align.LEFT
        c.drawText(if(angle==3)listOf("Базовый салон","Комфорт","Премиум")[s.cabin] else if(angle==1)"Спереди" else "Сзади",18f,307f,paint)
        c.restore()
    }
}

/** Original live transmission diagram; gear radii are illustrative, not tooth geometry. */
class TransmissionPreview(context:android.content.Context):View(context){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG);private var design:TransmissionDesign?=null
    fun update(d:TransmissionDesign?){design=d;contentDescription=d?.let{"Схема трансмиссии · ${it.type.title}, ${it.torqueLimit} Н·м"}?:"Проверьте параметры";invalidate()}
    override fun onDraw(c:Canvas){
        super.onDraw(c);c.drawColor(Color.rgb(244,247,247));val d=design?:return
        val scale=minOf(width/460f,height/250f);if(scale<=0)return;c.save();c.translate((width-460*scale)/2,(height-250*scale)/2);c.scale(scale,scale)
        val ink=Color.rgb(48,65,73)
        fun rect(x:Float,y:Float,w:Float,h:Float,rgb:Int){paint.shader=null;paint.style=Paint.Style.FILL;paint.color=rgb or (0xff shl 24);c.drawRoundRect(x,y,x+w,y+h,5f,5f,paint)}
        fun metal(x:Float,y:Float,w:Float,h:Float){
            paint.style=Paint.Style.FILL;paint.shader=android.graphics.LinearGradient(0f,y,0f,y+h,intArrayOf(Color.rgb(225,234,236),Color.rgb(128,148,157),Color.rgb(190,204,208)),null,android.graphics.Shader.TileMode.CLAMP)
            c.drawRoundRect(x,y,x+w,y+h,5f,5f,paint);paint.shader=null
        }
        fun disk(x:Float,y:Float,r:Float,teeth:Boolean){
            val path=android.graphics.Path()
            val n=if(teeth)20 else 48
            for(i in 0 until n*4){val t=i*2*Math.PI/(n*4);val radius=if(teeth&&i%4 in 1..2)r else if(teeth)r*.86f else r;val px=x+(radius*kotlin.math.cos(t)).toFloat();val py=y+(radius*kotlin.math.sin(t)).toFloat();if(i==0)path.moveTo(px,py)else path.lineTo(px,py)}
            path.close();paint.color=ink;c.drawPath(path,paint)
            paint.shader=android.graphics.LinearGradient(x-r,y-r,x+r,y+r,intArrayOf(Color.rgb(228,235,236),Color.rgb(100,125,137),Color.rgb(199,212,216)),null,android.graphics.Shader.TileMode.CLAMP)
            c.drawCircle(x,y,r*.79f,paint);paint.shader=null
            paint.color=Color.rgb(71,93,103);c.drawCircle(x,y,r*.48f,paint)
            paint.color=Color.rgb(187,203,208);c.drawCircle(x,y,r*.29f,paint)
            paint.color=ink;c.drawCircle(x,y,r*.12f,paint)
        }
        fun caption(text:String,x:Float,y:Float,size:Float=12f){paint.shader=null;paint.color=ink;paint.textSize=size;paint.textAlign=Paint.Align.CENTER;c.drawText(text,x,y,paint)}
        caption(d.type.title+" · условный разрез",230f,19f,15f)
        rect(15f,34f,430f,168f,0x40525A);metal(22f,41f,416f,154f);rect(34f,52f,392f,132f,0x344750)
        for(x in listOf(27f,433f))for(y in listOf(45f,191f)){paint.color=ink;c.drawCircle(x,y,4f,paint);paint.color=Color.rgb(207,219,222);c.drawCircle(x,y,2f,paint)}
        if(d.type==TransmissionType.CVT){
            val a=30f+d.first/100f;val z=30f+d.last/100f
            disk(133f,103f,a,false);disk(327f,137f,z,false)
            paint.color=Color.rgb(54,135,119);paint.strokeWidth=8f;paint.strokeCap=Paint.Cap.ROUND
            c.drawLine(133f,103f-a,327f,137f-z,paint);c.drawLine(133f,103f+a,327f,137f+z,paint)
            caption("${d.first/100.0} – ${d.last/100.0}",230f,218f)
        }else{
            metal(38f,89f,384f,10f);metal(38f,143f,384f,10f)
            for((i,ratio) in d.ratios.withIndex()){
                val x=66f+i*(328f/(d.gears-1));val a=(11+ratio*4).toFloat().coerceIn(13f,31f)
                disk(x,94f,a,true);disk(x,148f,54f-a,true)
                caption((i+1).toString(),x,218f,13f)
            }
            if(d.type!=TransmissionType.MANUAL)caption(if(d.type==TransmissionType.DCT)"DCT · условная схема" else "АКПП · условная схема",230f,234f,11f)
        }
        caption("${d.torqueLimit} Н·м · главная пара ${d.finalDrive/100.0}",230f,247f,11f)
        c.restore();paint.shader=null
    }
}

/** Original live vector model; isometric exterior and schematic section. */
class EngineDynoView(context:android.content.Context):View(context){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG);private var design:EngineDesign?=null
    fun update(d:EngineDesign?){design=d;invalidate()}
    override fun onDraw(c:Canvas){super.onDraw(c);c.drawColor(Color.rgb(224,231,234));val d=design?:return;val points=d.dyno();val scale=minOf(width/360f,height/150f);if(scale<=0)return;c.save();c.translate((width-360*scale)/2,(height-150*scale)/2);c.scale(scale,scale);paint.strokeWidth=1f;paint.color=Color.DKGRAY;c.drawLine(35f,112f,340f,112f,paint);c.drawLine(35f,22f,35f,112f,paint);val max=points.maxOf{maxOf(it.torque,it.power)}
        fun x(r:Int)=35f+305f*(r-1000)/(d.rpm-1000)
        for(power in listOf(false,true)){paint.color=if(power)Color.rgb(37,103,158)else Color.rgb(32,128,100);paint.strokeWidth=2f;for((a,b) in points.zipWithNext()){c.drawLine(x(a.rpm),112f-90f*((if(power)a.power else a.torque)/max).toFloat(),x(b.rpm),112f-90f*((if(power)b.power else b.torque)/max).toFloat(),paint)}};paint.textSize=10f;paint.color=Color.DKGRAY;c.drawText("${max.toInt()}",2f,25f,paint);c.drawText("1000",35f,125f,paint);c.drawText("${d.rpm} об/мин",275f,125f,paint);paint.color=Color.rgb(37,103,158);c.drawText("Мощность, л.с.",35f,143f,paint);paint.color=Color.rgb(32,128,100);c.drawText("Момент, Н·м",200f,143f,paint);c.restore()}
}
class EnginePreview(context:android.content.Context):View(context){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private var model:EngineVisual?=null
    var cutaway=false;set(value){field=value;invalidate()}
    var phase=0.0;set(value){field=value;cutaway=true;invalidate()}
    fun update(d:EngineDesign?){model=d?.let{EngineVisual(it)};contentDescription=d?.let{"${it.layout.name}, ${it.displacement} см³, ${EngineVisual(it).valveLabel}, ${it.bore} × ${it.stroke} мм"}?:"Проверьте параметры";invalidate()}
    private fun color(rgb:Int){paint.shader=null;paint.color=rgb or (0xff shl 24);paint.style=Paint.Style.FILL}
    private fun rect(c:Canvas,x:Float,y:Float,w:Float,h:Float,rgb:Int){color(rgb);c.drawRect(x,y,x+w,y+h,paint)}
    private fun line(c:Canvas,x:Float,y:Float,z:Float,w:Float,rgb:Int,thick:Float=3f){color(rgb);paint.strokeWidth=thick;paint.strokeCap=Paint.Cap.ROUND;c.drawLine(x,y,z,w,paint)}
    private fun circle(c:Canvas,x:Float,y:Float,r:Float,rgb:Int){color(rgb);c.drawCircle(x,y,r,paint)}
    private fun poly(c:Canvas,p:FloatArray,rgb:Int){val path=android.graphics.Path();path.moveTo(p[0],p[1]);for(i in 2 until p.size step 2)path.lineTo(p[i],p[i+1]);path.close();color(rgb);c.drawPath(path,paint)}
    private fun text(c:Canvas,s:String,x:Float,y:Float,size:Float=12f){color(0x344750);paint.textSize=size;paint.textAlign=Paint.Align.CENTER;c.drawText(s,x,y,paint)}
    private fun block(c:Canvas,x:Float,y:Float,w:Float,h:Float,depth:Float,front:Int,top:Int,side:Int){
        if(w<=0||h<=0)return
        val dx=depth*.62f;val dy=depth*.35f
        fun shade(rgb:Int,amount:Float):Int{
            fun component(v:Int)=if(amount>=0)(v+(255-v)*amount).toInt()else(v*(1+amount)).toInt()
            return Color.rgb(component((rgb shr 16) and 255),component((rgb shr 8) and 255),component(rgb and 255))
        }
        fun face(points:FloatArray,rgb:Int,from:Float,to:Float){
            val path=android.graphics.Path().apply{moveTo(points[0],points[1]);for(i in 2 until points.size step 2)lineTo(points[i],points[i+1]);close()}
            paint.style=Paint.Style.FILL;paint.shader=android.graphics.LinearGradient(0f,from,0f,to,intArrayOf(shade(rgb,.24f),shade(rgb,-.19f)),null,android.graphics.Shader.TileMode.CLAMP)
            c.drawPath(path,paint);paint.shader=null;paint.color=shade(rgb,-.42f);paint.style=Paint.Style.STROKE;paint.strokeWidth=1.5f;paint.strokeJoin=Paint.Join.ROUND;c.drawPath(path,paint);paint.style=Paint.Style.FILL
        }
        face(floatArrayOf(x,y,x+dx,y-dy,x+w+dx,y-dy,x+w,y),top,y-dy,y)
        face(floatArrayOf(x+w,y,x+w+dx,y-dy,x+w+dx,y+h-dy,x+w,y+h),side,y-dy,y+h)
        face(floatArrayOf(x,y,x+w,y,x+w,y+h,x,y+h),front,y,y+h)
        if(h>=20f&&w>=24f){
            for(bx in listOf(x+8f,x+w-8f)){circle(c,bx,y+7f,3.8f,0x394A53);circle(c,bx,y+6.5f,2.1f,0xC5D0D3)}
            line(c,x+3f,y+h-3f,x+w-3f,y+h-3f,shade(front,-.32f) and 0xffffff,1.8f)
        }
    }
    private fun drawRotary(c:Canvas,m:EngineVisual,scene:Float){
        val d=m.design;val r=d.bore.toFloat();val e=r/5;val cy=145f;val offset=r+e+18;val half=scene/2
        for(i in 0..1){val cx=half+(if(i==0)-offset else offset);val outline=android.graphics.Path()
            for(j in 0..180){val t=j*2*Math.PI/180;val x=cx+(r*kotlin.math.cos(t)+e*kotlin.math.cos(3*t)).toFloat();val y=cy+(r*kotlin.math.sin(t)+e*kotlin.math.sin(3*t)).toFloat();if(j==0)outline.moveTo(x,y)else outline.lineTo(x,y)};outline.close();if(!cutaway){c.save();c.translate(d.stroke*.22f,-d.stroke*.16f);color(0x40525A);c.drawPath(outline,paint);c.restore()};color(if(cutaway)0x344750 else 0x71858B);c.drawPath(outline,paint)
            if(cutaway){val pts=m.rotorPoints(phase,i);poly(c,pts.flatMap{listOf(cx+it.first.toFloat(),cy+it.second.toFloat())}.toFloatArray(),0xB4C3C6);circle(c,cx,cy,9f,0x263841);for(v in pts)circle(c,cx+v.first.toFloat(),cy+v.second.toFloat(),3f,0x368777)}else{circle(c,cx,cy,r*.48f,0xA9BBC0);circle(c,cx,cy,12f,0x344750);for(j in 0..5){val a=j*Math.PI/3;circle(c,cx+(r*.65*kotlin.math.cos(a)).toFloat(),cy+(r*.65*kotlin.math.sin(a)).toFloat(),4f,0x344750)}}
        };text(c,"R2 · Ванкель · ${d.displacement} см³",half,20f,15f);text(c,if(cutaway)"Роторы и эксцентриковый вал (схема)" else "Два корпуса · ${d.stroke} мм · ${m.fuelLabel}",half,278f)
    }
    private fun drawBanked(c:Canvas,m:EngineVisual,scene:Float,cylinders:List<CylinderVisual>){
        val d=m.design;val length=m.blockLength.toFloat();val start=(scene-length)/2;val bw=d.bore*.78f
        text(c,"${d.layout.name} · ${d.layout.bankAngle}° · ${m.valveLabel}",scene/2,18f,15f)
        for(bank in 0..1){val y=if(bank==0)42f else 157f;val group=cylinders.filter{it.bank==bank}
            if(!cutaway){block(c,start,y+22,length,58f,36f,0x697C85,0xA9BBC0,0x485D67);block(c,start,y,length,22f,36f,0x344750,0x647D83,0x293A43)}else{rect(c,start,y,length,85f,0x71858B);line(c,start,y+76,start+length,y+76,0x344750,7f)}
            for(v in group){val cx=start+v.center.toFloat();if(cutaway){rect(c,cx-bw/2,y+5,bw,58f,0x334A54);val py=y+55-v.piston.toFloat()*40/d.stroke;rect(c,cx-bw/2+4,py,bw-8,9f,0xA9BEC3);val ex=cx+v.crankX.toFloat()*.32f;val ey=y+76-v.crankY.toFloat()*.22f;line(c,cx,py+8,ex,ey,0xB4C3C6,5f);circle(c,ex,ey,4f,0xD5DFE0);for(j in 0 until v.valves){val vx=cx-bw*.4f+(j+.5f)*bw*.8f/v.valves;line(c,vx,y+3,vx,y+10,0xB6C7C9,3f)}}else{rect(c,cx-bw/2,y+27,bw,45f,0x4C626D);circle(c,cx,y+10,4f,0xBBC8CB);line(c,cx,y+37,cx+6,y+65,0xB0BEC2,7f)}}
            if(d.cam!=CamLayout.BASE){line(c,start+5,y+4,start+length-5,y+4,0xA9BBC0,3f);if(d.cam==CamLayout.DOHC)line(c,start+5,y+14,start+length-5,y+14,0xA9BBC0,3f);if(d.vvt)circle(c,start+length-7,y+9,6f,0x368777)}
        }
        val ax=58f;val ay=142f;for(sign in listOf(-1,1)){c.save();c.rotate(sign*d.layout.bankAngle/2f,ax,ay);rect(c,ax-12,ay-42,24f,35f,0x71858B);rect(c,ax-14,ay-47,28f,7f,0x344750);c.restore()};circle(c,ax,ay,7f,0x344750);text(c,"${d.layout.bankAngle}°",ax,ay+24,12f)
        if(d.injection)line(c,start,143f,start+length,143f,0x368777,6f)else rect(c,scene/2-14,132f,28f,19f,0x86999F)
        if(d.turbo){circle(c,start+length+22,143f,17f,0x40525A);circle(c,start+length+22,143f,9f,0xA9BBC0)}
        text(c,if(cutaway)"Разрез двух рядов цилиндров (схема)" else "Два ряда цилиндров · ${m.fuelLabel}",scene/2,263f);text(c,d.cam.title+(if(d.vvt)" · VVT" else "")+(if(d.turbo)" · Turbo ${d.boostKpa} кПа" else ""),scene/2,283f)
    }
    override fun onDraw(c:Canvas){super.onDraw(c);c.drawColor(Color.rgb(244,247,247));val m=model;if(m==null){text(c,"Проверьте параметры",width/2f,height/2f,14f*resources.displayMetrics.density);return};val scene=maxOf(530f,m.blockLength.toFloat()+m.blockWidth.toFloat()*.62f+70);val scale=minOf(width/scene,height/300f);if(scale<=0)return;c.save();c.translate((width-scene*scale)/2,(height-300*scale)/2);c.scale(scale,scale)
        val length=m.blockLength.toFloat();val depth=m.blockWidth.toFloat();val x=(scene-length-depth*.62f)/2;val d=m.design;val cylinders=m.cylinders(phase)
        if(d.rotary){drawRotary(c,m,scene);c.restore();return}
        if(d.layout.banks==2){drawBanked(c,m,scene,cylinders);c.restore();return}
        if(!cutaway){val y=135f;val h=m.blockHeight.toFloat()*.62f
            block(c,x+10,y+h,length-20,25f,depth*.90f,0x40525A,0x7C8C92,0x2F414A)
            block(c,x,y,length,h,depth,0x697C85,0xA9BBC0,0x485D67)
            block(c,x-4,y-22,length+8,22f,depth+5,0x889BA1,0xCED9DA,0x617780)
            block(c,x+8,y-48,length-16,26f,depth*.80f,0x344750,0x647D83,0x293A43);if(d.cam!=CamLayout.BASE){line(c,x+15,y-40,x+length-15,y-40,0xA9BBC0,4f);if(d.cam==CamLayout.DOHC)line(c,x+15,y-29,x+length-15,y-29,0xA9BBC0,4f);if(d.vvt)circle(c,x+length-16,y-34,8f,0x368777)}
            for(v in cylinders){val cx=x+v.center.toFloat();val bw=d.bore*.62f;rect(c,cx-bw/2,y+12,bw,h-22,0x4C626D);for(k in 0..2)rect(c,cx-bw/2+4,y+17+k*13,bw-8,3f,0x93A5AB);circle(c,cx,y-34,4f,0xBBC8CB);line(c,cx,y+3,cx-8,y+46,0xB0BEC2,10f);line(c,cx-8,y+46,cx+3,y+60,0x86999F,10f)}
            line(c,x+10,y+60,x+length-10,y+60,0xB0BEC2,13f)
            if(d.diesel&&!d.injection){block(c,x+12,y-18,38f,22f,25f,0x697B81,0xD5D9D3,0x40525A);for(v in cylinders)line(c,x+30,y-18,x+v.center.toFloat(),y+5,0xB0BEC2,3f)}else if(d.injection){line(c,x+12,y-20,x+length-12,y-20,0x368777,7f);for(v in cylinders)line(c,x+v.center.toFloat(),y-20,x+v.center.toFloat(),y+5,0x368777,5f)}else block(c,x+length*.43f,y-65,44f,19f,38f,0xA0A8A6,0xD5D9D3,0x697B81)
            val pulley=x+length+depth*.62f*.56f;circle(c,pulley,y+h*.63f,23f,0x263841);circle(c,pulley,y+h*.63f,14f,0x71858B);circle(c,pulley,y+h*.63f,5f,0xC4CFD0)
            if(d.turbo){val tx=x+length*.78f;circle(c,tx,y+h+8,19f,0x40525A);circle(c,tx,y+h+8,12f,0xA9BBC0);circle(c,tx,y+h+8,5f,0x344750);line(c,tx+15,y+h+8,tx+30,y+h-12,0x71858B,9f)}
            text(c,"${d.layout.name} • ${m.valveLabel}${if(d.turbo)" • Turbo" else ""}",x+length*.5f,22f,15f);text(c,m.fuelLabel+" · "+d.cam.title+(if(d.vvt)" · VVT" else "")+(if(d.turbo)" · ${d.boostKpa} кПа" else ""),scene/2,278f)
        }else{val start=(scene-length)/2;val crankY=242f;val k=.92f;val radius=m.radius.toFloat()*k;val bottom=crankY-(m.rod-m.radius).toFloat()*k;val top=bottom-d.stroke*k-20
            rect(c,start-6,top-12,length+12,crankY-top+29,0x71858B);rect(c,start-9,top-24,length+18,18f,0x344750);line(c,start,crankY,start+length,crankY,0x344750,9f)
            for(v in cylinders){val cx=start+v.center.toFloat();val bw=d.bore*.89f;val pistonY=bottom-v.piston.toFloat()*k;rect(c,cx-bw/2,top,bw,bottom-top+9,0xD7E0E2);rect(c,cx-bw/2+4,top+3,bw-8,bottom-top+4,0x334A54);val px=cx+v.crankX.toFloat()*k;val py=crankY-v.crankY.toFloat()*k;circle(c,cx,crankY,radius+4,0x4A6069);line(c,cx,crankY,px,py,0xB4C3C6,9f);line(c,cx,pistonY,px,py,0xB4C3C6,7f);circle(c,px,py,5f,0xD5DFE0);rect(c,cx-bw/2+6,pistonY-8,bw-12,16f,0xA9BEC3);rect(c,cx-bw/2+6,pistonY-5,bw-12,3f,0x344750);for(j in 0 until v.valves){val vx=cx-bw*.34f+(j+.5f)*bw*.68f/v.valves;line(c,vx,top-17,vx,top+3,0xB6C7C9,3f);line(c,vx-4,top+3,vx+4,top+3,0xB6C7C9,3f)};if(d.injection||d.diesel)circle(c,cx,top-5,3f,0x368777)}
            text(c,"Разрез · ${d.bore} × ${d.stroke} мм · ${m.valveLabel}",scene/2,291f)
        };c.restore()
    }
}

/** Native widgets fitted uniformly into the approved 1440 × 810 composition. */
class DesignStage(context:android.content.Context):android.view.ViewGroup(context){
    private data class Slot(val view:View,val x:Int,val y:Int,val w:Int,val h:Int,val text:Int)
    private val slots=mutableListOf<Slot>()
    fun put(view:View,x:Int,y:Int,w:Int,h:Int,text:Int=0){slots+=Slot(view,x,y,w,h,text);addView(view,LayoutParams(0,0))}
    override fun onMeasure(widthMeasureSpec:Int,heightMeasureSpec:Int){
        val w=MeasureSpec.getSize(widthMeasureSpec);val h=MeasureSpec.getSize(heightMeasureSpec);setMeasuredDimension(w,h);val vp=DesignViewport(w,h)
        for(slot in slots){val b=vp.bounds(slot.x,slot.y,slot.w,slot.h);val view=slot.view
            if(view is TextView && slot.text>0){val size=(slot.text*vp.scale).coerceAtLeast(1f);if(kotlin.math.abs(view.textSize-size)>0.1f)view.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,size)}
            if(view is LinearLayout && view.id==R.id.navigation){for(i in 0 until view.childCount){val child=view.getChildAt(i) as? Button?:continue;val size=(20*vp.scale).coerceAtLeast(1f);if(kotlin.math.abs(child.textSize-size)>0.1f)child.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,size);val d=child.compoundDrawables[1];val iconSize=(34*vp.scale).toInt().coerceAtLeast(1);if(d!=null && d.bounds.width()!=iconSize){d.setBounds(0,0,iconSize,iconSize);child.setCompoundDrawables(null,d,null,null)};child.compoundDrawablePadding=(7*vp.scale).toInt()}}
            view.measure(MeasureSpec.makeMeasureSpec(b.right-b.left,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(b.bottom-b.top,MeasureSpec.EXACTLY))
        }
    }
    override fun onLayout(changed:Boolean,l:Int,t:Int,r:Int,b:Int){val vp=DesignViewport(r-l,b-t);for(slot in slots){val rect=vp.bounds(slot.x,slot.y,slot.w,slot.h);slot.view.layout(rect.left,rect.top,rect.right,rect.bottom)}}
}
