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
    override fun onCreate(state: Bundle?) { super.onCreate(state); applyScreenSetting();menu() }
    override fun onResume() { super.onResume();foreground=true;clock.rebase(SystemClock.elapsedRealtime());handler.removeCallbacks(timer);handler.postDelayed(timer,250) }
    override fun onPause() { foreground=false;handler.removeCallbacks(timer);clock.rebase(SystemClock.elapsedRealtime());safe { save() };super.onPause() }
    private fun save() { game?.let { check(prefs.edit().putString("world",it.encode()).putLong("clock_elapsed",clock.elapsed).commit()) { "Не удалось сохранить игру" } } }
    private fun applyScreenSetting(){if(prefs.getBoolean("keep_screen",false))window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)}
    private fun safe(block:()->Unit) { try { block() } catch(e:Exception) { Toast.makeText(this,e.message ?: "Ошибка операции",Toast.LENGTH_LONG).show() } }
    private fun click(id:Int, action:()->Unit) { findViewById<View>(id).setOnClickListener { safe(action) } }
    private fun menu() { inOffice=false;pendingNews.clear();clock.rebase(SystemClock.elapsedRealtime());if(edition==Edition.automotive)automotiveMenu() else setContentView(R.layout.menu)
        click(R.id.new_game) { if(edition==Edition.automotive)countryStart() else form("Новая игра (заменит сохранение)") { box -> val n=input(box,"Название компании"); button(box,"Создать") { val next=Game(edition,n.text.toString().trim(),if(edition==Edition.automotive)1980 else 2000);game=next;clock.restore(0);pendingNews.clear();save();close();office() } } }
        findViewById<Button>(R.id.continue_game).isEnabled=prefs.contains("world")
        click(R.id.continue_game) { game=Game.decode(edition,prefs.getString("world",null)!!);clock.restore(prefs.getLong("clock_elapsed",0).coerceIn(0,clock.monthMillis-1));office() }
        click(R.id.settings) { if(edition==Edition.automotive)automotiveSettings(false) else form("Настройки") { box -> box.addView(CheckBox(this).apply { text="Не выключать экран";isChecked=prefs.getBoolean("keep_screen",false);setOnCheckedChangeListener{_,value->prefs.edit().putBoolean("keep_screen",value).apply();applyScreenSetting()} }) } }
    }
    private fun designText(text:String="",id:Int=View.NO_ID,muted:Boolean=false,bold:Boolean=false):TextView=TextView(this).apply{
        this.id=id;this.text=text;setTextColor(getColor(if(muted)R.color.game_muted else R.color.game_ink));gravity=android.view.Gravity.CENTER_VERTICAL;includeFontPadding=false
        if(bold)setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL));maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END
    }
    private fun flatButton(title:String,id:Int=View.NO_ID,primary:Boolean=false):Button=Button(this).apply{
        this.id=id;text=title;isAllCaps=false;includeFontPadding=false;setPadding(0,0,0,0);minWidth=0;minHeight=0;minimumWidth=0;minimumHeight=0;elevation=0f;stateListAnimator=null;backgroundTintList=null;setTextColor(getColor(if(primary)android.R.color.white else R.color.game_ink));setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));maxLines=1
        val shape=android.graphics.drawable.GradientDrawable().apply{setColor(getColor(if(primary)R.color.game_blue else R.color.game_surface));cornerRadius=4*resources.displayMetrics.density}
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
        
        stage.put(ImageView(this).apply{id=R.id.office_art;setImageResource(R.drawable.approved_office);scaleType=ImageView.ScaleType.FIT_CENTER;contentDescription="Офис компании"},363,112,950,551)
        stage.put(LinearLayout(this).apply{id=R.id.navigation;orientation=LinearLayout.HORIZONTAL;gravity=android.view.Gravity.CENTER},88,694,1260,90)
    }
    private fun countryStart(companyName:String="",country:Country=Country.US){form("Новая игра"){b->
        val row=split(b);val left=column(row,1f);val right=column(row,1f)
        heading(left,"Создайте свою компанию");val name=input(left,"Название компании",companyName)
        valueRow(left,"Страна основания",country.nameAt(0));button(left,"Выбрать страну"){countryPicker(name.text.toString(),country)}
        heading(right,"1980");label(right,"Небольшая компания · доллар США (игровой расчёт)");valueRow(right,"Начальный бюджет",money(150000L));valueRow(right,"Мастерская","10 машин / мес.");valueRow(right,"Первый автосалон","10 машин / мес.");illustration(right,0)
        divider(b);label(b,"Январь 1980 · стандартный старт");if(prefs.contains("world"))label(b,"Создание компании заменит существующее сохранение.")
        button(b,"Создать компанию"){val next=Game(edition,name.text.toString().trim(),1980,true,country,true,true);game=next;clock.restore(0);pendingNews.clear();save();close();office()}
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
    private fun close() { dialog?.dismiss() }
    private fun form(title:String, pause:Boolean=false, fill:(LinearLayout)->Unit) { close();val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(16,8,16,8) };fill(box);val scroll=ScrollView(this).apply{addView(box)};val d=if(edition==Edition.automotive && (!pause || title=="Настройки")){Dialog(this,R.style.GameTheme).apply{val root=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.VERTICAL;setPadding(16,12,16,12);setBackgroundColor(getColor(R.color.game_surface))};val top=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.HORIZONTAL;gravity=android.view.Gravity.CENTER_VERTICAL};top.addView(designText("‹  ${if(inOffice)"Офис" else "Назад"}",bold=true).apply{textSize=16f;setTextColor(getColor(R.color.game_blue));setPadding(4,8,16,8);minimumHeight=(48*resources.displayMetrics.density).toInt();isClickable=true;isFocusable=true;setOnClickListener{if(pause&&title=="Настройки")automotivePause()else close()}},LinearLayout.LayoutParams(0,-2,1f));top.addView(designText((if(inOffice)game else null)?.let{"${it.date}  •  ${money((it.cash).toLong())}"}?:"Январь 1980",bold=true).apply{textSize=16f},LinearLayout.LayoutParams(-2,-2));root.addView(top);root.addView(designText(title,bold=true).apply{textSize=26f;setPadding(4,12,4,12)},LinearLayout.LayoutParams(-1,-2));root.addView(View(this@MainActivity).apply{setBackgroundColor(Color.rgb(197,209,213))},LinearLayout.LayoutParams(-1,1));root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f));setContentView(root)}}else AlertDialog.Builder(this).setTitle(title).setView(scroll).setNegativeButton("Закрыть",null).create();dialog=d;modal=true;clockBlocked=pause;clock.rebase(SystemClock.elapsedRealtime());d.setOnDismissListener { if(dialog===d){dialog=null;modal=false;clockBlocked=false;clock.rebase(SystemClock.elapsedRealtime())} };if(edition==Edition.automotive&&pause&&title=="Настройки")d.setOnCancelListener{automotivePause()};d.show();if(edition==Edition.automotive&&(!pause||title=="Настройки"))d.window?.setLayout(-1,-1) }
    private fun label(box:LinearLayout,text:String) { box.addView(TextView(this).apply { this.text=text;textSize=16f;if(edition==Edition.automotive)setTextColor(getColor(R.color.game_ink));setPadding(4,8,4,8) }) }
    private fun input(box:LinearLayout,hint:String,value:String="",number:Boolean=false):EditText = EditText(this).apply { this.hint=hint;setText(value);isSingleLine=true;if(number)inputType=InputType.TYPE_CLASS_NUMBER;box.addView(this) }
    private fun button(box:LinearLayout,title:String,action:()->Unit) { val v=if(edition==Edition.automotive)flatButton(title,primary=true).apply{minimumHeight=(44*resources.displayMetrics.density).toInt();setPadding(8,4,8,4);setTextSize(15f);maxLines=2;ellipsize=null}else Button(this).apply{text=title};v.setOnClickListener{safe(action)};box.addView(v,(if(box.orientation==LinearLayout.HORIZONTAL)LinearLayout.LayoutParams(0,-2,1f) else LinearLayout.LayoutParams(-1,-2)).apply{if(edition==Edition.automotive)setMargins(3,3,3,3)}) }
    private fun office() { inOffice=true;clock.rebase(SystemClock.elapsedRealtime());if(edition==Edition.automotive)automotiveOffice() else setContentView(R.layout.office);click(R.id.menu){pauseMenu()}
        click(R.id.headline){news()};click(R.id.office_art){company()}
        val nav=findViewById<LinearLayout>(R.id.navigation);val auto=edition==Edition.automotive
        if(auto)navButton(nav,"Компания",R.drawable.approved_nav_company){company()};navButton(nav,"Проекты",if(auto)R.drawable.approved_nav_products else R.drawable.nav_products){products()};navButton(nav,"Исследования",if(auto)R.drawable.approved_nav_research else R.drawable.nav_research){research()};navButton(nav,"Заводы",if(auto)R.drawable.approved_nav_factory else R.drawable.nav_factory){factory()};marketButton=navButton(nav,"Рынок",if(auto)R.drawable.approved_nav_market else R.drawable.nav_market){market()};navButton(nav,"Новости",if(auto)R.drawable.approved_nav_news else R.drawable.nav_news){news()};refresh()
    }
    private var marketButton:Button?=null
    private fun navButton(box:LinearLayout,title:String,icon:Int,action:()->Unit):Button=Button(this).apply{text=title;setCompoundDrawablesWithIntrinsicBounds(0,icon,0,0);compoundDrawablePadding=2;setOnClickListener{safe(action)}
        if(edition==Edition.automotive){background=android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22344750),null,android.graphics.drawable.ColorDrawable(Color.WHITE));backgroundTintList=null;elevation=0f;stateListAnimator=null;setTextColor(getColor(R.color.game_ink));compoundDrawableTintList=android.content.res.ColorStateList.valueOf(getColor(R.color.game_ink));setPadding(0,0,0,0);minWidth=0;minimumWidth=0;minHeight=0;minimumHeight=0;maxLines=1;gravity=android.view.Gravity.CENTER;setTextSize(12f)}
        box.addView(this,LinearLayout.LayoutParams(0,if(edition==Edition.automotive)-1 else -2,1f).apply{setMargins(3,0,3,0)})}
    /** Shared two-column layout for the remaining approved information screens. */
    private fun section(body:LinearLayout,names:List<String>,initial:Int=0,render:(Int,LinearLayout)->Unit){
        val row=split(body);val left=column(row,1f);val right=column(row,4f);val tabs=mutableListOf<TextView>()
        fun select(index:Int){tabs.forEachIndexed{i,v->v.setBackgroundColor(if(i==index)Color.rgb(217,232,226) else Color.TRANSPARENT);v.setTextColor(getColor(if(i==index)R.color.game_blue else R.color.game_ink))};right.removeAllViews();render(index,right)}
        names.forEachIndexed{i,title->tabs+=tab(left,title,i==initial){select(i)}};select(initial)
    }
    private fun heading(b:LinearLayout,title:String){b.addView(designText(title,bold=true).apply{setTextSize(21f);maxLines=2;setPadding(4,8,4,8)},LinearLayout.LayoutParams(-1,-2))}
    private fun valueRow(b:LinearLayout,key:String,value:String){val line=split(b);for((i,t) in listOf(key,value).withIndex())line.addView(designText(t,muted=i==0,bold=i==1).apply{setTextSize(15f);maxLines=3;setPadding(4,8,4,8);if(i==1)gravity=android.view.Gravity.END or android.view.Gravity.CENTER_VERTICAL},LinearLayout.LayoutParams(0,-2,1f));divider(b)}
    private fun money(v:Long)= "$"+String.format(java.util.Locale.US,"%,d",v).replace(',',' ')
    private fun eventDate(month:Int):String= "%02d.%d".format(month%12+1,game!!.startYear+month/12)
    private fun automotiveCompany(){form("Компания"){b->val g=game!!;section(b,listOf("Обзор","Финансы","История")){index,right->
        heading(right,g.owner);label(right,"${g.home.nameAt(g.month)} · основана в ${g.startYear} году")
        when(index){0->{val metrics=split(right);for((title,value) in listOf("Бюджет" to money(g.cash),"Продажи / мес." to g.projects.sumOf{it.lastSold}.toString(),"Всего продано" to g.projects.sumOf{it.sold}.toString())){val cell=column(metrics,1f);label(cell,title);heading(cell,value)};divider(right);valueRow(right,"В разработке",g.projects.count{it.stage<3}.toString());valueRow(right,"Выпущенные модели",g.projects.count{it.stage==3}.toString());valueRow(right,"Сборочная мощность","${g.capacity} / мес.");if(g.historical)valueRow(right,"Дилерская сеть","${g.dealerCapacity} / мес.");button(right,"Проекты"){products()};button(right,"Предприятия"){factory()}}
        1->{valueRow(right,"Доступные средства",money(g.cash));label(right,"Подробный финансовый отчёт пока не ведётся.")}
        else->{valueRow(right,"Начало кампании","Январь ${g.startYear}");for(p in g.projects) valueRow(right,p.name,listOf("Прототипирование","Готов к анонсу","Анонсирован","Выпущен")[p.stage]);button(right,"История технологий"){technologyHistory()}}};label(right,"Данные на момент выбора раздела.")
    }}}
    private fun automotiveMarket(){form("Рынок"){b->val g=game!!;section(b,listOf("Предложения (${g.inbox().size})","Поставщики","Покупатели","Договоры","Мировой рынок")){index,right->
        when(index){0->{heading(right,"Входящие предложения");val items=g.inbox();if(items.isEmpty())label(right,"Нет новых предложений");for((id,c) in items){val o=c.offer;heading(right,c.proposer);label(right,"${if(o.buyer==g.owner)"Поставка" else "Покупка"} · ${o.product}");label(right,"${o.quantity} шт. × ${money(o.price.toLong())} / мес. · ${c.periods} мес.");val actions=split(right);button(actions,"Отклонить"){g.answerIncoming(id,false);save();refresh();automotiveMarket()};button(actions,"Принять"){g.answerIncoming(id,true);save();refresh();automotiveMarket()};divider(right)};label(right,"Договор вступает в силу только после согласия.")}
        1->{heading(right,"Комплектующие");for((id,price,stock) in g.catalog())valueRow(right,g.catalogLabel(id),"${money(price.toLong())} · доступно $stock · у вас ${g.inventory(id)}");button(right,"Закупить комплектующие"){buyParts()};button(right,"Предложить поставку"){tradeForm(true,false)}}
        2->{heading(right,"Оптовые покупатели");label(right,Game.RIVAL);button(right,"Продать продукцию"){tradeForm(false,true)};button(right,"Предложить контракт"){tradeForm(false,false)}}
        3->{heading(right,"Договоры и разовые сделки");if(g.contracts().isEmpty()&&g.offers().isEmpty())label(right,"Нет договоров и сделок");for((_,c) in g.contracts()){valueRow(right,c.offer.product,"${c.state} · ${c.delivered}/${c.periods} поставок");label(right,"${c.offer.seller} → ${c.offer.buyer} · пропуски ${c.sellerMisses}/${c.buyerMisses}")};for((_,o) in g.offers())valueRow(right,o.product,"${o.quantity} шт. · ${o.state}")}
        else->{heading(right,"Рыночные данные");button(right,"Обзор рынка"){marketOverview()};if(g.historical&&g.home!=Country.LOCAL)button(right,"Мировой рынок"){worldMarket()};button(right,"Модели конкурента"){rivalCatalog()}}}
    }}}
    private fun automotiveNews(){form("Новости"){b->val g=game!!;section(b,listOf("Все события","Важные события","История технологий","Конкурент")){index,right->
        if(index==2){heading(right,"История технологий");button(right,"Открыть реестр"){technologyHistory()}}else if(index==3){heading(right,"Модели конкурента");button(right,"Открыть каталог"){rivalCatalog()}}else{val items=g.news.asReversed().filter{index==0||it.important}.take(100);if(items.isEmpty())label(right,"Нет событий");for(n in items){label(right,eventDate(n.month));label(right,n.text);divider(right)};label(right,"Последние 100 событий выбранного раздела.")}
    }}}
    private fun automotiveHistory(){form("История технологий"){b->val g=game!!;section(b,listOf("Все записи","Исследования","Продажи")){index,right->
        val items=g.milestones.asReversed().filter{(it.stage=="commercial"||it.company==g.owner)&&(index==0||index==1&&it.stage=="research"||index==2&&it.stage=="commercial")};if(items.isEmpty())label(right,"Нет подтверждённых записей");for(m in items)valueRow(right,"${eventDate(m.month)} · ${m.scope}","${m.company} · ${if(m.stage=="research")"Исследование" else if(m.stage=="commercial")"Продажа" else m.stage}");label(right,"Продажа не доказывает мировое технологическое первенство.");if(!g.verifiedHistory)label(right,"История старого сохранения неполная.")
    }}}
    private fun automotiveSettings(fromPause:Boolean){form("Настройки",fromPause){b->section(b,listOf("Общие","Экран")){index,right->
        if(index==0){valueRow(right,"Язык","Русский");label(right,"Скорость игрового времени не регулируется.")}else{heading(right,"Экран");right.addView(CheckBox(this).apply{text="Не выключать экран";isChecked=prefs.getBoolean("keep_screen",false);setOnCheckedChangeListener{_,value->prefs.edit().putBoolean("keep_screen",value).apply();applyScreenSetting()}})};button(right,"Готово"){if(fromPause)automotivePause()else close()}
    }}}
    private fun automotiveEvent(items:List<News>){close();val d=Dialog(this,R.style.GameTheme);val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16);setBackgroundColor(getColor(R.color.game_surface))};heading(root,"Важные события");divider(root);val content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};for(n in items){label(content,eventDate(n.month));label(content,n.text);divider(content)};root.addView(ScrollView(this).apply{addView(content)},LinearLayout.LayoutParams(-1,0,1f));val actions=split(root);button(actions,"Закрыть"){close()};button(actions,"Открыть рынок"){market()};d.setContentView(root);dialog=d;modal=true;clockBlocked=true;clock.rebase(SystemClock.elapsedRealtime());d.setOnDismissListener{if(dialog===d){dialog=null;modal=false;clockBlocked=false;clock.rebase(SystemClock.elapsedRealtime())}};d.show();d.window?.setLayout((resources.displayMetrics.widthPixels*.55f).toInt(),(resources.displayMetrics.heightPixels*.65f).toInt());d.window?.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);d.window?.setDimAmount(.32f)
    }
    private fun company(){if(edition==Edition.automotive){automotiveCompany();return};form("Компания"){b->val g=game!!;label(b,g.owner);if(g.historical)label(b,"Страна основания: ${g.home.nameAt(g.month)}");label(b,"Бюджет: ${money((g.cash).toLong())}");label(b,"В разработке: ${g.projects.count{it.stage<3}}; выпущено: ${g.projects.count{it.stage==3}}");label(b,"Продажи за месяц: ${g.projects.sumOf{it.lastSold}} шт.");button(b,"Проекты"){products()}}}
    private fun pauseMenu(){if(edition==Edition.automotive){automotivePause();return};form("Пауза",true){b->button(b,"Продолжить"){close()};button(b,"Сохранить"){save();Toast.makeText(this,"Игра сохранена",Toast.LENGTH_SHORT).show()};button(b,"Главное меню"){save();close();menu()}}}
    private fun automotivePause(){close();val d=Dialog(this,R.style.GameTheme);val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,16,24,16);background=android.graphics.drawable.GradientDrawable().apply{setColor(getColor(R.color.game_surface));cornerRadius=6*resources.displayMetrics.density}}
        label(root,"Пауза");divider(root);label(root,"Игровое время остановлено")
        fun action(title:String,primary:Boolean=false,run:()->Unit){val v=flatButton(title,primary=primary).apply{minimumHeight=(44*resources.displayMetrics.density).toInt();setTextSize(16f);setOnClickListener{safe(run)}};root.addView(v,LinearLayout.LayoutParams(-1,-2).apply{setMargins(8,6,8,6)})}
        action("Продолжить",true){close()};action("Сохранить игру"){save();Toast.makeText(this,"Игра сохранена",Toast.LENGTH_SHORT).show()};action("Настройки"){automotiveSettings(true)};action("Главное меню"){save();close();menu()}
        d.setContentView(root);dialog=d;modal=true;clockBlocked=true;clock.rebase(SystemClock.elapsedRealtime());d.setOnDismissListener{if(dialog===d){dialog=null;modal=false;clockBlocked=false;clock.rebase(SystemClock.elapsedRealtime())}};d.show();d.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));d.window?.setLayout((resources.displayMetrics.widthPixels*.49f).toInt(),-2);d.window?.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);d.window?.setDimAmount(.32f)
    }
    private fun refreshDate(){val g=game?:return;findViewById<TextView>(R.id.date).text=if(edition==Edition.automotive)"${clock.day(g.month,g.startYear)} ${listOf("января","февраля","марта","апреля","мая","июня","июля","августа","сентября","октября","ноября","декабря")[g.month%12]} ${g.year}" else "%02d.%s".format(clock.day(g.month,g.startYear),g.date)}
    private fun refresh() { val g=game!!;if(!inOffice)return;if(edition==Edition.automotive){
        findViewById<TextView>(R.id.budget).text="$"+g.cash.toString().reversed().chunked(3).joinToString(" ").reversed()
        findViewById<TextView>(R.id.office_status).text=g.projects.sumOf{it.sold}.toString()
        refreshDate();findViewById<TextView>(R.id.headline).text=g.news.lastOrNull()?.text?:"Нет новых событий"
        val history=g.salesHistory;val current=history.lastOrNull()?:0;val previous=history.getOrNull(history.size-2)
        findViewById<TextView>(R.id.sales).text="$current шт./мес."
        findViewById<TextView>(R.id.sales_delta).text=when{previous==null->"Недостаточно данных";previous==0->if(current==0)"Без изменений" else "+$current шт. к прошлому месяцу";else->"%+.0f%% к прошлому месяцу".format((current-previous)*100.0/previous)}
        findViewById<SalesGraph>(R.id.sales_graph).update(history,g.month);marketButton?.text=if(g.inbox().isEmpty())"Рынок" else "Рынок (${g.inbox().size})";return
        };findViewById<TextView>(R.id.budget).text="${g.owner}: ${money((g.cash).toLong())}";refreshDate();findViewById<TextView>(R.id.headline).text="Новости  •  "+(g.news.lastOrNull()?.text?:"Нет новых событий");findViewById<TextView>(R.id.sales).text="За месяц: ${g.projects.sumOf{it.lastSold}} шт.\n\n"+g.projects.filter{it.stage==3}.joinToString("\n\n") { "${it.name}\n${it.lastSold} шт.  |  склад ${it.stock}"+(if(g.historical)" · салон ${g.showroom(it.name)}" else "") };findViewById<TextView>(R.id.office_status).text="Проекты: ${g.projects.count{it.stage<3}}   •   Модели: ${g.projects.count{it.stage==3}}";findViewById<SalesGraph>(R.id.sales_graph).update(g.salesHistory);marketButton?.text=if(g.inbox().isEmpty())"Рынок" else "Рынок (${g.inbox().size})" }
    private fun advance() { val important=game!!.advance().filter{it.important};save();refresh();pendingNews.addAll(important) }
    private fun change(action:()->Unit) { action();save();refresh();close() }
    private fun research() { if(edition==Edition.automotive && game!!.historical){automotiveResearch();return};form("Исследования"){b->val g=game!!;label(b,if(g.researched)"Интеграция освоена" else if(g.researchDue>=0)"Осталось ${g.researchDue-g.month} мес." else "Интеграция: 500 USD, 2 месяца");if(g.researchDue<0)button(b,"Исследовать"){change{g.research()}}} }
    private fun products() { if(edition==Edition.automotive && game!!.historical){automotiveProjects();return};form("Продукты"){b->val g=game!!;if(g.historical){button(b,"Собственные кузова"){bodyCatalog()};button(b,"Компоненты и линии"){componentCatalog()}};for(k in edition.kinds)button(b,"Создать: $k"){designer(k)};for(p in g.projects){label(b,p.name+": "+listOf("Прототип","Готов","Анонсирован","Выпущен")[p.stage]);g.vehicleEstimate(p.name)?.let{label(b,"${it.segment(p.price,g.referencePrice)} · ${it.power} л.с. · ${it.mass} кг")};if(p.stage in 1..2)button(b,if(p.stage==1)"Анонс" else "Выпустить"){change{g.progress(p.name)}}}} }
    private fun designer(kind:String) { if(edition==Edition.automotive && game!!.historical && kind=="Автомобиль"){automotiveDesigner();return};form(kind){b->val g=game!!;val n=input(b,"Название модели");val price=input(b,"Цена (USD)",g.referencePrice.toString(),true);val plan=input(b,"План","10",true);if(g.historical){label(b,"Права на кузов: "+g.ownedBodies.joinToString{if(it==0)"Седан" else "Хэтчбек"}.ifEmpty{"Нет"});for(i in g.availableModels("Кузов"))if(i !in g.ownedBodies)button(b,"Купить право: ${if(i==0)"седан" else "хэтчбек"} · ${money(g.bodyRightCost(i))}"){g.buyBody(i);save();refresh();designer(kind)}};val choices=g.roles(kind).mapIndexed { i,r->label(b,r);Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,g.availableModels(r).map{m->val part=g.parts(kind,List(g.roles(kind).size){if(it==i)m else 0})[i];"${part.model} — ${money(part.cost.toLong())}"});b.addView(this) } };if(g.historical)label(b,"Новые позиции поставщиков появляются постепенно. Исследования будут расширять собственные возможности компании.");label(b,"Сборка: ${money((g.assemblyCost).toLong())} на единицу; прототип: ${money((g.prototypeCost).toLong())}, 2 месяца");val own=g.bodyProjects.filter{it.due<=g.month};val body=if(g.historical && own.isNotEmpty())choose(b,listOf("Стандартный кузов")+own.map{it.name})else null;val ownParts=g.roles(kind).map{r->g.componentChoices(r)};val partChoices=ownParts.mapIndexed{i,items->if(items.isEmpty())null else {label(b,g.roles(kind)[i]+" — источник");choose(b,listOf("Поставщик")+items.map{it.name+" / "+g.partLabel(it.role,it.model)})}};val selectedParts:()->Map<String,String> = {partChoices.mapIndexedNotNull{i,c->c?.selectedItemPosition?.takeIf{it>0}?.let{g.roles(kind)[i] to ownParts[i][it-1].name}}.toMap()};val selectedBody:()->String?={body?.selectedItemPosition?.takeIf{it>0}?.let{own[it-1].name}};val tyres=if(g.historical){label(b,"Шины");choose(b,listOf("Узкие","Средние","Широкие"))}else null;val suspension=if(g.historical){label(b,"Подвеска");choose(b,listOf("Комфортная","Сбалансированная","Спортивная"))}else null;val gearing=if(g.historical){label(b,"Передаточные числа");choose(b,listOf("Короткие","Средние","Длинные")).apply{setSelection(1)}}else null;val gear:()->RunningGear?={tyres?.let{RunningGear(it.selectedItemPosition,suspension!!.selectedItemPosition,gearing!!.selectedItemPosition)}};val result=TextView(this);b.addView(result);button(b,"Рассчитать автомобиль"){val m=choices.map{it.selectedItemPosition};val cost=g.designCost(kind,m,selectedBody(),selectedParts(),gear());val e=gear()?.let{g.estimateVehicle(m,selectedBody(),it)};result.text="Себестоимость: $cost USD"+(e?.let{"\n${it.segment(price.text.toString().toInt(),g.referencePrice)} · ${it.power} л.с. · ${it.mass} кг\nСцепление ${it.grip}/100 · комфорт ${it.ride}/100 · торможение ${it.braking}/100\nРасход (оценка): ${it.consumption/10.0} л/100 км"}?:"")};button(b,"Разрабатывать"){change{g.create(n.text.toString(),kind,choices.map{it.selectedItemPosition},price.text.toString().toInt(),plan.text.toString().toInt(),selectedBody(),selectedParts(),gear())}}} }
    private fun column(parent:LinearLayout,weight:Float):LinearLayout=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(8,6,8,6);parent.addView(this,LinearLayout.LayoutParams(0,-2,weight))}
    private fun split(parent:LinearLayout):LinearLayout=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;parent.addView(this,LinearLayout.LayoutParams(-1,-2))}
    private fun divider(parent:LinearLayout){parent.addView(View(this).apply{setBackgroundColor(Color.rgb(197,209,213))},LinearLayout.LayoutParams(-1,1).apply{setMargins(0,8,0,8)})}
    private fun tab(parent:LinearLayout,title:String,active:Boolean=false,action:()->Unit):TextView=designText(title,bold=true).apply{setTextSize(15f);maxLines=2;setTextColor(getColor(if(active)R.color.game_blue else R.color.game_ink));setPadding(12,10,8,10);minimumHeight=(44*resources.displayMetrics.density).toInt();if(active)setBackgroundColor(Color.rgb(217,232,226));isClickable=true;isFocusable=true;setOnClickListener{safe(action)};parent.addView(this,LinearLayout.LayoutParams(-1,-2))}
    private fun bodyPicture(model:Int):Int=if(model==1)R.drawable.approved_hatch else R.drawable.approved_sedan
    private fun illustration(parent:LinearLayout,model:Int):ImageView=ImageView(this).apply{scaleType=ImageView.ScaleType.FIT_CENTER;setImageResource(bodyPicture(model));contentDescription="Каталожная иллюстрация кузова";parent.addView(this,LinearLayout.LayoutParams(-1,(175*resources.displayMetrics.density).toInt()))}
    private fun automotiveLearning(){form("Исследования"){b->val g=game!!;val roles=g.roles("Автомобиль");section(b,listOf("Все технологии")+roles){index,right->
        heading(right,"Освоение существующих технологий");label(right,"Готовые детали можно покупать без исследования. Освоение открывает собственное производство, а не мировое изобретение.")
        for(role in if(index==0)roles else listOf(roles[index-1])){heading(right,role);for(model in g.availableModels(role)){val part=g.parts("Автомобиль",roles.map{if(it==role)model else 0}).first{it.role==role};val due=g.studyDue(role,model);valueRow(right,part.model,when{g.canDevelop(role,model)->"Освоено";due!=null->"В работе · ${due-g.month} мес.";else->"Не освоено"});if(due==null){val ready=(role!="Кузов"||model in g.ownedBodies)&&(model==0||role=="Кузов"||g.canDevelop(role,0));if(ready)button(right,"Освоить · ${money(g.studyCost(role,model))} · ${g.studyMonths(model)} мес."){g.study(role,model);save();refresh();automotiveLearning()}else label(right,if(role=="Кузов")"Сначала приобретите право" else "Сначала освойте базовое семейство")};divider(right)}};label(right,"Новые семейства появляются у поставщиков со временем.")
        if(g.extendedCatalog&&(index==0||roles[index-1]=="Двигатель")){heading(right,"Инженерные технологии двигателя");for(t in EngineTechnique.entries){val due=g.techniqueDue(t);valueRow(right,t.title,when{g.techniqueReady(t)->"Освоено";due!=null->"В работе · ${due-g.month} мес.";g.techniqueAvailable(t)->"Доступно";else->"Требуется базовый двигатель и доступность по эпохе"});if(due==null&&g.techniqueAvailable(t))button(right,"Освоить · ${money(t.cost)} · ${t.months} мес."){g.studyTechnique(t);save();refresh();automotiveLearning()};divider(right)}}
    }}}
    private fun automotiveResearch(){if(game!!.starterChoice){automotiveLearning();return};form("Исследования"){b->val g=game!!;val row=split(b);val left=column(row,1f);val right=column(row,3.8f);tab(left,"Все технологии",true){automotiveResearch()};label(right,"Интеграция компонентов");label(right,if(g.researched)"Освоено" else if(g.researchDue>=0)"В работе · осталось ${g.researchDue-g.month} мес." else "Доступно для исследования · 500 USD · 2 мес.");divider(right);label(right,"Открывает собственные разработки кузовов и компонентов.");if(g.researchDue<0)button(right,"Исследовать"){change{g.research()}};label(right,"Показаны только реализованные исследования.")}}
    private fun automotiveProjects(){form("Проекты"){b->val g=game!!;val row=split(b);val left=column(row,1f);val right=column(row,4f);var filter=0
        val bar=split(right);button(bar,"Новая модель"){bodyCatalog()};button(bar,"Кузова"){bodyCatalog()};button(bar,"Компоненты"){componentCatalog()}
        val rows=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};right.addView(rows);val tabs=mutableListOf<TextView>()
        fun draw(){tabs.forEachIndexed{i,v->v.setBackgroundColor(if(i==filter)Color.rgb(217,232,226) else Color.TRANSPARENT);v.setTextColor(getColor(if(i==filter)R.color.game_blue else R.color.game_ink))};rows.removeAllViews();val items=g.projects.filter{when(filter){1->it.stage==0;2->it.stage in 1..2;3->it.stage==3;else->true}};if(items.isEmpty())label(rows,"Нет проектов в этом разделе")
            for(p in items){val line=split(rows);val art=column(line,1f);val details=column(line,2f);val body=g.bodyFor(p.name);if(body!=null){art.addView(BodyPreview(this).apply{update(body.shape)},LinearLayout.LayoutParams(-1,(140*resources.displayMetrics.density).toInt()))}else illustration(art,p.models.first());label(details,p.name);label(details,listOf("Прототипирование","Готов к анонсу","Анонсирован","Выпущен")[p.stage]);g.vehicleEstimate(p.name)?.let{label(details,"${it.segment(p.price,g.referencePrice)} · ${it.power} л.с. · ${it.mass} кг")};if(p.stage==3){label(details,"Продано ${p.sold} · цена ${money((p.price).toLong())}");button(details,"Производство"){productionPlans()}}else if(p.stage in 1..2)button(details,if(p.stage==1)"Анонсировать" else "Выпустить"){g.progress(p.name);save();refresh();automotiveProjects()};divider(rows)}
        };listOf("Все проекты","В разработке","Готовые прототипы","Выпущенные модели").forEachIndexed{i,title->tabs+=tab(left,title,i==0){filter=i;draw()}};draw()
    }}
    private fun automotiveDesigner(initialBody:Int?=null){form("Создание автомобиля"){b->val g=game!!;val kind="Автомобиль";val row=split(b);val sidebar=column(row,1f);val center=column(row,2.1f);val right=column(row,2.1f)
        val name=input(center,"Название модели");val preview=illustration(center,0);val schematic=BodyPreview(this);center.addView(schematic,LinearLayout.LayoutParams(-1,(175*resources.displayMetrics.density).toInt()));schematic.visibility=View.GONE
        label(center,"Внешний вид стандартной основы / схема собственной модификации")
        val roleNames=g.roles(kind);val available=roleNames.map{g.availableModels(it)};val groups=mutableListOf<LinearLayout>();val tabs=mutableListOf<TextView>();var selectedTab=0
        fun panel(title:String):LinearLayout{val x=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};right.addView(x);label(x,title);groups+=x;return x}
        val choices=mutableListOf<Spinner>();val ownParts=roleNames.map{g.componentChoices(it)};val partChoices=mutableListOf<Spinner?>();val own=g.bodyProjects.filter{it.due<=g.month};var body:Spinner?=null
        val rights=TextView(this);val rightsButtons=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};
        for((i,role) in roleNames.withIndex()){val x=panel(role);val models=available[i];choices+=choose(x,models.map{m->val p=g.parts(kind,List(roleNames.size){if(it==i)m else 0})[i];"${p.model} — ${money(p.cost.toLong())}"});if(i==0){if(initialBody!=null)choices.last().setSelection(models.indexOf(initialBody).coerceAtLeast(0));x.addView(rights);x.addView(rightsButtons);if(own.isNotEmpty()){label(x,"Собственная модификация");body=choose(x,listOf("Стандартный кузов")+own.map{it.name})}}
            val items=ownParts[i];partChoices+=if(items.isEmpty())null else{label(x,"Источник");choose(x,listOf("Поставщик")+items.map{it.name+" / "+g.partLabel(it.role,it.model)})}
        }
        val chassis=panel("Подвеска и колёса");label(chassis,"Шины");val tyres=choose(chassis,listOf("Узкие","Средние","Широкие"));label(chassis,"Подвеска");val suspension=choose(chassis,listOf("Комфортная","Сбалансированная","Спортивная"));label(chassis,"Передаточные числа");val gearing=choose(chassis,listOf("Короткие","Средние","Длинные")).apply{setSelection(1)}
        val summaryPanel=panel("Расчёт проекта");val price=input(summaryPanel,"Цена продажи (USD)",g.referencePrice.toString(),true);val plan=input(summaryPanel,"План выпуска","10",true);val result=TextView(this).apply{setTextColor(getColor(R.color.game_ink));setTextSize(16f);setPadding(4,8,4,8)};summaryPanel.addView(result)
        fun models()=choices.mapIndexed{i,v->available[i][v.selectedItemPosition.coerceIn(0,available[i].lastIndex)]}
        fun bodyName()=body?.selectedItemPosition?.takeIf{it>0}?.let{own[it-1].name}
        fun parts()=partChoices.mapIndexedNotNull{i,v->v?.selectedItemPosition?.takeIf{it>0}?.let{roleNames[i] to ownParts[i][it-1].name}}.toMap()
        fun gear()=RunningGear(tyres.selectedItemPosition.coerceIn(0,2),suspension.selectedItemPosition.coerceIn(0,2),gearing.selectedItemPosition.coerceIn(0,2))
        fun rightsRefresh(){rights.text="Права: "+g.ownedBodies.joinToString{if(it==0)"Седан" else "Хэтчбек"}.ifEmpty{"нет"};rightsButtons.removeAllViews();for(i in available[0])if(i !in g.ownedBodies)button(rightsButtons,"Купить право: ${if(i==0)"седан" else "хэтчбек"} · ${money(g.bodyRightCost(i))}"){g.buyBody(i);save();refresh();rightsRefresh()}}
        fun recalc(){val ownBody=bodyName()?.let{n->own.first{it.name==n}};if(ownBody==null){preview.visibility=View.VISIBLE;schematic.visibility=View.GONE;preview.setImageResource(bodyPicture(models().first()))}else{preview.visibility=View.GONE;schematic.visibility=View.VISIBLE;schematic.update(ownBody.shape)}
            result.text=runCatching{val m=models();val c=g.designCost(kind,m,bodyName(),parts(),gear());val e=g.estimateVehicle(m,bodyName(),gear(),parts());"Себестоимость: ${money(c.toLong())}\n${e.segment(price.text.toString().toInt(),g.referencePrice)} · ${e.power} л.с. · ${e.mass} кг\nСцепление ${e.grip}/100 · комфорт ${e.ride}/100\nРасход: ${e.consumption/10.0} л/100 км\nПодготовка: ${money((g.prototypeCost).toLong())} / 2 мес."}.getOrElse{it.message?:"Проверьте параметры"}}
        fun show(i:Int){selectedTab=i;groups.forEachIndexed{j,v->v.visibility=if(j==i)View.VISIBLE else View.GONE};tabs.forEachIndexed{j,v->v.setBackgroundColor(if(j==i)Color.rgb(217,232,226) else Color.TRANSPARENT);v.setTextColor(getColor(if(j==i)R.color.game_blue else R.color.game_ink))};recalc()}
        for((i,title) in (roleNames+listOf("Подвеска и колёса","Итог")).withIndex())tabs+=tab(sidebar,title,i==0){show(i)}
        val listener=object:AdapterView.OnItemSelectedListener{override fun onItemSelected(p:AdapterView<*>?,v:View?,position:Int,id:Long){recalc()};override fun onNothingSelected(p:AdapterView<*>?){} }
        (choices+partChoices.filterNotNull()+listOfNotNull(body,tyres,suspension,gearing)).forEach{it.onItemSelectedListener=listener};rightsRefresh();show(selectedTab)
        button(summaryPanel,"Рассчитать"){recalc()};divider(b);val bottom=split(b);button(bottom,"К расчёту"){show(groups.lastIndex)};button(bottom,"К разработке"){change{g.create(name.text.toString(),kind,models(),price.text.toString().toInt(),plan.text.toString().toInt(),bodyName(),parts(),gear())}}
    }}
    private fun bodyCatalog(initial:Int=0){form("Выбор кузова"){b->val g=game!!
        section(b,listOf("Каталог","Собственные","Мои права"),initial){index,right->
            if(index==1){heading(right,"Собственные разработки");if(g.bodyProjects.isEmpty())label(right,"Пока нет разработок");for(p in g.bodyProjects){val row=split(right);val art=column(row,1f);art.addView(BodyPreview(this).apply{update(p.shape)},LinearLayout.LayoutParams(-1,(120*resources.displayMetrics.density).toInt()));val details=column(row,2f);heading(details,p.name);label(details,if(p.due<=g.month)"Готов" else "Осталось ${p.due-g.month} мес.");valueRow(details,"Масса","${p.shape.mass} кг");divider(right)}
                if(!g.canDevelopAny("Кузов"))button(right,"Перейти к исследованиям"){research()}else if(g.ownedBodies.isEmpty())button(right,"Приобрести основу"){bodyCatalog()}else button(right,"Создать кузов"){bodyEditor()}
            }else{heading(right,if(index==0)"Доступные основы" else "Приобретённые права");val models=g.availableModels("Кузов").filter{index==0||it in g.ownedBodies};if(models.isEmpty())label(right,"Нет приобретённых прав");for(model in models){val row=split(right);val art=column(row,1f);illustration(art,model);val details=column(row,1.5f);heading(details,if(model==0)"Седан" else "Хэтчбек");label(details,if(model in g.ownedBodies)"Право приобретено" else "Право не приобретено");button(details,"Подробнее"){bodyRights(model)};divider(right)}}
            button(right,"К созданию автомобиля"){automotiveDesigner()}
        }
    }}
    private fun bodyRights(model:Int){form("Приобретение кузова"){b->val g=game!!;require(model in g.availableModels("Кузов"));val row=split(b);val left=column(row,2f);val right=column(row,1f);heading(left,if(model==0)"Седан" else "Хэтчбек");illustration(left,model);heading(right,"Право использования");val cost=g.bodyRightCost(model);valueRow(right,"Платёж за право",money(cost));valueRow(right,"Использование","Повторное");label(right,"Физические кузова закупаются отдельно.");if(model in g.ownedBodies)label(right,"Право уже приобретено")else{valueRow(right,"Остаток после покупки",money(g.cash-cost));button(right,"Купить право"){g.buyBody(model);save();refresh();bodyRights(model)}};divider(b);button(b,"К каталогу"){bodyCatalog()};if(model in g.ownedBodies)button(b,"Выбрать для автомобиля"){automotiveDesigner(model)}
    }}
    private fun bodyEditor(){form("Создание кузова"){b->val g=game!!;val name=input(b,"Название кузова")
        val bases=g.ownedBodies.filter{g.canDevelop("Кузов",it)}.sorted();label(b,"Основа");val base=choose(b,bases.map{if(it==0)"Седан" else "Хэтчбек"})
        val row=split(b);val sidebar=column(row,1f);val left=column(row,2f);val right=column(row,1.6f)
        val preview=BodyPreview(this);left.addView(preview,LinearLayout.LayoutParams(-1,(200*resources.displayMetrics.density).toInt()))
        val summary=TextView(this).apply{textSize=16f;setTextColor(getColor(R.color.game_ink))};left.addView(summary)
        val proportions=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};right.addView(proportions);heading(proportions,"Размеры кузова");val details=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};right.addView(details);heading(details,"Крылья, двери и крыша");val finish=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};right.addView(finish);heading(finish,"Итог");label(finish,"Проверьте геометрию, совместимость и стоимость по расчёту слева.")
        val controls=mutableListOf<SeekBar>();val minima=listOf(3500,1550,1250,2250,0,0,0);val maxima=listOf(4800,1900,1650,2800,2,1,2);val defaults=listOf(4200,1690,1410,2520,0,1,0)
        fun shape():BodyShape{val v=controls.mapIndexed{i,s->s.progress+minima[i]};return BodyShape(bases[base.selectedItemPosition],v[0],v[1],v[2],v[3],v[4],2+v[5]*2,v[6])}
        fun update(){if(controls.size!=7)return;val s=runCatching{shape()}.getOrNull();preview.update(s);summary.text=if(s==null)"Несогласованные размеры кузова" else "Масса: ${s.mass} кг\nИндекс сопротивления: ${s.dragIndex}\nДоработка единицы: ${money((s.extraCost).toLong())}\nРазработка: ${money((s.developmentCost).toLong())} / 3 мес.\nСовместимые платформы: "+(g.availableModels("Платформа").filter{s.fits(it)}.joinToString{g.partLabel("Платформа",it)}.ifEmpty{"Нет"})}
        for((i,title) in listOf("Длина, мм","Ширина, мм","Высота, мм","Колёсная база, мм","Крылья","Двери","Форма крыши").withIndex()){
            val panel=if(i<4)proportions else details;val text=TextView(this).apply{setTextColor(getColor(R.color.game_ink))};panel.addView(text);val seek=SeekBar(this).apply{max=maxima[i]-minima[i];progress=defaults[i]-minima[i]};controls+=seek;panel.addView(seek)
            fun caption(v:Int){text.text="$title: "+if(i==5)"${2+v*2}" else "$v"};caption(defaults[i]);seek.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(s:SeekBar,value:Int,fromUser:Boolean){caption(value+minima[i]);update()};override fun onStartTrackingTouch(s:SeekBar){};override fun onStopTrackingTouch(s:SeekBar){}})
        }
        base.onItemSelectedListener=object:android.widget.AdapterView.OnItemSelectedListener{override fun onItemSelected(p:android.widget.AdapterView<*>?,v:View?,position:Int,id:Long){update()};override fun onNothingSelected(p:android.widget.AdapterView<*>?){}}
        val panels=listOf(proportions,details,finish);val tabs=mutableListOf<TextView>();fun select(index:Int){panels.forEachIndexed{i,v->v.visibility=if(i==index)View.VISIBLE else View.GONE};tabs.forEachIndexed{i,v->v.setBackgroundColor(if(i==index)Color.rgb(217,232,226) else Color.TRANSPARENT)}}
        listOf("Размеры и пропорции","Крылья, двери и крыша","Итог").forEachIndexed{i,title->tabs+=tab(sidebar,title,i==0){select(i)}};select(0);update();divider(b);val actions=split(b);button(actions,"К каталогу"){bodyCatalog(1)};button(actions,"Начать разработку"){g.developBody(name.text.toString().trim(),shape());save();refresh();bodyCatalog(1)}
    }}
    private fun componentCatalog(){form("Компоненты и линии"){b->val g=game!!
        if(!g.canDevelopAny())button(b,"Исследования"){research()} else button(b,"Новый компонент"){componentEditor()}
        if(g.extendedCatalog&&g.engineDesignModels.any{g.canDevelop("Двигатель",it)})button(b,"Конструктор двигателя"){engineEditor()}
        for(l in g.componentLines){label(b,"${l.name} · ${l.role} · "+if(l.due>g.month)"Ввод через ${l.due-g.month} мес." else "Склад ${g.inventory(l.id)}, продано ${l.sold}");l.engine?.let{label(b,"${it.displacement} см³ · ${it.power} л.с. · ${it.torque} Н·м · надёжность ${it.reliability}/100");button(b,"Осмотреть двигатель"){engineInspection(l)}};val price=input(b,"Цена (USD)",l.price.toString(),true);val plan=input(b,"План (до 20)",l.plan.toString(),true);button(b,"Применить"){g.configureComponent(l.name,price.text.toString().toInt(),plan.text.toString().toInt());save();refresh();componentCatalog()}}
    }}
    private fun componentEditor(){form("Новый компонент"){b->val g=game!!;val name=input(b,"Название");val options=g.roles("Автомобиль").flatMap{r->g.availableModels(r).filter{g.canDevelop(r,it)}.map{m->r to m}};require(options.isNotEmpty());label(b,"Освоенная технология");val option=choose(b,options.map{(r,m)->r+" · "+g.parts("Автомобиль",g.roles("Автомобиль").map{if(it==r)m else 0}).first{it.role==r}.model});val price=input(b,"Цена продажи (USD)","900",true);val plan=input(b,"План выпуска","10",true);label(b,"Разработка и линия: 30 000 USD / 4 мес. Мощность 20 в месяц, расходы 400 USD в месяц. Сырьё включено в расчётную себестоимость.");button(b,"Начать проект"){g.developComponent(name.text.toString(),options[option.selectedItemPosition].first,options[option.selectedItemPosition].second,price.text.toString().toInt(),plan.text.toString().toInt());save();refresh();componentCatalog()}}}
    private fun engineEditor(){form("Конструктор двигателя"){b->val g=game!!;val row=split(b);val left=column(row,1.1f);val center=column(row,1.8f);val right=column(row,1.1f);heading(left,"Конструкция двигателя");val name=input(left,"Название");val ids=g.engineDesignModels.filter{g.canDevelop("Двигатель",it)};require(ids.isNotEmpty());label(left,"Семейство совместимости");val family=choose(left,ids.map{when(it){0->"1.0–1.6 л · атмосферный";1->"1.6–2.3 л · атмосферный";2->"1.4–2.4 л · Turbo";3->"1.6–2.4 л · турбодизель";4->"2.3–7.0 л · атмосферный";else->"2.4–7.0 л · Turbo"}});val layouts=EngineLayout.entries.filter{it.technique?.let{t->g.techniqueReady(t)}?:true};label(left,"Компоновка");val layout=choose(left,layouts.map{it.name});label(left,"Наддув");val boost=choose(left,if(g.techniqueReady(EngineTechnique.TURBO))listOf("Атмосферный","Turbo")else listOf("Атмосферный"));val cams=CamLayout.entries.filter{it.technique?.let{t->g.techniqueReady(t)}?:true};label(left,"ГРМ");val cam=choose(left,cams.map{it.title});val vvt=choose(left,if(g.techniqueReady(EngineTechnique.VVT))listOf("Фиксированные фазы","VVT")else listOf("Фиксированные фазы"));val pressures=if(g.techniqueReady(EngineTechnique.BOOST_CONTROL))listOf(60,30,90,120)else listOf(60);label(left,"Давление наддува, кПа");val pressure=choose(left,pressures.map{it.toString()});label(left,"Диаметр цилиндра / радиус ротора, мм");val bore=input(left,"Диаметр / радиус","75",true);label(left,"Ход поршня / ширина ротора, мм");val stroke=input(left,"Ход / ширина","74",true);label(left,"Степень сжатия ×10");val compression=input(left,"Степень сжатия ×10","90",true);label(left,"Обороты мощности, об/мин");val rpm=input(left,"Обороты мощности, об/мин","5500",true);label(left,"Клапаны на цилиндр");val valves=choose(left,if(g.techniqueReady(EngineTechnique.MULTIVALVE))listOf("2","4")else listOf("2"));label(left,"Подача топлива");val injection=choose(left,listOf("Карбюратор / ТНВД","EFI / Common Rail"));label(left,"Электронный впрыск требует соответствующего исследования. Для R2 ГРМ не применяется.");val price=input(right,"Цена продажи (USD)","1300",true);val plan=input(right,"План выпуска","10",true);val result=designText("");right.addView(result)
        heading(center,"Модель двигателя");val preview=EnginePreview(this);center.addView(preview,LinearLayout.LayoutParams(-1,(240*resources.displayMetrics.density).toInt()));val modes=split(center);button(modes,"Внешний вид"){preview.cutaway=false};button(modes,"Разрез"){preview.cutaway=true};label(center,"Поворот вала");val crank=SeekBar(this).apply{max=1080;contentDescription="Угол вала"};center.addView(crank);crank.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(s:SeekBar?,p:Int,user:Boolean){preview.phase=p.toDouble()};override fun onStartTrackingTouch(s:SeekBar?){};override fun onStopTrackingTouch(s:SeekBar?){} })
        fun design()=EngineDesign(bore.text.toString().toInt(),stroke.text.toString().toInt(),compression.text.toString().toInt(),rpm.text.toString().toInt(),if(valves.selectedItemPosition==0)2 else 4,injection.selectedItemPosition==1,layouts[layout.selectedItemPosition],boost.selectedItemPosition==1,cams[cam.selectedItemPosition],vvt.selectedItemPosition==1,if(boost.selectedItemPosition==1)pressures[pressure.selectedItemPosition] else 60,if(ids[family.selectedItemPosition]==3)EngineFuel.DIESEL else EngineFuel.GASOLINE)
        fun current():EngineDesign=design().also{g.validateEngine(ids[family.selectedItemPosition],it)}
        val dyno=EngineDynoView(this);center.addView(dyno,LinearLayout.LayoutParams(-1,(150*resources.displayMetrics.density).toInt()))
        fun update(){val d=runCatching{design()}.getOrNull();preview.update(d);dyno.update(d);result.text=runCatching{val d=current();"Объём: ${d.displacement} см³\nМощность: ${d.power} л.с.\nМомент: ${d.torque} Н·м\nНадёжность: ${d.reliability}/100\nСебестоимость: ${money(d.unitCost.toLong())}\nРазработка: ${money(d.investment)} / ${d.months} мес."}.getOrElse{it.message?:"Проверьте параметры"}}
        val watcher=object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){update()};override fun afterTextChanged(s:android.text.Editable?){} };listOf(bore,stroke,compression,rpm).forEach{it.addTextChangedListener(watcher)};val listener=object:AdapterView.OnItemSelectedListener{override fun onItemSelected(p:AdapterView<*>?,v:View?,position:Int,id:Long){update()};override fun onNothingSelected(p:AdapterView<*>?){} };listOf(family,valves,injection,layout,boost,cam,vvt,pressure).forEach{it.onItemSelectedListener=listener};update()
        button(left,"Базовые параметры выбранного типа"){val r=layouts[layout.selectedItemPosition]==EngineLayout.R2;val diesel=ids[family.selectedItemPosition]==3;val boosted=ids[family.selectedItemPosition] in listOf(2,3,5);bore.setText(if(r||diesel)"85" else "75");stroke.setText(if(r||diesel)"85" else "74");compression.setText(if(diesel)"180" else "90");rpm.setText(if(diesel)"4000" else if(r)"6500" else "5500");boost.setSelection(if(boosted&&boost.adapter.count>1)1 else 0);cam.setSelection(0);vvt.setSelection(0);valves.setSelection(0);injection.setSelection(0);pressure.setSelection(0);update()}
        button(right,"Начать разработку"){g.developEngine(name.text.toString(),ids[family.selectedItemPosition],current(),price.text.toString().toInt(),plan.text.toString().toInt());save();refresh();componentCatalog()}
        label(right,"Высокооборотная ЦПГ для бензиновых поршневых двигателей. Дизель: 14–22:1, 2500–5000 об/мин. R2: размеры ротора, без ГРМ. Характеристики — игровые оценки.")
    }}
    private fun engineInspection(line:ComponentLine){form(line.name){b->val d=requireNotNull(line.engine);val p=EnginePreview(this);b.addView(p,LinearLayout.LayoutParams(-1,(340*resources.displayMetrics.density).toInt()));p.update(d);val modes=split(b);button(modes,"Внешний вид"){p.cutaway=false};button(modes,"Разрез"){p.cutaway=true};label(b,"Поворот вала");val shaft=SeekBar(this).apply{max=if(d.rotary)1080 else 360;contentDescription="Угол вала"};b.addView(shaft);shaft.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(s:SeekBar?,v:Int,user:Boolean){p.phase=v.toDouble()};override fun onStartTrackingTouch(s:SeekBar?){};override fun onStopTrackingTouch(s:SeekBar?){} });label(b,"${d.layout.name} · ${EngineVisual(d).valveLabel} · ${EngineVisual(d).fuelLabel} · ${d.cam.title}${if(d.vvt)" · VVT" else ""}${if(d.turbo)" · ${d.boostKpa} кПа" else ""} · ${d.displacement} см³ · ${d.power} л.с. · ${d.torque} Н·м");val dyno=EngineDynoView(this);b.addView(dyno,LinearLayout.LayoutParams(-1,(150*resources.displayMetrics.density).toInt()));dyno.update(d);button(b,"К компонентам"){componentCatalog()}}}
    private fun factory(){if(game!!.historical)facilityNetwork() else productionPlans()}
    private fun facilityNetwork(){form("Заводы"){b->val g=game!!
        val header=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=android.view.Gravity.CENTER_VERTICAL};b.addView(header)
        header.addView(TextView(this).apply{text="${g.date}  •  ${money((g.cash).toLong())}";textSize=16f;setTextColor(getColor(R.color.game_ink))},LinearLayout.LayoutParams(0,-2,3f))
        button(header,"+ Новый объект"){facilityEditor()}
        val split=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;setPadding(0,12,0,0)};b.addView(split)
        val sidebar=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};split.addView(sidebar,LinearLayout.LayoutParams(0,-2,1f))
        fun tab(name:String,active:Boolean=false,action:()->Unit){sidebar.addView(TextView(this).apply{text=name;textSize=14f;setTextColor(getColor(if(active)R.color.game_blue else R.color.game_ink));setPadding(10,12,8,12);if(active)setBackgroundColor(Color.rgb(217,232,226));isClickable=true;isFocusable=true;setOnClickListener{safe(action)}})}
        tab("Все предприятия",true){facilityNetwork()};tab("Строительство"){facilityEditor()};tab("Планы выпуска"){productionPlans()};tab("Склады и сбыт"){dealer()};tab("Компоненты"){componentCatalog()}
        val content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(12,0,0,0)};split.addView(View(this).apply{setBackgroundColor(Color.rgb(197,209,213))},LinearLayout.LayoutParams(1,-1));split.addView(content,LinearLayout.LayoutParams(0,-2,3f))
        label(content,"Мощность сборочной сети");content.addView(TextView(this).apply{text=(g.lastAssemblyOutput?.let{"$it / "}?:"")+"${g.capacity} машин в месяц";textSize=22f;setTextColor(getColor(R.color.game_ink));setTypeface(null,android.graphics.Typeface.BOLD)})
        g.lastAssemblyOutput?.let{n->content.addView(ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=g.capacity;progress=n;contentDescription="Фактический выпуск $n из ${g.capacity}"},LinearLayout.LayoutParams(-1,12))}
        label(content,"Сбыт: до ${g.dealerCapacity} машин в месяц")
        fun row(name:String,cap:String,state:String,heading:Boolean=false){val line=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;setPadding(0,8,0,8)};content.addView(line);for((i,value) in listOf(name,cap,state).withIndex()){line.addView(TextView(this).apply{text=value;textSize=if(heading)12f else 14f;setTextColor(getColor(if(heading)R.color.game_muted else if(i==2)R.color.game_blue else R.color.game_ink));if(i==0&&!heading)setTypeface(null,android.graphics.Typeface.BOLD)},LinearLayout.LayoutParams(0,-2,if(i==0)2f else 1f))};content.addView(View(this).apply{setBackgroundColor(Color.rgb(197,209,213))},LinearLayout.LayoutParams(-1,1))}
        row("Предприятие","Мощность","Состояние",true);row("Мастерская · "+g.home.nameAt(g.month),"10 / мес.","Введена");row("Первый автосалон · "+g.home.nameAt(g.month),"10 / мес.","Введён")
        for(f in g.facilityProjects)row(f.name+" · "+f.kind.title+" · "+f.country.nameAt(g.month),if(f.due<=g.month)"${f.kind.units} / мес." else "—",if(f.due<=g.month)"Введён" else "${f.due-g.month} мес.")
        label(content,"Снимок на момент открытия. Сборка объединена; дилерские запасы разделены по рынкам.");button(content,"Обновить"){facilityNetwork()}
    }}
    private fun facilityEditor(initial:Country?=null){form("Строительство"){b->val g=game!!;label(b,"Доступные средства: ${money((g.cash).toLong())}");val name=input(b,"Название объекта");val kinds=FacilityKind.entries;val selection=choose(b,kinds.map{it.title});val countries=if(g.home==Country.LOCAL)listOf(g.home)else Country.playable(g.month);label(b,"Страна объекта (зарубежные — только автосалоны)");val country=choose(b,countries.map{it.nameAt(g.month)}).apply{setSelection(countries.indexOf(initial?:g.home).coerceAtLeast(0))};if(initial!=null&&initial!=g.home)selection.setSelection(1);for(k in kinds)label(b,"${k.title}: +${k.units} машин/мес. · ${money((k.investment).toLong())} · ${k.months} мес. · содержание ${money(k.overhead.toLong())}/мес.");button(b,"Начать строительство"){g.buildFacility(name.text.toString().trim(),kinds[selection.selectedItemPosition],countries[country.selectedItemPosition]);save();refresh();facilityNetwork()}}}
    private fun productionPlans() { if(edition==Edition.automotive&&game!!.historical){automotiveProduction();return};form("Производство"){b->val g=game!!;label(b,"Общая мощность: ${g.capacity} за месяц");if(g.historical)button(b,"Склад и сбыт"){dealer()} ;for(p in g.projects.filter{it.stage==3}){label(b,"${p.name}: склад ${p.stock}, всего продано ${p.sold}");val price=input(b,"Цена (USD)",p.price.toString(),true);val plan=input(b,"План",p.plan.toString(),true);button(b,"Применить"){change{g.configure(p.name,price.text.toString().toInt(),plan.text.toString().toInt())}}}} }
    private fun automotiveProduction(){form("Производство"){b->val g=game!!;section(b,listOf("Планы выпуска","Комплектующие","Сбыт")){index,right->
        when(index){0->{heading(right,"Сборочная сеть");valueRow(right,"Фактический выпуск",(g.lastAssemblyOutput?.toString()?:"—")+" / ${g.capacity} машин");g.lastAssemblyOutput?.let{n->right.addView(ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=g.capacity;progress=n},LinearLayout.LayoutParams(-1,12))};val items=g.projects.filter{it.stage==3};if(items.isEmpty())label(right,"Сначала выпустите автомобиль");for(p in items){val row=split(right);val art=column(row,1f);val body=g.bodyFor(p.name);if(body!=null)art.addView(BodyPreview(this).apply{update(body.shape)},LinearLayout.LayoutParams(-1,(140*resources.displayMetrics.density).toInt()))else illustration(art,p.models.first());val data=column(row,2f);heading(data,p.name);valueRow(data,"План / месяц",p.plan.toString());valueRow(data,"Завод / салон","${p.stock} / ${g.showroom(p.name)}");valueRow(data,"Цена (USD)",money(p.price.toLong()));button(data,"Изменить план"){productionEdit(p.name)};divider(right)};button(right,"Закупки"){buyParts()}}
        1->{heading(right,"Запасы комплектующих");for((id,price,stock) in g.catalog())valueRow(right,g.catalogLabel(id),"у вас ${g.inventory(id)} · у поставщика $stock");button(right,"Закупить"){buyParts()};button(right,"Собственные компоненты"){componentCatalog()}}
        else->{heading(right,"Склад и сбыт");valueRow(right,"Мощность сети","${g.dealerCapacity} / мес.");button(right,"Управлять сбытом"){dealer()};button(right,"Мировой рынок"){if(g.home==Country.LOCAL)marketOverview()else worldMarket()}}
        }
    }}}
    private fun productionEdit(name:String){form("План выпуска"){b->val g=game!!;val p=g.projects.first{it.name==name};heading(b,p.name);val price=input(b,"Цена (USD)",p.price.toString(),true);val plan=input(b,"План выпуска",p.plan.toString(),true);valueRow(b,"Мощность общей сети",g.capacity.toString());button(b,"Применить"){g.configure(name,price.text.toString().toInt(),plan.text.toString().toInt());save();refresh();automotiveProduction()};button(b,"Назад"){automotiveProduction()}}}
    private fun dealer(){form("Склад и сбыт"){b->val g=game!!
        label(b,"Сеть: до ${g.dealerCapacity} машин в месяц. Внутренний фрахт 100, экспортный 250–450 USD. Выручка только после продажи.")
        val target=input(b,"Целевой запас на модель (0–${g.dealerCapacity})",g.dealerTarget.toString(),true)
        button(b,"Применить"){g.configureDealer(target.text.toString().toInt());save();refresh();dealer()}
        for(p in g.projects.filter{it.stage==3}){label(b,"${p.name}: завод ${p.stock} · внутренний салон ${g.showroom(p.name)} · продано за месяц ${p.lastSold}");for(c in Country.playable(g.month).filter{it!=g.home&&g.marketCapacity(it)>0})label(b,"${c.nameAt(g.month)}: запас ${g.marketStock(p.name,c)}") }
    }}
    private fun market() { if(edition==Edition.automotive){automotiveMarket();return};form("Рынок и контракты"){b->val g=game!!
        if(g.historical){button(b,"Обзор рынка"){marketOverview()};if(g.home!=Country.LOCAL)button(b,"Мировой рынок"){worldMarket()}}
        button(b,"Входящие предложения (${g.inbox().size})"){inbox()}
        button(b,"Закупить комплектующие"){buyParts()}
        button(b,"Предложить поставку комплектующих"){tradeForm(true,false)}
        button(b,"Продать продукцию компании"){tradeForm(false,true)}
        button(b,"Предложить долгосрочный контракт"){tradeForm(false,false)}
        for((id,c) in g.contracts())label(b,"$id: ${c.offer.product}, ${c.state}, поставок ${c.delivered}/${c.periods}, пропуски ${c.sellerMisses}/${c.buyerMisses}")
        for((id,o) in g.offers())label(b,"$id: ${o.product}, ${o.quantity} шт., ${o.state}")
    } }
    private fun worldMarket(){form("Мировой рынок"){b->val g=game!!;label(b,g.date+"  •  Условные адресуемые рынки")
        val split=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL};b.addView(split)
        val sidebar=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};split.addView(sidebar,LinearLayout.LayoutParams(0,-2,1f))
        val content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(12,0,0,0)};split.addView(content,LinearLayout.LayoutParams(0,-2,4f))
        fun draw(mode:Int){content.removeAllViews();label(content,"Страна / спрос / доступ / мои продажи")
            for(c in Country.playable(g.month).filter{mode==0 || (g.marketCapacity(it)>0)==(mode==1)}){val cap=g.marketCapacity(c);val demand=if(c==g.home)g.marketDemand(c) else g.marketDemand(c)/3;button(content,"${c.nameAt(g.month)} · $demand · ${if(cap>0)"$cap/мес." else "Нет сети"} · ${if(g.retailReportAvailable)g.marketSales(c).toString() else "—"}"){countryMarket(c)}}
        };button(sidebar,"Все страны"){draw(0)};button(sidebar,"Мои рынки"){draw(1)};button(sidebar,"Новые рынки"){draw(2)};draw(0)
    }}
    private fun countryMarket(country:Country){form(country.nameAt(game!!.month)){b->val g=game!!;label(b,"Ориентир цены: ${money((g.marketReference(country)).toLong())}");label(b,"Адресуемый спрос: ${if(country==g.home)g.marketDemand(country) else g.marketDemand(country)/3} / мес.");label(b,"Дилерская мощность: ${g.marketCapacity(country)} / мес. · доставка ${money((country.freightFrom(g.home)).toLong())}");for(p in g.projects.filter{it.stage==3})label(b,"${p.name}: запас ${g.marketStock(p.name,country)}");button(b,"Открыть автосалон"){facilityEditor(country)};button(b,"Все страны"){worldMarket()}}}
    private fun marketOverview(){form("Обзор рынка"){b->val g=game!!
        label(b,"${g.home.nameAt(g.month)} · ${g.date} · внутренний спрос ${g.demandAt()} машин/мес.")
        if(!g.retailReportAvailable)label(b,"Нет данных последнего рыночного расчёта") else {
            label(b,"Фактическая розница всех активных рынков: ${g.retailTotal}")
            for(p in g.projects.filter{it.stage==3})label(b,"${g.owner} · ${p.name} · текущая цена ${money(p.price.toLong())} · розница ${g.retailLast(p.name)}")
            for(p in g.rivalProjects.filter{it.stage==3})label(b,"${Game.RIVAL} · ${p.name} · текущая цена ${money(p.price.toLong())} · розница ${g.retailLast(p.name,true)}")
        };label(b,"Оптовые поставки не входят в розничный отчёт.")
    }}
    private fun inbox(){form("Входящие предложения"){b->val g=game!!;if(g.inbox().isEmpty())label(b,"Нет новых предложений");for((id,c) in g.inbox()){val o=c.offer;label(b,"${c.proposer}: ${if(o.buyer==g.owner)"Поставка" else "Покупка"} ${o.product}\n${o.quantity} шт. × ${money((o.price).toLong())} / месяц, ${c.periods} мес.");button(b,"Принять"){change{g.answerIncoming(id,true)}};button(b,"Отклонить"){change{g.answerIncoming(id,false)}}}}}
    private fun choose(b:LinearLayout,values:List<String>):Spinner=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,values);b.addView(this) }
    private fun buyParts(){if(edition==Edition.automotive&&game!!.historical){automotiveBuyParts();return};form("Закупка"){b->val g=game!!;val catalog=g.catalog();for((id,price,stock) in catalog)label(b,"$id: ${money(price.toLong())}, у поставщика $stock, у вас ${g.inventory(id)}")
        val choice=choose(b,catalog.map{it.first});val qty=input(b,"Целевой запас","10",true);val price=input(b,"Максимальная цена (USD)",(catalog.maxOfOrNull{it.second}?:45).toString(),true)
        button(b,"Закупить"){change{g.buy(choice.selectedItem.toString(),qty.text.toString().toInt(),price.text.toString().toInt())}}
    }}
    private fun automotiveBuyParts(){form("Закупка комплектующих"){b->val g=game!!;val catalog=g.catalog();val row=split(b);val left=column(row,2f);val right=column(row,1f);heading(left,"Каталог поставщика");heading(right,"Закупка");if(catalog.isEmpty()){label(left,"Нет доступных позиций");return@form};val tabs=mutableListOf<TextView>();var selected=0
        fun show(){tabs.forEachIndexed{i,v->v.setBackgroundColor(if(i==selected)Color.rgb(217,232,226) else Color.TRANSPARENT)};right.removeAllViews();val(id,price,stock)=g.catalog().first{it.first==catalog[selected].first};heading(right,g.catalogLabel(id));valueRow(right,"Цена единицы (USD)",money(price.toLong()));valueRow(right,"У поставщика",stock.toString());valueRow(right,"У вас",g.inventory(id).toString());val qty=input(right,"Целевой запас",maxOf(10,g.inventory(id)).toString(),true);val limit=input(right,"Максимальная цена (USD)",price.toString(),true);button(right,"Закупить"){val units=g.buy(id,qty.text.toString().toInt(),limit.text.toString().toInt());save();refresh();Toast.makeText(this,"Куплено: $units шт.",Toast.LENGTH_SHORT).show();show()}}
        catalog.forEachIndexed{i,(id,price,_)->tabs+=tab(left,"${g.catalogLabel(id)} · ${money(price.toLong())}",i==0){selected=i;show()}};show();divider(b);button(b,"К производству"){automotiveProduction()}
    }}
    private fun tradeForm(supply:Boolean,spot:Boolean){form(if(spot)"Коммерческое предложение" else "Контракт"){b->val g=game!!;val items=if(supply)g.catalog().map{it.first}else g.projects.filter{it.stage==3}.map{it.name}
        if(items.isEmpty()){label(b,"Сначала выпустите продукт");return@form}
        val item=choose(b,if(supply)items.map{g.catalogLabel(it)}else items);val qty=input(b,"Количество","10",true);val price=input(b,"Цена единицы (USD)",if(supply)(g.catalog().maxOfOrNull{it.second}?:45).toString() else g.referencePrice.toString(),true);val periods=if(spot)null else input(b,"Месяцев","3",true)
        button(b,"Отправить"){change{val id=java.util.UUID.randomUUID().toString();val name=item.selectedItem.toString();val q=qty.text.toString().toInt();val p=price.text.toString().toInt();if(spot)g.offerSale(id,name,q,p)else if(supply)g.proposeSupply(id,name,q,p,periods!!.text.toString().toInt())else g.proposeSale(id,name,q,p,periods!!.text.toString().toInt())}}
    }}
    private fun news() { if(edition==Edition.automotive){automotiveNews();return};form("Новости"){b->button(b,"История технологий"){technologyHistory()};button(b,"Модели конкурента"){rivalCatalog()};game!!.news.asReversed().take(100).forEach{label(b,it.text)}} }
    private fun technologyHistory(){if(edition==Edition.automotive){automotiveHistory();return};form("История технологий"){b->val g=game!!;if(g.historical)label(b,"Продажи в кампании не подтверждают мировое технологическое первенство. Старые сообщения сохранены как архив прототипа.");if(!g.verifiedHistory)label(b,"История до перехода на новый формат неполная. Первенство по отраслям не утверждается.");for(m in g.milestones.asReversed().filter{it.stage=="commercial"||it.company==g.owner})label(b,"%02d.%d — %s: %s / %s".format(m.month%12+1,g.startYear+m.month/12,m.company,if(m.stage=="research")"исследование" else "подтверждённая продажа",m.scope))}}
    private fun rivalCatalog(){form("Модели конкурента"){b->val g=game!!;for(p in g.rivalProjects.filter{it.stage==3}){label(b,"${p.name}: цена ${money(p.price.toLong())}, продано ${p.sold}, остаток ${p.stock}");g.reviews.lastOrNull{it.product=="rival:${p.name}"}?.let{label(b,"Экономные: ${it.value}/100; энтузиасты: ${it.enthusiast}/100")}}}}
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
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    fun update(s:BodyShape?){shape=s;contentDescription=s?.let{"Схема кузова ${it.length} на ${it.width} мм, ${it.doors} двери"}?:"Несогласованные размеры";invalidate()}
    override fun onDraw(c:Canvas){super.onDraw(c);val s=shape?:return;val scale=minOf(width/5100f,height/2050f);if(scale<=0)return;c.save();c.translate((width-s.length*scale)/2,height*.79f);c.scale(scale,scale)
        val l=s.length.toFloat();val h=s.height.toFloat();val a=(s.length-s.wheelbase)/2f;val z=a+s.wheelbase
        paint.color=Color.rgb(52,71,80);c.drawCircle(a,-300f,300f,paint);c.drawCircle(z,-300f,300f,paint)
        val profile=android.graphics.Path().apply{moveTo(0f,-330f);lineTo(70f,-680f);lineTo(l*.23f,-800f);lineTo(l*.39f,-h);lineTo(l*(if(s.base==0) .70f else .84f),-h+s.roof*55f);lineTo(l*(if(s.base==0) .84f else .94f),-820f);lineTo(l-55,-710f);lineTo(l,-330f);lineTo(z+310,-330f);quadTo(z,-920f,z-310,-330f);lineTo(a+310,-330f);quadTo(a,-920f,a-310,-330f);close()}
        paint.color=Color.rgb(54,135,119);c.drawPath(profile,paint);paint.color=Color.rgb(224,231,234);val glass=android.graphics.Path().apply{moveTo(l*.27f,-815f);lineTo(l*.40f,-h+80);lineTo(l*(if(s.base==0).69f else .82f),-h+80+s.roof*55);lineTo(l*(if(s.base==0).80f else .91f),-815f);close()};c.drawPath(glass,paint)
        paint.color=Color.rgb(52,71,80);paint.strokeWidth=22f;for(i in 1..s.doors/2){val x=l*.30f+i*l*.17f;c.drawLine(x,-805f,x,-365f,paint)};paint.strokeWidth=30f+s.wings*22f;c.drawLine(a-350,-760f,a+350,-760f,paint);c.drawLine(z-350,-760f,z+350,-760f,paint);c.restore()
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
    private fun color(rgb:Int){paint.color=rgb or (0xff shl 24);paint.style=Paint.Style.FILL}
    private fun rect(c:Canvas,x:Float,y:Float,w:Float,h:Float,rgb:Int){color(rgb);c.drawRect(x,y,x+w,y+h,paint)}
    private fun line(c:Canvas,x:Float,y:Float,z:Float,w:Float,rgb:Int,thick:Float=3f){color(rgb);paint.strokeWidth=thick;paint.strokeCap=Paint.Cap.ROUND;c.drawLine(x,y,z,w,paint)}
    private fun circle(c:Canvas,x:Float,y:Float,r:Float,rgb:Int){color(rgb);c.drawCircle(x,y,r,paint)}
    private fun poly(c:Canvas,p:FloatArray,rgb:Int){val path=android.graphics.Path();path.moveTo(p[0],p[1]);for(i in 2 until p.size step 2)path.lineTo(p[i],p[i+1]);path.close();color(rgb);c.drawPath(path,paint)}
    private fun text(c:Canvas,s:String,x:Float,y:Float,size:Float=12f){color(0x344750);paint.textSize=size;paint.textAlign=Paint.Align.CENTER;c.drawText(s,x,y,paint)}
    private fun block(c:Canvas,x:Float,y:Float,w:Float,h:Float,depth:Float,front:Int,top:Int,side:Int){val dx=depth*.62f;val dy=depth*.35f;poly(c,floatArrayOf(x,y,x+dx,y-dy,x+w+dx,y-dy,x+w,y),top);poly(c,floatArrayOf(x+w,y,x+w+dx,y-dy,x+w+dx,y+h-dy,x+w,y+h),side);rect(c,x,y,w,h,front)}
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
    override fun onDraw(c:Canvas){super.onDraw(c);c.drawColor(Color.rgb(224,231,234));val m=model;if(m==null){text(c,"Проверьте параметры",width/2f,height/2f,14f*resources.displayMetrics.density);return};val scene=maxOf(530f,m.blockLength.toFloat()+m.blockWidth.toFloat()*.62f+70);val scale=minOf(width/scene,height/300f);if(scale<=0)return;c.save();c.translate((width-scene*scale)/2,(height-300*scale)/2);c.scale(scale,scale)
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
