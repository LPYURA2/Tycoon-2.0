package org.tycoon2.nativegame

/** Fictional independent automakers. Country denotes headquarters, not yet a sales territory. */
internal data class AutomakerSpec(val id:Int,val name:String,val country:Country,val strategy:String,val modelPrefix:String,val bodies:List<Int>,val capital:Long,val capacity:Int,val overhead:Int){
    fun identity(owner:String)=if(name==owner)name+" · Auto" else name
    companion object {val firms=listOf(
        AutomakerSpec(0,"Aster Motors",Country.JP,"Доступные автомобили","Aster",listOf(1,2),350000,24,950),
        AutomakerSpec(1,"Cobalt Automotive",Country.DE,"Комфорт и качество","Cobalt",listOf(0,3),450000,30,1250))}
}
internal class AutomakerState(val spec:AutomakerSpec,val name:String){
    var exportCountry:Country?=null
    var exportDue=-1
    val knowledge=linkedMapOf<Pair<String,Int>,Int>()
    val models=mutableListOf<Product>()
}
data class AutomakerReport(val name:String,val country:Country,val strategy:String,val cash:Long,val capacity:Int,val researched:Int,val researchCount:Int,val models:List<Product>)

/** A small, deterministic commercial policy. Uses actual inventory and prior sales, not player identity. */
internal data class CommercialDecision(val price:Int,val plan:Int)
internal object AutomakerCommercialPolicy{
    /** Allocate shared factory capacity proportionally to requested plans with deterministic rotating ties. */
    fun allocatePlans(requested:Map<String,Int>,capacity:Int,month:Int):Map<String,Int>{
        require(capacity>=0&&month>=0&&requested.values.all{it>=0})
        if(requested.values.sumOf{it.toLong()}<=capacity)return requested.toMap()
        val bids=requested.map{(name,plan)->MarketBid(name,"factory",plan,plan)}
        return CompetitiveMarket.allocate(capacity,bids,mapOf("factory" to capacity),month)
    }
    fun decide(price:Int,unit:Int,stock:Int,sold:Int,target:Int,capacity:Int,retired:Boolean=false):CommercialDecision{
        require(price>0&&unit>0&&stock>=0&&sold>=0&&target>0&&capacity>=0)
        val floor=unit+200
        val excess=stock.toLong()>maxOf(2L*target,2L*sold)
        val stagnant=stock>=target&&sold==0
        val clearance=retired&&stock>0&&sold<stock
        val nextPrice=when{
            (excess||stagnant||clearance)&&price>floor->maxOf(floor,price-maxOf(1,price/20))
            !retired&&sold>=target&&stock<target->minOf(maxOf(price,unit*2),price+50)
            else->price
        }
        val plan=if(retired)0 else (sold.toLong()+target-stock).coerceIn(0L,capacity.toLong()).toInt()
        return CommercialDecision(nextPrice,plan)
    }
}
