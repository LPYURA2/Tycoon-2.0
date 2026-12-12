package org.tycoon2.nativegame

import kotlin.math.pow

enum class TransmissionType(val title:String,val technique:EngineTechnique?) {
    MANUAL("МКПП",null), AUTOMATIC("АКПП",EngineTechnique.AUTO_GEAR), CVT("CVT",EngineTechnique.CVT_GEAR), DCT("DCT",EngineTechnique.DCT_GEAR)
}
/** Immutable original transmission. Ratios in hundredths, torque in Nm. */
data class TransmissionDesign(val type:TransmissionType=TransmissionType.MANUAL,val gears:Int=4,val first:Int=350,val last:Int=100,val finalDrive:Int=390,val torqueLimit:Int=220){
    init { require(gears in 4..6 && first in 250..500 && last in 65..130 && finalDrive in 250..500 && torqueLimit in 120..1000 && (type!=TransmissionType.CVT||gears==4)) }
    fun fits(model:Int)=when(model){0->type==TransmissionType.MANUAL&&gears==4&&torqueLimit<=300;1->type==TransmissionType.MANUAL&&gears==5&&torqueLimit<=350;2->type!=TransmissionType.MANUAL&&torqueLimit<=450&&(type!=TransmissionType.AUTOMATIC||gears==4);3->type==TransmissionType.MANUAL&&gears==6&&torqueLimit<=450;4->type==TransmissionType.MANUAL&&torqueLimit>=350;else->false}
    val ratios get()=if(type==TransmissionType.CVT)listOf(first/100.0,last/100.0) else List(gears){i->first*(last.toDouble()/first).pow(i.toDouble()/(gears-1))/100}
    val massDelta get()=(torqueLimit-120)/12+(gears-4)*5+when(type){TransmissionType.MANUAL->0;TransmissionType.AUTOMATIC->30;TransmissionType.CVT->18;TransmissionType.DCT->25}
    val consumptionDelta get()=(last*finalDrive-39000)/4000+when(type){TransmissionType.MANUAL->0;TransmissionType.AUTOMATIC->7;TransmissionType.CVT->-6;TransmissionType.DCT->-3}
    val performanceDelta get()=(first*finalDrive-136500)/12000+when(type){TransmissionType.MANUAL->0;TransmissionType.AUTOMATIC->-3;TransmissionType.CVT->-1;TransmissionType.DCT->5}
    val reliability get()=(94-(gears-4)*2-(torqueLimit-120)/120-when(type){TransmissionType.MANUAL->0;TransmissionType.AUTOMATIC->4;TransmissionType.CVT->6;TransmissionType.DCT->8}).coerceIn(35,95)
    val unitCost get()=260+torqueLimit*2+gears*65+when(type){TransmissionType.MANUAL->0;TransmissionType.AUTOMATIC->450;TransmissionType.CVT->380;TransmissionType.DCT->650}
    val investment get()=ComponentLine.INVESTMENT+(unitCost-500).coerceAtLeast(0)*10L
    val months get()=if(type==TransmissionType.MANUAL)4 else 6
    fun encode()=listOf(type.name,gears,first,last,finalDrive,torqueLimit).joinToString(",")
    companion object {fun decode(s:String):TransmissionDesign{val a=s.split(',');require(a.size==6);return TransmissionDesign(TransmissionType.valueOf(a[0]),a[1].toInt(),a[2].toInt(),a[3].toInt(),a[4].toInt(),a[5].toInt())}}
}
/** Live vehicle view geometry; separate from physical estimates. */
data class VehicleVisual(val shape:BodyShape,val gear:RunningGear){
    val wheelRadius get()=300+gear.tyre*12+gear.rimSize*12
    val rimRadius get()=wheelRadius*(.50f+gear.rimSize*.10f)
    val spokes get()=listOf(4,5,8)[gear.rimStyle]
    val tyreWidth get()=155+gear.tyre*35
    val clearance get()=listOf(180,155,125)[gear.suspension]
    val axleFront get()=(shape.length-shape.wheelbase)/2f
    val axleRear get()=axleFront+shape.wheelbase
    companion object {fun stock(model:Int,platform:Int):BodyShape=when(model){
        0->BodyShape(0,4400,if(platform==0)1690 else 1800,1400,if(platform==2)2700 else 2550,0,4,0)
        1->BodyShape(1,3900,1690,1450,2500,0,4,0)
        2->BodyShape(2,4500,1800,1500,2700,0,4,0)
        3->BodyShape(3,4200,if(platform==0)1720 else 1800,1280,if(platform==2)2700 else 2520,0,2,1)
        4->BodyShape(4,4200,if(platform==0)1720 else 1800,1270,if(platform==2)2700 else 2520,0,2,0)
        5->BodyShape(5,4600,1850,1800,2750,1,4,0)
        6->BodyShape(6,4800,1850,1720,2800,1,2,0)
        7->BodyShape(7,4600,1850,1840,2750,0,4,0)
        else->error("Unknown body")
    }}
}
