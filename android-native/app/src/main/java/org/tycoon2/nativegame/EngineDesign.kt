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
    TURBO("Турбонаддув",12000,7,36),
    V6("V-образный шестицилиндровый двигатель (V6)",9000,6,0),
    BOXER4("Оппозитный четырёхцилиндровый двигатель (B4)",8000,5,0),
    SOHC("SOHC · один верхний распредвал",4500,4,0),
    DOHC("DOHC · два верхних распредвала",7000,5,0),
    VVT("VVT · изменение фаз газораспределения",10000,6,96),
    BOOST_CONTROL("Регулирование давления наддува",6500,4,36),
    V8("V8 · восемь цилиндров",11000,6,12), V10("V10 · десять цилиндров",15000,7,24), V12("V12 · двенадцать цилиндров",18000,8,24);
    val prerequisite get():EngineTechnique?=when(this){VVT->DOHC;BOOST_CONTROL->TURBO;else->null}
}
/** An immutable design of a compatible gasoline engine, in millimetres. */
enum class EngineLayout(val cylinders:Int,val banks:Int=1,val bankAngle:Int=0,val technique:EngineTechnique?=null) { I4(4), I3(3,technique=EngineTechnique.INLINE3), I6(6,technique=EngineTechnique.INLINE6), V6(6,2,60,EngineTechnique.V6), B4(4,2,180,EngineTechnique.BOXER4), V8(8,2,90,EngineTechnique.V8), V10(10,2,72,EngineTechnique.V10), V12(12,2,60,EngineTechnique.V12) }
enum class CamLayout(val title:String,val technique:EngineTechnique?) { BASE("Базовый ГРМ",null), SOHC("SOHC",EngineTechnique.SOHC), DOHC("DOHC",EngineTechnique.DOHC) }
data class DynoPoint(val rpm:Int,val torque:Double,val power:Double)
data class EngineDesign(val bore:Int=75,val stroke:Int=74,val compression:Int=90,val rpm:Int=5500,val valves:Int=2,val injection:Boolean=false,val layout:EngineLayout=EngineLayout.I4,val turbo:Boolean=false,val cam:CamLayout=CamLayout.BASE,val vvt:Boolean=false,val boostKpa:Int=60) {
    init { require(bore in 65..90 && stroke in 65..90 && compression in 85..115 && rpm in 4500..7500 && valves in listOf(2,4) && (!turbo || compression<=100) && boostKpa in 30..120 && (turbo || boostKpa==60) && (!vvt || cam==CamLayout.DOHC)) }
    val displacement get()=(PI*bore*bore*stroke*layout.cylinders/4000).roundToInt()
    private val camPower get()=when(cam){CamLayout.BASE->1.0;CamLayout.SOHC->1.025;CamLayout.DOHC->1.06}
    private val camCost get()=when(cam){CamLayout.BASE->0;CamLayout.SOHC->90;CamLayout.DOHC->210}
    val pistonSpeed get()=2.0*stroke*rpm/60000
    val power get()=(displacement/1000.0*59*(rpm/5500.0)*(1+(compression-90)/150.0)*(if(valves==4)1.12 else 1.0)*(if(injection)1.04 else 1.0)*(if(turbo)1.0+.38*boostKpa/60 else 1.0)*camPower*(if(vvt)1.06 else 1.0)).roundToInt()
    val torque get()=(displacement/1000.0*90*(1+(compression-90)/180.0)*(if(injection)1.05 else 1.0)*(if(turbo)1.0+.45*boostKpa/60 else 1.0)*(if(vvt)1.07 else 1.0)).roundToInt()
    val reliability get()=(95-((pistonSpeed-12).coerceAtLeast(0.0)*3).roundToInt()-(compression-95).coerceAtLeast(0)/2-(if(valves==4)3 else 0)-(if(turbo)boostKpa*9/60 else 0)-(if(vvt)2 else 0)).coerceIn(35,95)
    val massDelta get()=(displacement-1300)/20+(if(valves==4)5 else 0)+(layout.cylinders-4)*12+(if(turbo)18 else 0)+(layout.banks-1)*12+camCost/30
    val consumptionDelta get()=(displacement-1300)/50+(rpm-5500)/250-(if(injection)6 else 0)-(compression-90)/5+(if(turbo)boostKpa*8/60 else 0)-(if(vvt)4 else 0)
    val unitCost get()=750+displacement/10+(rpm-4500)/15+(compression-85)*3+(if(valves==4)180 else 0)+(if(injection)150 else 0)+(layout.cylinders-4)*90+(if(turbo)400+(boostKpa-60)*3 else 0)+camCost+(if(vvt)220 else 0)+(layout.banks-1)*200
    val investment get()=ComponentLine.INVESTMENT+(if(valves==4)3000L else 0L)+(if(injection)4000L else 0L)+(rpm-4500)/2+(if(layout!=EngineLayout.I4)5000L else 0L)+(if(turbo)7000L else 0L)+camCost*10L+(if(vvt)4000L else 0L)+(layout.banks-1)*3000L
    val months get()=4+(if(valves==4)1 else 0)+(if(injection)1 else 0)+(if(layout!=EngineLayout.I4)1 else 0)+(if(turbo)2 else 0)+(if(cam!=CamLayout.BASE)1 else 0)+(if(vvt)1 else 0)
    fun dyno():List<DynoPoint> {
        val peakRpm=(rpm*.6).toInt();val ratedTorque=power*7023.5/rpm;val peak=maxOf(torque.toDouble(),ratedTorque)
        return ((1000..rpm step 500).toList()+listOf(peakRpm,rpm)).distinct().sorted().map{r->
            val nm=if(r<=peakRpm)peak*(.55+.45*(r-1000)/(peakRpm-1000)) else peak+(ratedTorque-peak)*(r-peakRpm)/(rpm-peakRpm)
            DynoPoint(r,nm,nm*r/7023.5)
        }
    }
    fun encode()=listOf(bore,stroke,compression,rpm,valves,if(injection)1 else 0,layout.name,if(turbo)1 else 0,cam.name,if(vvt)1 else 0,boostKpa).joinToString(",")
    companion object { fun decode(s:String):EngineDesign {val a=s.split(',');require(a.size in listOf(6,8,11)&&a[5] in listOf("0","1")&&(a.size==6||a[7] in listOf("0","1"))&&(a.size<11||a[9] in listOf("0","1")));return EngineDesign(a[0].toInt(),a[1].toInt(),a[2].toInt(),a[3].toInt(),a[4].toInt(),a[5]=="1",if(a.size==6)EngineLayout.I4 else EngineLayout.valueOf(a[6]),a.size>=8&&a[7]=="1",if(a.size==11)CamLayout.valueOf(a[8]) else CamLayout.BASE,a.size==11&&a[9]=="1",if(a.size==11)a[10].toInt() else 60)} }
}
