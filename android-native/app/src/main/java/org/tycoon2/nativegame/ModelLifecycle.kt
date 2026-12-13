package org.tycoon2.nativegame

/** Illustrative, gradual market standards. No model-age cutoff or mandatory replacement. */
data class MarketRequirement(val name:String,val actual:Int,val target:Int,val lowerBetter:Boolean=false){
    val gap get()=if(lowerBetter)(actual-target).coerceAtLeast(0) else (target-actual).coerceAtLeast(0)
}
data class ModelFit(val requirements:List<MarketRequirement>){
    val percent get()=(100-3*(requirements.maxOfOrNull{it.gap}?:0)-requirements.sumOf{it.gap}).coerceIn(10,100)
    fun quota(base:Int):Int {require(base>=0);return ((base.toLong()*percent+99)/100).toInt()}
}
object ModelLifecycle {
    fun fit(group:CustomerGroup,v:VehicleEstimate,quality:Int,month:Int):ModelFit {
        require(month>=0&&quality in 1..100)
        val progress=minOf(30,month/12)
        fun req(name:String,actual:Int,base:Int,raise:Int)=MarketRequirement(name,actual,base+progress*raise/30)
        val shared=req("Качество",quality,60,25)
        val extras=when(group){
            CustomerGroup.ECONOMY->listOf(MarketRequirement("Расход (0,1 л/100 км)",v.consumption,100-progress*24/30,true),req("Торможение",v.braking,45,18))
            CustomerGroup.FAMILY->listOf(req("Практичность",v.practical,65,15),req("Комфорт",v.ride,65,20),req("Торможение",v.braking,45,20))
            CustomerGroup.SPORT->listOf(req("Динамика",v.performance,45,30),req("Сцепление",v.grip,48,25),req("Торможение",v.braking,45,25))
            CustomerGroup.COMFORT->listOf(req("Комфорт",v.ride,65,25),req("Динамика",v.performance,45,20),req("Торможение",v.braking,45,20))
        }
        return ModelFit(listOf(shared)+extras)
    }
}

/** Current public offer characteristics; historical retail units are worldwide, not by audience. */
data class MarketComparisonRow(val company:String,val model:String,val price:Int,val appeal:Int,val fit:Int,val worldRetail:Int,val own:Boolean)
/** Share of completed retail transactions only, not the percentage of addressable demand. */
data class MarketShareRow(val company:String,val units:Int,val total:Int,val own:Boolean){
    val tenthsPercent:Int? get()=if(total==0)null else (units.toLong()*1000/total).toInt()
}
