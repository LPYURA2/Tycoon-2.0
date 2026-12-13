package org.tycoon2.nativegame

/** Simplified game estimates, not validated vehicle dynamics. */
data class RunningGear(val tyre:Int=0,val suspension:Int=0,val gearing:Int=1,val rimSize:Int=0,val rimStyle:Int=0,val finish:BodyFinish=BodyFinish()) {
    init { require(tyre in 0..2 && suspension in 0..2 && gearing in 0..2 && rimSize in 0..2 && rimStyle in 0..2) }
    val advancedWheels get()=rimSize!=0||rimStyle!=0
    val extraCost get()=tyre*90+suspension*80+gearing*25+rimSize*100+rimStyle*50+finish.extraCost
    fun encode()=(listOf(tyre,suspension,gearing)+(if(advancedWheels||!finish.isStandard)listOf(rimSize,rimStyle)else emptyList())+(if(!finish.isStandard)finish.values else emptyList())).joinToString(",")
    companion object { fun decode(s:String):RunningGear {val a=s.split(',').map{it.toInt()};require(a.size in listOf(3,5,12));return RunningGear(a[0],a[1],a[2],a.getOrElse(3){0},a.getOrElse(4){0},if(a.size==12)BodyFinish.decode(a.drop(5))else BodyFinish())} }
}
data class VehicleEstimate(val mass:Int,val power:Int,val grip:Int,val ride:Int,val braking:Int,val consumption:Int,val performance:Int,val practical:Int) {
    fun segment(price:Int,reference:Int):String=when {
        performance>=72 && grip>=75 -> "Спортивный"
        ride>=78 && performance>=60 && braking>=65 && price.toLong()*100>=reference.toLong()*120 -> "Премиальный"
        price<=reference && practical>=55 -> "Доступный"
        else -> "Семейный"
    }
    fun scores(price:Int,reference:Int):Pair<Int,Int>{
        require(price>0 && reference>0)
        val affordable=(100L*reference/price).coerceIn(0,100).toInt()
        val value=(affordable*4+practical*3+ride*2+braking)/10
        val enthusiast=when(segment(price,reference)){
            "Спортивный" -> (performance*4+grip*3+braking*3)/10
            "Премиальный" -> (ride*5+performance*2+braking*3)/10
            else -> (practical*4+ride*3+braking*3)/10
        }
        return value to enthusiast
    }
}
object VehicleEngineering {
    fun estimate(models:List<Int>,shape:BodyShape?,gear:RunningGear,extended:Boolean=false,custom:EngineDesign?=null,customTransmission:TransmissionDesign?=null,customPlatform:PlatformDesign?=null):VehicleEstimate {
        require(models.size==4 && models[0] in 0..(if(extended)7 else 1) && (if(extended)models[1] in 0..2 && models[2] in 0..5 && models[3] in 0..4 && HistoricalCatalog.compatible(models) else models.drop(1).all{it in 0..1}))
        require(gear.finish.isStandard||extended&&shape==null){"Оформление собственного кузова задаётся в его проекте"}
        val engine=if(extended)HistoricalCatalog.get("Двигатель",models[2]) else null
        val transmission=if(extended)HistoricalCatalog.get("Трансмиссия",models[3]) else null
        val width=shape?.width?:if(models[0]>=2)VehicleVisual.stock(models[0],models[1]).width else if(models[1]==0)1690 else 1800
        require(gear.tyre<2 || width>=1750 || (shape?.wings?:0)>=2){"Широкие шины не помещаются в арках"}
        val mass=700+(shape?.mass?:when(models[0]){0->280;1->250;else->VehicleVisual.stock(models[0],models[1]).mass})+models[1]*80+(custom?.massDelta?:engine?.massDelta?:models[2]*45)+(customTransmission?.massDelta?:transmission?.massDelta?:0)+gear.tyre*12+gear.suspension*8+gear.rimSize*5+gear.finish.massDelta+(customPlatform?.massDelta?:0)
        val power=custom?.power?:engine?.power?:if(models[2]==0)78 else 145
        val grip=(58+gear.tyre*12+gear.suspension*6+gear.rimSize*2-mass/150+(customPlatform?.gripDelta?:0)).coerceIn(0,100)
        val ride=(82-gear.tyre*7-gear.suspension*9+models[1]*8-gear.rimSize*3+((shape?.cabin?:0)+gear.finish.cabin)*5+(customPlatform?.rideDelta?:0)).coerceIn(0,100)
        val braking=(grip+12-mass/120).coerceIn(0,100)
        val consumption=55+mass/100+(custom?.consumptionDelta?:engine?.consumptionDelta?:models[2]*15)+(customTransmission?.consumptionDelta?:transmission?.consumptionDelta?:0)+gear.tyre*5+(2-gear.gearing)*4+((shape?.dragIndex?:44)+gear.finish.dragDelta).coerceIn(25,65)/4
        val performance=(power*650/mass+grip/4+(2-gear.gearing)*5+(customTransmission?.performanceDelta?:transmission?.performanceDelta?:0)).coerceIn(0,100)
        val practical=(100-consumption/3+(shape?.doors?:4)*2).coerceIn(0,100)
        return VehicleEstimate(mass,power,grip,ride,braking,consumption,performance,practical)
    }
}
