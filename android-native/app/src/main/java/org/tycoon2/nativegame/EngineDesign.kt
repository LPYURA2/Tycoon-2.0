package org.tycoon2.nativegame

import kotlin.math.PI
import kotlin.math.roundToInt

/** Separate mastery of existing engineering techniques; not invention dates. */
enum class EngineTechnique(val title:String,val cost:Long,val months:Int,val earliest:Int) {
    MULTIVALVE("ГРМ · 4 клапана на цилиндр (16V)",4500,4,0),
    PRECISION("Высокооборотная ЦПГ",6500,5,0),
    INJECTION("Электронный впрыск топлива (EFI)",8000,6,24)
}
/** An immutable design of a compatible I4 gasoline engine, in millimetres. */
data class EngineDesign(val bore:Int=75,val stroke:Int=74,val compression:Int=90,val rpm:Int=5500,val valves:Int=2,val injection:Boolean=false) {
    init { require(bore in 65..90 && stroke in 65..90 && compression in 85..115 && rpm in 4500..7500 && valves in listOf(2,4)) }
    val displacement get()=(PI*bore*bore*stroke/1000).roundToInt()
    val pistonSpeed get()=2.0*stroke*rpm/60000
    val power get()=(displacement/1000.0*59*(rpm/5500.0)*(1+(compression-90)/150.0)*(if(valves==4)1.12 else 1.0)*(if(injection)1.04 else 1.0)).roundToInt()
    val torque get()=(displacement/1000.0*90*(1+(compression-90)/180.0)*(if(injection)1.05 else 1.0)).roundToInt()
    val reliability get()=(95-((pistonSpeed-12).coerceAtLeast(0.0)*3).roundToInt()-(compression-95).coerceAtLeast(0)/2-(if(valves==4)3 else 0)).coerceIn(35,95)
    val massDelta get()=(displacement-1300)/20+(if(valves==4)5 else 0)
    val consumptionDelta get()=(displacement-1300)/50+(rpm-5500)/250-(if(injection)6 else 0)-(compression-90)/5
    val unitCost get()=750+displacement/10+(rpm-4500)/15+(compression-85)*3+(if(valves==4)180 else 0)+(if(injection)150 else 0)
    val investment get()=ComponentLine.INVESTMENT+(if(valves==4)3000L else 0L)+(if(injection)4000L else 0L)+(rpm-4500)/2
    val months get()=4+(if(valves==4)1 else 0)+(if(injection)1 else 0)
    fun encode()=listOf(bore,stroke,compression,rpm,valves,if(injection)1 else 0).joinToString(",")
    companion object { fun decode(s:String):EngineDesign {val a=s.split(',').map{it.toInt()};require(a.size==6&&a[5] in 0..1);return EngineDesign(a[0],a[1],a[2],a[3],a[4],a[5]==1)} }
}
