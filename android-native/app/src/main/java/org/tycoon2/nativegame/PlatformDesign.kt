package org.tycoon2.nativegame

/** Simplified platform engineering: geometry, weight, rigidity and isolation affect the assembled car. */
data class PlatformDesign(val wheelbase:Int,val reinforcement:Int=1,val isolation:Int=1,val lightweight:Boolean=false){
    init { require(wheelbase in 2350..3100&&reinforcement in 0..2&&isolation in 0..2) }
    fun fitsFamily(model:Int)=when(model){0->wheelbase in 2350..2600&&!lightweight;1->wheelbase in 2500..2800;2->wheelbase in 2650..3100&&reinforcement>=1;else->false}
    fun fitsBody(shape:BodyShape)=kotlin.math.abs(shape.wheelbase-wheelbase)<=120
    val massDelta get()=(reinforcement-1)*35+(isolation-1)*15-if(lightweight)45 else 0
    val gripDelta get()=(reinforcement-1)*4
    val rideDelta get()=(isolation-1)*7-(reinforcement-1)*2
    val unitCost get()=550+(wheelbase-2350)/3+reinforcement*110+isolation*80+if(lightweight)450 else 0
    val investment get()=22000L+unitCost*8L
    val months get()=4
    fun encode()=listOf(wheelbase,reinforcement,isolation,if(lightweight)1 else 0).joinToString(",")
    companion object{
        fun decode(s:String):PlatformDesign{val a=s.split(',').map{it.toInt()};require(a.size==4&&a[3] in 0..1);return PlatformDesign(a[0],a[1],a[2],a[3]==1)}
    }
}
