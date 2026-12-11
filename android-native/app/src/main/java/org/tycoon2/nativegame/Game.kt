package org.tycoon2.nativegame

import java.util.Properties
import java.io.StringReader
import java.io.StringWriter

enum class Edition(val kinds: List<String>) { automotive(listOf("Автомобиль")), technology(listOf("Смартфон", "Консоль")) }
data class Part(val role: String, val model: String, val cost: Int, val quality: Int)
data class Product(val name: String, val kind: String, val models: List<Int>, var price: Int, var plan: Int, val due: Int, var stage: Int = 0, var stock: Int = 0, var sold: Long = 0, var lastSold: Int = 0)
data class News(val month: Int, val text: String, val important: Boolean = false)

// Native slice, not yet a full port of the reference simulation.
class Game(val edition: Edition, val owner: String) {
    init { require(owner.isNotBlank() && owner.length <= 32) }
    var month = 0; private set
    var cash = 40000L; private set
    var researchDue = -1; private set
    var first: String? = null; private set
    var rivalSold = 0L; private set
    private val products = mutableListOf<Product>()
    private val history = mutableListOf<News>()
    val projects get() = products.map { it.copy(models = it.models.toList()) }
    val news get() = history.toList()
    val researched get() = researchDue >= 0 && month >= researchDue
    val date get() = "%02d.%d".format(month % 12 + 1, 2000 + month / 12)
    fun roles(kind: String): List<String> {
        require(kind in edition.kinds)
        return when(kind) { "Автомобиль" -> listOf("Платформа", "Двигатель", "Трансмиссия"); "Смартфон" -> listOf("Плата", "Процессор", "Экран", "Батарея"); else -> listOf("Плата", "Процессор", "Память", "Охлаждение") }
    }
    fun parts(kind: String, models: List<Int>): List<Part> {
        val roles = roles(kind); require(models.size == roles.size && models.all { it in 0..1 })
        return roles.zip(models).map { (r,m) -> Part(r, if(m==0) "Standard" else "Pro", if(m==0) 25 else 45, if(m==0) 65 else 85) }
    }
    fun cost(kind: String, models: List<Int>) = 15 + parts(kind, models).sumOf { it.cost }
    fun research() { require(researchDue == -1 && cash >= 500) { "Исследование уже начато или недостаточно средств" }; cash -= 500; researchDue = month + 2 }
    fun create(name: String, kind: String, models: List<Int>, price: Int, plan: Int) {
        parts(kind, models)
        require(researched && cash >= 500 && name.isNotBlank() && name.length <= 40 && products.none { it.name == name } && price in 1..1000000 && plan in 0..10000) { "Проверьте исследование, бюджет и параметры проекта" }
        cash -= 500; products += Product(name,kind,models.toList(),price,plan,month+2)
    }
    fun progress(name: String) {
        val p = products.first { it.name == name }; require(p.stage in 1..2) { "Проект не готов" }
        p.stage++; history += News(month, if(p.stage==2) "$owner: анонс ${p.name}" else "$owner: выпуск ${p.name}")
    }
    fun configure(name: String, price: Int, plan: Int) { require(price in 1..1000000 && plan in 0..10000); val p = products.first { it.name == name }; p.price=price; p.plan=plan }
    private fun recordFirst(who: String) { if(first==null) { first=who; history += News(month,"$who: первое коммерческое внедрение технологии интеграции",true) } }
    fun advance(): List<News> {
        val start = history.size; month++
        if(researchDue==month) history += News(month,"$owner: исследование завершено")
        products.filter { it.stage==0 && it.due<=month }.forEach { it.stage=1 }
        if(month==3) history += News(month,"Northstar анонсирует новую модель")
        val rival = if(month>=4) 20 else 0
        if(rival>0) { if(rivalSold==0L) { history += News(month,"Northstar: первая продажа"); recordFirst("Northstar") }; rivalSold+=rival }
        var capacity=40
        if(cash>=50) cash-=50 else capacity=0
        val demand=edition.kinds.associateWith { 60-rival }.toMutableMap()
        for(p in products) {
            p.lastSold=0
            if(p.stage!=3) continue
            val unit=cost(p.kind,p.models); val n=minOf(p.plan,capacity,(cash/unit).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            cash-=n.toLong()*unit; capacity-=n; p.stock+=n
            val quality=parts(p.kind,p.models).sumOf { it.quality } / p.models.size
            val quota=minOf(demand.getValue(p.kind), (demand.getValue(p.kind).toLong()*quality*3/p.price).toInt())
            val sold=minOf(p.stock,quota); p.stock-=sold; demand[p.kind]=demand.getValue(p.kind)-sold
            if(sold>0 && p.sold==0L) { history += News(month,"$owner: первая продажа ${p.name}"); recordFirst(owner); history += News(month,"Оценка ${p.name}: качество $quality, цена ${p.price}") }
            p.sold+=sold; p.lastSold=sold; cash+=sold.toLong()*p.price
        }
        return history.drop(start)
    }
    fun encode(): String {
        val p=Properties(); fun put(k:String,v:Any) { p.setProperty(k,v.toString()) }
        put("version",1);put("edition",edition.name);put("owner",owner);put("month",month);put("cash",cash);put("research",researchDue);put("first",first?:"");put("rival",rivalSold)
        put("products",products.size); products.forEachIndexed { i,x -> val k="p.$i."; put(k+"name",x.name);put(k+"kind",x.kind);put(k+"models",x.models.joinToString(","));put(k+"price",x.price);put(k+"plan",x.plan);put(k+"due",x.due);put(k+"stage",x.stage);put(k+"stock",x.stock);put(k+"sold",x.sold);put(k+"last",x.lastSold) }
        put("news",history.size);history.forEachIndexed { i,n -> put("n.$i.month",n.month);put("n.$i.text",n.text);put("n.$i.important",n.important) }
        return StringWriter().also { p.store(it,null) }.toString()
    }
    companion object {
        fun decode(edition: Edition, text: String): Game {
            val p=Properties().apply { load(StringReader(text)) }
            fun get(k:String)=requireNotNull(p.getProperty(k))
            fun num(k:String)=get(k).toInt()
            require(num("version")==1 && get("edition")==edition.name)
            val g=Game(edition,get("owner"));g.month=num("month");g.cash=get("cash").toLong();g.researchDue=num("research");g.first=get("first").ifEmpty { null };g.rivalSold=get("rival").toLong()
            require(g.month>=0 && g.cash>=0 && g.researchDue>=-1 && g.rivalSold>=0)
            repeat(num("products").also { require(it>=0) }) { i -> val k="p.$i."; val x=Product(get(k+"name"),get(k+"kind"),get(k+"models").split(',').map { it.toInt() },num(k+"price"),num(k+"plan"),num(k+"due"),num(k+"stage"),num(k+"stock"),get(k+"sold").toLong(),num(k+"last"));g.parts(x.kind,x.models);require(x.stage in 0..3 && x.price in 1..1000000 && x.plan in 0..10000 && x.stock>=0 && x.sold>=0 && x.lastSold>=0 && g.products.none { it.name==x.name });g.products+=x }
            repeat(num("news").also { require(it>=0) }) { i -> val m=num("n.$i.month"); require(m in 0..g.month);g.history+=News(m,get("n.$i.text"),get("n.$i.important").toBooleanStrict()) }
            return g
        }
    }
}
