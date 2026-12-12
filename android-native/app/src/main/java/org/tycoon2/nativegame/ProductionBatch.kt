package org.tycoon2.nativegame

/** A finite run is counted by actual output, not orders or sales. */
data class ProductionBatch(val quantity:Int,val produced:Int){
    init{require(quantity in 0..1000000 && produced in 0..quantity)}
    val remaining get()=quantity-produced
}
/** Planning estimate, not guaranteed profit or demand. Excludes fixed overhead and extra freight. */
data class SeriesEstimate(val monthly:Int,val unitCost:Int,val price:Int,val retailCost:Int,val minimumMonths:Int?){
    val productionCost get()=monthly.toLong()*unitCost
    val potentialRevenue get()=monthly.toLong()*price
    val contribution get()=monthly.toLong()*(price-unitCost-retailCost)
}
