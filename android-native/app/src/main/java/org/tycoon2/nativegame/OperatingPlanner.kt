package org.tycoon2.nativegame

/** Explicit scenario for NEW output only, not a forecast of the actual monthly cash ledger. */
data class SalesScenario(val sold:Int,val revenue:Long,val deliveryCost:Long,val cashAfterNewOutput:Long)
data class OperatingPreview(val planned:Int,val potentialOutput:Int,val stock:Long,val unitCost:Int,val price:Int,val localFreight:Int,val localSalesLimit:Int,val knownFacilityOverhead:Long){
    val productionCost get()=potentialOutput.toLong()*unitCost
    val cashRecoverySales:Long? get(){
        val perSale=price.toLong()-localFreight
        return if(productionCost==0L)0L else if(perSale<=0)null else (productionCost+perSale-1)/perSale
    }
    fun scenario(sold:Int):SalesScenario{
        require(sold in 0..localSalesLimit)
        val revenue=sold.toLong()*price
        val delivery=sold.toLong()*localFreight
        return SalesScenario(sold,revenue,delivery,revenue-delivery-productionCost)
    }
    val scenarios get()=listOf(0,localSalesLimit/2,localSalesLimit).distinct().map(::scenario)
}
object OperatingPlanner{
    fun preview(g:Game,name:String,price:Int,plan:Int,remaining:Int?,retailLimit:Int?,stockTarget:Int?):OperatingPreview{
        require(g.extendedCatalog&&g.projects.any{it.name==name&&it.stage==3})
        require(retailLimit==null||retailLimit in 0..10000)
        require(stockTarget==null||stockTarget in 0..1000000)
        val e=g.salesEstimate(name,price,plan,remaining)
        val stock=g.finishedStock(name)
        val room=stockTarget?.let{(it.toLong()-stock).coerceIn(0,Int.MAX_VALUE.toLong()).toInt()}?:Int.MAX_VALUE
        val output=minOf(e.monthly,room)
        val ready=g.facilityProjects.filter{it.due<=g.month}
        val localCapacity=10L+ready.filter{it.kind==FacilityKind.DEALER&&it.country==g.home}.sumOf{it.staffedUnits.toLong()}
        val localSales=minOf(output.toLong(),localCapacity,(retailLimit?:Int.MAX_VALUE).toLong()).toInt()
        return OperatingPreview(plan,output,stock,e.unitCost,price,100,localSales,800L+ready.sumOf{it.runningCost.toLong()})
    }
}
