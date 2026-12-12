package org.tycoon2.nativegame

import kotlin.math.PI
import kotlin.math.roundToInt

/** Separate mastery of existing engineering techniques; not invention dates. */
enum class EngineTechnique(val title:String,val cost:Long,val months:Int,val earliest:Int) {
    MULTIVALVE("ГРМ · 4 клапана на цилиндр",4500,4,0),
    PRECISION("Высокооборотная ЦПГ",6500,5,0),
    INJECTION("Электронный впрыск топлива (EFI)",8000,6,24),
    INLINE3("Рядный трёхцилиндровый двигатель (I3)",5000,4,0),
    INLINE6("Рядный шестицилиндровый двигатель (I6)",9000,6,0),
    TURBO("Турбонаддув",12000,7,36)
}
/** An immutable design of a compatible inline gasoline engine, in millimetres. */
enum class EngineLayout(val cylinders:Int) { I4(4), I3(3), I6(6) }
data class DynoPoint(val rpm:Int,val torque:Double,val power:Double)
data class EngineDesign(val bore:Int=75,val stroke:Int=74,val compression:Int=90,val rpm:Int=5500,val valves:Int=2,val injection:Boolean=false,val layout:EngineLayout=EngineLayout.I4,val turbo:Boolean=false) {
    init { require(bore in 65..90 && stroke in 65..90 && compression in 85..115 && rpm in 4500..7500 && valves in listOf(2,4) && (!turbo || compression<=100)) }
    val displacement get()=(PI*bore*bore*stroke*layout.cylinders/4000).roundToInt()
    val pistonSpeed get()=2.0*stroke*rpm/60000
    val power get()=(displacement/1000.0*59*(rpm/5500.0)*(1+(compression-90)/150.0)*(if(valves==4)1.12 else 1.0)*(if(injection)1.04 else 1.0)*(if(turbo)1.38 else 1.0)).roundToInt()
    val torque get()=(displacement/1000.0*90*(1+(compression-90)/180.0)*(if(injection)1.05 else 1.0)*(if(turbo)1.45 else 1.0)).roundToInt()
    val reliability get()=(95-((pistonSpeed-12).coerceAtLeast(0.0)*3).roundToInt()-(compression-95).coerceAtLeast(0)/2-(if(valves==4)3 else 0)-(if(turbo)9 else 0)).coerceIn(35,95)
    val massDelta get()=(displacement-1300)/20+(if(valves==4)5 else 0)+(layout.cylinders-4)*12+(if(turbo)18 else 0)
    val consumptionDelta get()=(displacement-1300)/50+(rpm-5500)/250-(if(injection)6 else 0)-(compression-90)/5+(if(turbo)8 else 0)
    val unitCost get()=750+displacement/10+(rpm-4500)/15+(compression-85)*3+(if(valves==4)180 else 0)+(if(injection)150 else 0)+(layout.cylinders-4)*90+(if(turbo)400 else 0)
    val investment get()=ComponentLine.INVESTMENT+(if(valves==4)3000L else 0L)+(if(injection)4000L else 0L)+(rpm-4500)/2+(if(layout!=EngineLayout.I4)5000L else 0L)+(if(turbo)7000L else 0L)
    val months get()=4+(if(valves==4)1 else 0)+(if(injection)1 else 0)+(if(layout!=EngineLayout.I4)1 else 0)+(if(turbo)2 else 0)
    fun dyno():List<DynoPoint> {
        val peakRpm=(rpm*.6).toInt();val ratedTorque=power*7023.5/rpm;val peak=maxOf(torque.toDouble(),ratedTorque)
        return ((1000..rpm step 500).toList()+listOf(peakRpm,rpm)).distinct().sorted().map{r->
            val nm=if(r<=peakRpm)peak*(.55+.45*(r-1000)/(peakRpm-1000)) else peak+(ratedTorque-peak)*(r-peakRpm)/(rpm-peakRpm)
            DynoPoint(r,nm,nm*r/7023.5)
        }
    }
    fun encode()=listOf(bore,stroke,compression,rpm,valves,if(injection)1 else 0,layout.name,if(turbo)1 else 0).joinToString(",")
    companion object { fun decode(s:String):EngineDesign {val a=s.split(',');require(a.size in listOf(6,8)&&a[5] in listOf("0","1")&&(a.size==6||a[7] in listOf("0","1")));return EngineDesign(a[0].toInt(),a[1].toInt(),a[2].toInt(),a[3].toInt(),a[4].toInt(),a[5]=="1",if(a.size==6)EngineLayout.I4 else EngineLayout.valueOf(a[6]),a.size==8&&a[7]=="1")} }
}
