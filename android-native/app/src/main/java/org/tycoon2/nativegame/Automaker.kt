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
