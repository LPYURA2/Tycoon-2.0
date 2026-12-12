package org.tycoon2.nativegame

/** Provisional affordability curve; not a calibrated national demand model. */
object DemandModel {
    fun quota(remaining:Int,quality:Int,weight:Int,reference:Int,price:Int,historical:Boolean):Int {
        require(remaining>=0 && quality in 1..100 && weight in 80..120 && reference>0 && price>0)
        var n=remaining.toLong()*quality*3*weight*reference/(22000L*price)
        if(historical){
            val willingness=reference.toLong()*(100+2*(quality-65).coerceAtLeast(0))/100
            if(price>willingness)repeat(3){n=n*willingness/price}
        }
        return minOf(remaining.toLong(),n).toInt()
    }
}
