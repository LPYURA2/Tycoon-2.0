package org.tycoon2.nativegame

/** Dates follow history; economic coefficients are illustrative gameplay balance. */
data class WorldEvent(val id:String,val month:Int,val date:String,val title:String,val effect:String)
object HistoricalWorld {
    val events=listOf(
        WorldEvent("germany",129,"03.10.1990","Объединение Германии","Спрос на немецком рынке +20%. Имущество и компании сохраняются."),
        WorldEvent("cis",144,"08–26.12.1991","Распад СССР и формирование СНГ","РСФСР становится Россией, Украинская ССР — Украиной. Внутренний маршрут становится международным: $100 → $300, 1 → 2 мес. Переходный спад спроса и цен до 1995 года. Оплаченные грузы сохраняют срок."),
        WorldEvent("transition_end",180,"01.01.1995","Завершение переходного спада (игровая модель)","Временные коэффициенты спроса и цен России и Украины сняты. Новые границы сохраняются."),
        WorldEvent("europe",180,"01.01.1995","Швеция вступает в ЕС","Упрощение торговли Германия — Швеция: доставка $250 → $150 (игровой тариф)."),
        WorldEvent("crisis",345,"09.2008","Мировой финансовый кризис","Спрос −25%, ориентир цены −10% на всех рынках на 24 игровых месяца."),
        WorldEvent("crisis_end",369,"01.10.2010","Окончание кризисного эффекта (игровая модель)","Временные коэффициенты кризиса сняты.")
    )
    fun available(country:Country,tick:Int)=country==Country.UA||country.available(tick)
    fun name(country:Country,tick:Int)=if(country==Country.UA&&tick<144)"СССР · Украинская ССР" else country.nameAt(tick)
    fun jurisdiction(country:Country,tick:Int)=if(tick<144&&country in listOf(Country.RU,Country.UA))"СССР" else country.nameAt(tick)
    fun sovietRoute(a:Country,b:Country)=a!=b&&a in listOf(Country.RU,Country.UA)&&b in listOf(Country.RU,Country.UA)
    fun freight(a:Country,b:Country,tick:Int):Int=when{
        a==b->100
        sovietRoute(a,b)->if(tick<144)100 else 300
        tick>=180&&setOf(a,b)==setOf(Country.DE,Country.SE)->150
        else->b.freightFrom(a)
    }
    fun duration(a:Country,b:Country,tick:Int)=if(sovietRoute(a,b))if(tick<144)1 else 2 else if(a.continent==b.continent)1 else 2
    fun demand(country:Country,base:Int,tick:Int):Int {
        val region=base.toLong()*country.scale/100
        val transition=if(country in listOf(Country.RU,Country.UA)&&tick in 144..179)70 else 100
        val germany=if(country==Country.DE&&tick>=129)120 else 100
        val crisis=if(tick in 345..368)75 else 100
        return (region*transition*germany*crisis/1000000).coerceIn(1,Int.MAX_VALUE.toLong()).toInt()
    }
    fun reference(country:Country,tick:Int):Int {
        val transition=if(country in listOf(Country.RU,Country.UA)&&tick in 144..179)80 else 100
        val crisis=if(tick in 345..368)90 else 100
        return (country.price*transition*crisis/10000).coerceAtLeast(1)
    }
}
