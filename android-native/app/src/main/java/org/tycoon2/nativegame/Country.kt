package org.tycoon2.nativegame

/** Illustrative addressable markets, not national economic statistics. */
enum class Country(val title:String,val continent:String,val scale:Int,val price:Int,val offset:Int){
    LOCAL("Местный рынок","",100,6900,0), US("США","Северная Америка",140,7800,11),
    DE("Германия","Европа",115,7600,23), JP("Япония","Азия",110,7000,37),
    SE("Швеция","Европа",75,7400,47), BR("Бразилия","Южная Америка",95,5800,59),
    ZA("ЮАР","Африка",65,5700,71), AU("Австралия","Океания",80,7100,83),
    RU("Россия","Европа / Азия",100,5900,97), UA("Украина","Европа",65,5400,109);
    fun available(tick:Int)=this!=UA || tick>=144
    fun nameAt(tick:Int)=when{this==DE && tick<129->"ФРГ";this==RU && tick<144->"СССР · РСФСР";else->title}
    fun reference(tick:Int)=if(this==RU && tick in 144..179)price*80/100 else price
    fun demand(base:Int,tick:Int)=if(!available(tick))0 else (base*scale/100*(if(this==RU && tick in 144..179)70 else 100)/100).coerceAtLeast(1)
    fun freightFrom(home:Country)=if(this==home)100 else if(continent==home.continent)250 else 450
    companion object {fun playable(tick:Int)=entries.filter{it!=LOCAL && it.available(tick)}}
}
