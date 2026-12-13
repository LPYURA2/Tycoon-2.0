package org.tycoon2.nativegame

/** Actual cash movements within one economic tick; not accrual profit or between-tick investments. */
data class OperatingMonth(val month:Int,val opening:Long,val received:Long,val spent:Long,val closing:Long,val planned:Long,val made:Int,val sold:Long,val stock:Long,val assemblyCapacity:Int,val dealerCapacity:Int){
    init{require(month>0&&opening>=0&&received>=0&&spent>=0&&closing>=0&&Math.subtractExact(Math.addExact(opening,received),spent)==closing&&planned>=0&&made>=0&&made.toLong()<=planned&&sold>=0&&stock>=0&&assemblyCapacity>=made&&dealerCapacity>=0)}
    val net get()=closing-opening
    fun encode()=listOf(month,opening,received,spent,closing,planned,made,sold,stock,assemblyCapacity,dealerCapacity).joinToString(",")
    companion object{fun decode(s:String):OperatingMonth{val v=s.split(',');require(v.size==11);return OperatingMonth(v[0].toInt(),v[1].toLong(),v[2].toLong(),v[3].toLong(),v[4].toLong(),v[5].toLong(),v[6].toInt(),v[7].toLong(),v[8].toLong(),v[9].toInt(),v[10].toInt())}}
}
