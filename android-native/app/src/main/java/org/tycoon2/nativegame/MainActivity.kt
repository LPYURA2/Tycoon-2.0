package org.tycoon2.nativegame

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.*
import android.text.InputType

class MainActivity : Activity() {
    private val edition by lazy { Edition.valueOf(BuildConfig.FLAVOR) }
    private val prefs by lazy { getSharedPreferences("tycoon_native", MODE_PRIVATE) }
    private var game: Game? = null
    private var speed = 0
    private var inOffice = false
    private var modal = false
    private val handler = Handler(Looper.getMainLooper())
    private val timer = object: Runnable { override fun run() { if(inOffice && !modal && speed>0) safe { advance() }; handler.postDelayed(this, delay()) } }
    private fun delay() = (prefs.getInt("seconds",6)*1000L / speed.coerceAtLeast(1))
    override fun onCreate(state: Bundle?) { super.onCreate(state); menu() }
    override fun onResume() { super.onResume(); handler.removeCallbacks(timer); handler.postDelayed(timer,delay()) }
    override fun onPause() { speed=0;handler.removeCallbacks(timer);safe { save() };super.onPause() }
    private fun save() { game?.let { check(prefs.edit().putString("world",it.encode()).commit()) { "Не удалось сохранить игру" } } }
    private fun safe(block:()->Unit) { try { block() } catch(e:Exception) { Toast.makeText(this,e.message ?: "Ошибка операции",Toast.LENGTH_LONG).show() } }
    private fun click(id:Int, action:()->Unit) { findViewById<View>(id).setOnClickListener { safe(action) } }
    private fun menu() { speed=0;inOffice=false;setContentView(R.layout.menu)
        click(R.id.new_game) { form("Новая игра (заменит сохранение)") { box -> val n=input(box,"Название компании"); button(box,"Создать") { val next=Game(edition,n.text.toString().trim());game=next;save();close();office() } } }
        findViewById<Button>(R.id.continue_game).isEnabled=prefs.contains("world")
        click(R.id.continue_game) { game=Game.decode(edition,prefs.getString("world",null)!!);office() }
        click(R.id.settings) { form("Настройки") { box -> label(box,"Секунд на игровой месяц");for(s in listOf(3,6,12)) button(box,"$s сек.") { prefs.edit().putInt("seconds",s).apply();close() } } }
    }
    private var dialog: AlertDialog?=null
    private fun close() { dialog?.dismiss() }
    private fun form(title:String, fill:(LinearLayout)->Unit) { close();val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(16,8,16,8) };fill(box);val scroll=ScrollView(this).apply{addView(box)};val d=AlertDialog.Builder(this).setTitle(title).setView(scroll).setNegativeButton("Закрыть",null).create();dialog=d;modal=true;d.setOnDismissListener { modal=false };d.show() }
    private fun label(box:LinearLayout,text:String) { box.addView(TextView(this).apply { this.text=text;textSize=16f;setPadding(4,8,4,8) }) }
    private fun input(box:LinearLayout,hint:String,value:String="",number:Boolean=false):EditText = EditText(this).apply { this.hint=hint;setText(value);isSingleLine=true;if(number)inputType=InputType.TYPE_CLASS_NUMBER;box.addView(this) }
    private fun button(box:LinearLayout,title:String,action:()->Unit) { box.addView(Button(this).apply { text=title;setOnClickListener { safe(action) } },if(box.orientation==LinearLayout.HORIZONTAL)LinearLayout.LayoutParams(0,-2,1f) else LinearLayout.LayoutParams(-1,-2)) }
    private fun office() { inOffice=true;setContentView(R.layout.office);click(R.id.menu){save();menu()}
        val time=findViewById<LinearLayout>(R.id.time_controls);button(time,"Пауза"){speed=0};button(time,"▶"){speed=1};button(time,"▶▶"){speed=3};button(time,"+ месяц"){advance()}
        val nav=findViewById<LinearLayout>(R.id.navigation);button(nav,"Продукты"){products()};button(nav,"НИОКР"){research()};button(nav,"Завод"){factory()};button(nav,"Рынок"){market()};button(nav,"Новости"){news()};refresh()
    }
    private fun refresh() { val g=game!!;if(!inOffice)return;findViewById<TextView>(R.id.budget).text="${g.owner}: ${g.cash} у.е.";findViewById<TextView>(R.id.date).text=g.date;findViewById<TextView>(R.id.headline).text=g.news.lastOrNull()?.text?:"Нет новых событий";findViewById<TextView>(R.id.sales).text="Продажи за месяц\n\n"+g.projects.joinToString("\n") { "${it.name}: ${it.lastSold} шт." } }
    private fun advance() { val important=game!!.advance().filter{it.important};save();refresh();if(important.isNotEmpty())form("Важное событие"){b->important.forEach{label(b,it.text)}} }
    private fun change(action:()->Unit) { action();save();refresh();close() }
    private fun research() { form("Исследования"){b->val g=game!!;label(b,if(g.researched)"Интеграция освоена" else if(g.researchDue>=0)"Осталось ${g.researchDue-g.month} мес." else "Интеграция: 500 у.е., 2 месяца");if(g.researchDue<0)button(b,"Исследовать"){change{g.research()}}} }
    private fun products() { form("Продукты"){b->val g=game!!;for(k in edition.kinds)button(b,"Создать: $k"){designer(k)};for(p in g.projects){label(b,p.name+": "+listOf("Прототип","Готов","Анонсирован","Выпущен")[p.stage]);if(p.stage in 1..2)button(b,if(p.stage==1)"Анонс" else "Выпустить"){change{g.progress(p.name)}}}} }
    private fun designer(kind:String) { form(kind){b->val g=game!!;val n=input(b,"Название модели");val price=input(b,"Цена","220",true);val plan=input(b,"План","10",true);val choices=g.roles(kind).map { r->label(b,r);Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("Standard — 25","Pro — 45"));b.addView(this) } };label(b,"Сборка: 15 у.е. на единицу; прототип: 500 у.е., 2 месяца");button(b,"Оценить себестоимость"){Toast.makeText(this,"${g.cost(kind,choices.map{it.selectedItemPosition})} у.е.",Toast.LENGTH_SHORT).show()};button(b,"Разрабатывать"){change{g.create(n.text.toString(),kind,choices.map{it.selectedItemPosition},price.text.toString().toInt(),plan.text.toString().toInt())}}} }
    private fun factory() { form("Производство"){b->val g=game!!;label(b,"Общая мощность: 40 за месяц (пробный сценарий)");for(p in g.projects.filter{it.stage==3}){label(b,"${p.name}: склад ${p.stock}, всего продано ${p.sold}");val price=input(b,"Цена",p.price.toString(),true);val plan=input(b,"План",p.plan.toString(),true);button(b,"Применить"){change{g.configure(p.name,price.text.toString().toInt(),plan.text.toString().toInt())}}}} }
    private fun market() { form("Рынок и контракты"){b->val g=game!!
        button(b,"Закупить комплектующие"){buyParts()}
        button(b,"Предложить поставку комплектующих"){tradeForm(true,false)}
        button(b,"Продать продукцию компании"){tradeForm(false,true)}
        button(b,"Предложить долгосрочный контракт"){tradeForm(false,false)}
        for((id,c) in g.contracts())label(b,"$id: ${c.offer.product}, ${c.state}, поставок ${c.delivered}/${c.periods}, пропуски ${c.sellerMisses}/${c.buyerMisses}")
        for((id,o) in g.offers())label(b,"$id: ${o.product}, ${o.quantity} шт., ${o.state}")
    } }
    private fun choose(b:LinearLayout,values:List<String>):Spinner=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,values);b.addView(this) }
    private fun buyParts(){form("Закупка"){b->val g=game!!;val catalog=g.catalog();for((id,price,stock) in catalog)label(b,"$id: $price, у поставщика $stock, у вас ${g.inventory(id)}")
        val choice=choose(b,catalog.map{it.first});val qty=input(b,"Целевой запас","10",true);val price=input(b,"Максимальная цена","45",true)
        button(b,"Закупить"){change{g.buy(choice.selectedItem.toString(),qty.text.toString().toInt(),price.text.toString().toInt())}}
    }}
    private fun tradeForm(supply:Boolean,spot:Boolean){form(if(spot)"Коммерческое предложение" else "Контракт"){b->val g=game!!;val items=if(supply)g.catalog().map{it.first}else g.projects.filter{it.stage==3}.map{it.name}
        if(items.isEmpty()){label(b,"Сначала выпустите продукт");return@form}
        val item=choose(b,items);val qty=input(b,"Количество","10",true);val price=input(b,"Цена единицы",if(supply)"45" else "200",true);val periods=if(spot)null else input(b,"Месяцев","3",true)
        button(b,"Отправить"){change{val id=java.util.UUID.randomUUID().toString();val name=item.selectedItem.toString();val q=qty.text.toString().toInt();val p=price.text.toString().toInt();if(spot)g.offerSale(id,name,q,p)else if(supply)g.proposeSupply(id,name,q,p,periods!!.text.toString().toInt())else g.proposeSale(id,name,q,p,periods!!.text.toString().toInt())}}
    }}
    private fun news() { form("Новости"){b->game!!.news.asReversed().take(100).forEach{label(b,it.text)}} }
    @Deprecated("Legacy navigation for API 24+") override fun onBackPressed() { if(inOffice){safe{save();menu()}}else super.onBackPressed() }
}
