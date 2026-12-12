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
                form("Важное событие",true){b->items.forEach{label(b,it.text)}}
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
    private fun menu() { inOffice=false;pendingNews.clear();clock.rebase(SystemClock.elapsedRealtime());setContentView(R.layout.menu)
        click(R.id.new_game) { form("Новая игра (заменит сохранение)") { box -> val n=input(box,"Название компании"); button(box,"Создать") { val next=Game(edition,n.text.toString().trim(),if(edition==Edition.automotive)1980 else 2000);game=next;clock.restore(0);pendingNews.clear();save();close();office() } } }
        findViewById<Button>(R.id.continue_game).isEnabled=prefs.contains("world")
        click(R.id.continue_game) { game=Game.decode(edition,prefs.getString("world",null)!!);clock.restore(prefs.getLong("clock_elapsed",0).coerceIn(0,clock.monthMillis-1));office() }
        click(R.id.settings) { form("Настройки") { box -> box.addView(CheckBox(this).apply { text="Не выключать экран";isChecked=prefs.getBoolean("keep_screen",false);setOnCheckedChangeListener{_,value->prefs.edit().putBoolean("keep_screen",value).apply();applyScreenSetting()} }) } }
    }
    private var dialog: Dialog?=null
    private fun close() { dialog?.dismiss() }
    private fun form(title:String, pause:Boolean=false, fill:(LinearLayout)->Unit) { close();val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(16,8,16,8) };fill(box);val scroll=ScrollView(this).apply{addView(box)};val d=if(edition==Edition.automotive && !pause){Dialog(this,R.style.GameTheme).apply{val root=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.VERTICAL;setPadding(16,12,16,12);setBackgroundColor(getColor(R.color.game_surface))};val top=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.HORIZONTAL};button(top,"‹ Назад"){close()};label(top,title);root.addView(top);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f));setContentView(root)}}else AlertDialog.Builder(this).setTitle(title).setView(scroll).setNegativeButton("Закрыть",null).create();dialog=d;modal=true;clockBlocked=pause;clock.rebase(SystemClock.elapsedRealtime());d.setOnDismissListener { if(dialog===d){dialog=null;modal=false;clockBlocked=false;clock.rebase(SystemClock.elapsedRealtime())} };d.show();if(edition==Edition.automotive&&!pause)d.window?.setLayout(-1,-1) }
    private fun label(box:LinearLayout,text:String) { box.addView(TextView(this).apply { this.text=text;textSize=16f;setPadding(4,8,4,8) }) }
    private fun input(box:LinearLayout,hint:String,value:String="",number:Boolean=false):EditText = EditText(this).apply { this.hint=hint;setText(value);isSingleLine=true;if(number)inputType=InputType.TYPE_CLASS_NUMBER;box.addView(this) }
    private fun button(box:LinearLayout,title:String,action:()->Unit) { box.addView(Button(this).apply { text=title;setOnClickListener { safe(action) } },if(box.orientation==LinearLayout.HORIZONTAL)LinearLayout.LayoutParams(0,-2,1f) else LinearLayout.LayoutParams(-1,-2)) }
    private fun office() { inOffice=true;clock.rebase(SystemClock.elapsedRealtime());setContentView(R.layout.office);click(R.id.menu){pauseMenu()}
        click(R.id.headline){news()};click(R.id.office_art){company()}
        val nav=findViewById<LinearLayout>(R.id.navigation);if(edition==Edition.automotive)navButton(nav,"Компания",R.drawable.nav_factory){company()};navButton(nav,"Проекты",R.drawable.nav_products){products()};navButton(nav,"Исследования",R.drawable.nav_research){research()};navButton(nav,"Заводы",R.drawable.nav_factory){factory()};marketButton=navButton(nav,"Рынок",R.drawable.nav_market){market()};navButton(nav,"Новости",R.drawable.nav_news){news()};refresh()
    }
    private var marketButton:Button?=null
    private fun navButton(box:LinearLayout,title:String,icon:Int,action:()->Unit):Button=Button(this).apply{text=title;setCompoundDrawablesWithIntrinsicBounds(0,icon,0,0);compoundDrawablePadding=2;setOnClickListener{safe(action)};box.addView(this,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(3,0,3,0)})}
    private fun company(){form("Компания"){b->val g=game!!;label(b,g.owner);label(b,"Бюджет: ${g.cash} у.е.");label(b,"В разработке: ${g.projects.count{it.stage<3}}; выпущено: ${g.projects.count{it.stage==3}}");label(b,"Продажи за месяц: ${g.projects.sumOf{it.lastSold}} шт.");button(b,"Проекты"){products()}}}
    private fun pauseMenu(){form("Пауза",true){b->button(b,"Продолжить"){close()};button(b,"Сохранить"){save();Toast.makeText(this,"Игра сохранена",Toast.LENGTH_SHORT).show()};button(b,"Главное меню"){save();close();menu()}}}
    private fun refreshDate(){val g=game?:return;findViewById<TextView>(R.id.date).text="%02d.%s".format(clock.day(g.month,g.startYear),g.date)}
    private fun refresh() { val g=game!!;if(!inOffice)return;findViewById<TextView>(R.id.budget).text="${g.owner}: ${g.cash} у.е.";refreshDate();findViewById<TextView>(R.id.headline).text="Новости  •  "+(g.news.lastOrNull()?.text?:"Нет новых событий");findViewById<TextView>(R.id.sales).text="За месяц: ${g.projects.sumOf{it.lastSold}} шт.\n\n"+g.projects.filter{it.stage==3}.joinToString("\n\n") { "${it.name}\n${it.lastSold} шт.  |  склад ${it.stock}" };findViewById<TextView>(R.id.office_status).text="Проекты: ${g.projects.count{it.stage<3}}   •   Модели: ${g.projects.count{it.stage==3}}";findViewById<SalesGraph>(R.id.sales_graph).update(g.salesHistory);marketButton?.text=if(g.inbox().isEmpty())"Рынок" else "Рынок (${g.inbox().size})" }
    private fun advance() { val important=game!!.advance().filter{it.important};save();refresh();pendingNews.addAll(important) }
    private fun change(action:()->Unit) { action();save();refresh();close() }
    private fun research() { form("Исследования"){b->val g=game!!;label(b,if(g.researched)"Интеграция освоена" else if(g.researchDue>=0)"Осталось ${g.researchDue-g.month} мес." else "Интеграция: 500 у.е., 2 месяца");if(g.researchDue<0)button(b,"Исследовать"){change{g.research()}}} }
    private fun products() { form("Продукты"){b->val g=game!!;for(k in edition.kinds)button(b,"Создать: $k"){designer(k)};for(p in g.projects){label(b,p.name+": "+listOf("Прототип","Готов","Анонсирован","Выпущен")[p.stage]);if(p.stage in 1..2)button(b,if(p.stage==1)"Анонс" else "Выпустить"){change{g.progress(p.name)}}}} }
    private fun designer(kind:String) { form(kind){b->val g=game!!;val n=input(b,"Название модели");val price=input(b,"Цена",g.referencePrice.toString(),true);val plan=input(b,"План","10",true);if(g.historical){label(b,"Права на кузов: "+g.ownedBodies.joinToString{if(it==0)"Седан" else "Хэтчбек"}.ifEmpty{"Нет"});for(i in g.availableModels("Кузов"))if(i !in g.ownedBodies)button(b,if(i==0)"Купить право на седан — 12 000" else "Купить право на хэтчбек — 16 000"){g.buyBody(i);save();refresh();designer(kind)}};val choices=g.roles(kind).mapIndexed { i,r->label(b,r);Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,g.availableModels(r).map{m->val part=g.parts(kind,List(g.roles(kind).size){if(it==i)m else 0})[i];"${part.model} — ${part.cost}"});b.addView(this) } };if(g.historical)label(b,"Новые позиции поставщиков появляются постепенно. Исследования будут расширять собственные возможности компании.");label(b,"Сборка: ${g.assemblyCost} у.е. на единицу; прототип: ${g.prototypeCost} у.е., 2 месяца");button(b,"Оценить себестоимость"){Toast.makeText(this,"${g.cost(kind,choices.map{it.selectedItemPosition})} у.е.",Toast.LENGTH_SHORT).show()};button(b,"Разрабатывать"){change{g.create(n.text.toString(),kind,choices.map{it.selectedItemPosition},price.text.toString().toInt(),plan.text.toString().toInt())}}} }
    private fun factory() { form("Производство"){b->val g=game!!;label(b,"Общая мощность: ${g.capacity} за месяц (пробный сценарий)");for(p in g.projects.filter{it.stage==3}){label(b,"${p.name}: склад ${p.stock}, всего продано ${p.sold}");val price=input(b,"Цена",p.price.toString(),true);val plan=input(b,"План",p.plan.toString(),true);button(b,"Применить"){change{g.configure(p.name,price.text.toString().toInt(),plan.text.toString().toInt())}}}} }
    private fun market() { form("Рынок и контракты"){b->val g=game!!
        button(b,"Входящие предложения (${g.inbox().size})"){inbox()}
        button(b,"Закупить комплектующие"){buyParts()}
        button(b,"Предложить поставку комплектующих"){tradeForm(true,false)}
        button(b,"Продать продукцию компании"){tradeForm(false,true)}
        button(b,"Предложить долгосрочный контракт"){tradeForm(false,false)}
        for((id,c) in g.contracts())label(b,"$id: ${c.offer.product}, ${c.state}, поставок ${c.delivered}/${c.periods}, пропуски ${c.sellerMisses}/${c.buyerMisses}")
        for((id,o) in g.offers())label(b,"$id: ${o.product}, ${o.quantity} шт., ${o.state}")
    } }
    private fun inbox(){form("Входящие предложения"){b->val g=game!!;if(g.inbox().isEmpty())label(b,"Нет новых предложений");for((id,c) in g.inbox()){val o=c.offer;label(b,"${c.proposer}: ${if(o.buyer==g.owner)"Поставка" else "Покупка"} ${o.product}\n${o.quantity} шт. × ${o.price} у.е. / месяц, ${c.periods} мес.");button(b,"Принять"){change{g.answerIncoming(id,true)}};button(b,"Отклонить"){change{g.answerIncoming(id,false)}}}}}
    private fun choose(b:LinearLayout,values:List<String>):Spinner=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,values);b.addView(this) }
    private fun buyParts(){form("Закупка"){b->val g=game!!;val catalog=g.catalog();for((id,price,stock) in catalog)label(b,"$id: $price, у поставщика $stock, у вас ${g.inventory(id)}")
        val choice=choose(b,catalog.map{it.first});val qty=input(b,"Целевой запас","10",true);val price=input(b,"Максимальная цена",(catalog.maxOfOrNull{it.second}?:45).toString(),true)
        button(b,"Закупить"){change{g.buy(choice.selectedItem.toString(),qty.text.toString().toInt(),price.text.toString().toInt())}}
    }}
    private fun tradeForm(supply:Boolean,spot:Boolean){form(if(spot)"Коммерческое предложение" else "Контракт"){b->val g=game!!;val items=if(supply)g.catalog().map{it.first}else g.projects.filter{it.stage==3}.map{it.name}
        if(items.isEmpty()){label(b,"Сначала выпустите продукт");return@form}
        val item=choose(b,items);val qty=input(b,"Количество","10",true);val price=input(b,"Цена единицы",if(supply)(g.catalog().maxOfOrNull{it.second}?:45).toString() else g.referencePrice.toString(),true);val periods=if(spot)null else input(b,"Месяцев","3",true)
        button(b,"Отправить"){change{val id=java.util.UUID.randomUUID().toString();val name=item.selectedItem.toString();val q=qty.text.toString().toInt();val p=price.text.toString().toInt();if(spot)g.offerSale(id,name,q,p)else if(supply)g.proposeSupply(id,name,q,p,periods!!.text.toString().toInt())else g.proposeSale(id,name,q,p,periods!!.text.toString().toInt())}}
    }}
    private fun news() { form("Новости"){b->button(b,"История технологий"){technologyHistory()};button(b,"Модели конкурента"){rivalCatalog()};game!!.news.asReversed().take(100).forEach{label(b,it.text)}} }
    private fun technologyHistory(){form("История технологий"){b->val g=game!!;if(!g.verifiedHistory)label(b,"История до перехода на новый формат неполная. Первенство по отраслям не утверждается.");for(m in g.milestones.asReversed().filter{it.stage=="commercial"||it.company==g.owner})label(b,"%02d.%d — %s: %s / %s".format(m.month%12+1,g.startYear+m.month/12,m.company,if(m.stage=="research")"исследование" else "подтверждённая продажа",m.scope))}}
    private fun rivalCatalog(){form("Модели конкурента"){b->val g=game!!;for(p in g.rivalProjects.filter{it.stage==3}){label(b,"${p.name}: цена ${p.price}, продано ${p.sold}, остаток ${p.stock}");g.reviews.lastOrNull{it.product=="rival:${p.name}"}?.let{label(b,"Экономные: ${it.value}/100; энтузиасты: ${it.enthusiast}/100")}}}}
    @Deprecated("Legacy navigation for API 24+") override fun onBackPressed() { if(inOffice){safe{pauseMenu()}}else super.onBackPressed() }
}

