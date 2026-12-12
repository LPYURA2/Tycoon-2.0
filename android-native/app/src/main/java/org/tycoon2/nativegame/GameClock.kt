package org.tycoon2.nativegame

/** Fixed foreground calendar; no speed selection or offline catch-up. */
class GameClock {
    val monthMillis=30000L
    var elapsed=0L; private set
    private var last:Long?=null
    fun restore(value:Long){ require(value in 0 until monthMillis);elapsed=value;last=null }
    fun rebase(now:Long){last=now}
    fun sample(now:Long,running:Boolean):Boolean {
        val previous=last;last=now
        if(!running || previous==null)return false
        elapsed+=(now-previous).coerceIn(0,2000)
        if(elapsed>=monthMillis){elapsed-=monthMillis;return true}
        return false
    }
    fun day(month:Int,startYear:Int=2000):Int {
        val year=startYear+month/12
        val days=when(month%12){1->if(year%4==0 && (year%100!=0 || year%400==0))29 else 28;3,5,8,10->30;else->31}
        return 1+(elapsed*days/monthMillis).toInt()
    }
}
