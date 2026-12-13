package org.tycoon2.nativegame

/** Reusable allocation of finite demand groups. Scores and weights are game balance, not statistics. */
enum class CustomerGroup(val title:String){ ECONOMY("Экономные"), FAMILY("Семейные"), SPORT("Энтузиасты"), COMFORT("Комфорт") }
data class CustomerOffer(val id:String,val company:String,val stock:Int,val weights:Map<CustomerGroup,Int>,val ceilings:Map<CustomerGroup,Int>){init{require(stock>=0&&weights.values.all{it>=0}&&ceilings.values.all{it>=0})}}
object CustomerMarket {
    fun demand(total:Int,country:Country,month:Int):Map<CustomerGroup,Int>{
        require(total>=0&&month>=0)
        val weights=when(country){Country.US->listOf(30,40,15,15);Country.JP->listOf(45,30,15,10);Country.DE,Country.SE->listOf(30,40,10,20);Country.RU,Country.UA,Country.BR,Country.ZA->listOf(55,30,10,5);else->listOf(40,35,15,10)}.toMutableList()
        // Gradual shift in the illustrative market, not a date-specific historical event.
        val shift=minOf(10,month/36);weights[0]-=shift;weights[3]+=shift
        val n=weights.map{(total.toLong()*it/100).toInt()}.toMutableList();val order=weights.indices.sortedByDescending{total.toLong()*weights[it]%100};for(i in 0 until total-n.sum())n[order[i]]++
        return CustomerGroup.entries.zip(n).toMap()
    }
    fun appeal(group:CustomerGroup,body:Int,v:VehicleEstimate,quality:Int,price:Int,reference:Int):Int{
        require(price>0&&reference>0&&quality in 1..100)
        val affordability=(100L*reference/price).coerceIn(0,100).toInt();val economy=(140-v.consumption).coerceIn(0,100)
        val fit=when(group){CustomerGroup.ECONOMY->if(body==1)8 else 0;CustomerGroup.FAMILY->if(body in listOf(0,2,7))10 else if(body in listOf(3,4)) -12 else 0;CustomerGroup.SPORT->if(body in listOf(3,4))10 else 0;CustomerGroup.COMFORT->if(body==0||body==2)5 else 0}
        val score=when(group){CustomerGroup.ECONOMY->(affordability*5+economy*3+quality*2)/10;CustomerGroup.FAMILY->(v.practical*4+v.ride*3+affordability*2+quality)/10;CustomerGroup.SPORT->(v.performance*5+v.grip*3+v.braking+quality)/10;CustomerGroup.COMFORT->(v.ride*5+quality*3+v.braking+v.performance)/10}
        return (score+fit).coerceIn(1,100)
    }
    fun willingness(group:CustomerGroup,reference:Int)=((reference.toLong()*when(group){CustomerGroup.ECONOMY->85;CustomerGroup.FAMILY->110;CustomerGroup.SPORT->155;CustomerGroup.COMFORT->175})/100).coerceIn(1,Int.MAX_VALUE.toLong()).toInt()
    /** Price is evaluated for every customer group, including comfort and sport.
     * High intrinsic appeal permits a modest premium; the score is not a sales forecast.
     */
    fun priceAdjustedAppeal(group:CustomerGroup,score:Int,price:Int,reference:Int):Int{
        require(score in 1..100&&price>0&&reference>0)
        val acceptable=willingness(group,reference).toLong()*(100+(score-60).coerceAtLeast(0)/2)/100
        val factor=(acceptable*100/price).coerceIn(20L,120L)
        return (score*factor/100).toInt().coerceIn(1,100)
    }
    fun allocate(demand:Map<CustomerGroup,Int>,offers:List<CustomerOffer>,limits:Map<String,Int>,tick:Int,onGroup:((CustomerGroup,Map<String,Int>)->Unit)?=null):Map<String,Int>{
        require(tick>=0&&demand.values.all{it>=0}&&offers.map{it.id}.distinct().size==offers.size&&limits.values.all{it>=0}&&offers.all{it.company in limits})
        val result=offers.associate{it.id to 0}.toMutableMap();val remaining=limits.toMutableMap();val groups=CustomerGroup.entries
        for(i in groups.indices){val group=groups[(i+tick%groups.size)%groups.size];val bids=offers.map{MarketBid(it.id,it.company,minOf(it.stock-result.getValue(it.id),it.ceilings[group]?:0),it.weights[group]?:0)};val n=CompetitiveMarket.allocate(demand[group]?:0,bids,remaining,tick)
            onGroup?.invoke(group,n)
            for(o in offers){val sold=n.getValue(o.id);result[o.id]=result.getValue(o.id)+sold;remaining[o.company]=remaining.getValue(o.company)-sold}}
        return result
    }
}