/** Actual saved monthly unit sales, not mockup numbers. */
class SalesGraph(context:android.content.Context,attrs:android.util.AttributeSet?):View(context,attrs){
    private var series:List<Int> = emptyList()
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    fun update(values:List<Int>){series=values.takeLast(12);contentDescription=if(series.isEmpty())"Нет данных о продажах" else "Продажи по месяцам: "+series.joinToString();invalidate()}
    override fun onDraw(canvas:Canvas){super.onDraw(canvas);val w=width.toFloat();val h=height.toFloat();if(w<8||h<8)return;paint.strokeWidth=1f;paint.color=Color.rgb(197,209,213);for(i in 1..3)canvas.drawLine(4f,h*i/4,w-4,h*i/4,paint);if(series.isEmpty())return;paint.color=Color.rgb(54,135,119);paint.strokeWidth=3f;val maximum=(series.maxOrNull()?:0).coerceAtLeast(1);val x:(Int)->Float={i->4+(w-8)*i/11};val y:(Int)->Float={v->h-5-(h-10)*v/maximum};for(i in 1 until series.size)canvas.drawLine(x(i-1),y(series[i-1]),x(i),y(series[i]),paint);for(i in series.indices)canvas.drawCircle(x(i),y(series[i]),3f,paint)}
}
