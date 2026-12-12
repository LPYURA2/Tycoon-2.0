package org.tycoon2.nativegame

import kotlin.math.*

/** Parametric inline geometry; crank motion only, not a combustion simulation. */
data class CylinderVisual(val center:Double,val piston:Double,val crankX:Double,val crankY:Double,val valves:Int,val bank:Int=0)
class EngineVisual(val design:EngineDesign) {
    val pitch=design.bore+12.0
    val blockLength=pitch*(design.layout.cylinders/design.layout.banks)+12
    val blockWidth=design.bore+34.0+(design.layout.banks-1)*(design.bore+20.0)
    val blockHeight=design.stroke+64.0
    val radius=design.stroke/2.0
    val rod=radius*3.5
    val valveLabel=if(design.rotary)"2 ротора" else "${design.valves*design.layout.cylinders}V"
    val fuelLabel=if(design.diesel){if(design.injection)"Common Rail" else "ТНВД · механический впрыск"}else if(design.injection)"EFI — электронный впрыск" else "Карбюратор"
    fun rotorPoints(degrees:Double,rotor:Int):List<Pair<Double,Double>> {
        require(design.rotary && rotor in 0..1 && degrees.isFinite());val a=(degrees%1080)*PI/180+rotor*PI;val e=design.bore/5.0
        return List(3){i->val t=a/3+i*2*PI/3; (e*cos(a)+design.bore*cos(t)) to (e*sin(a)+design.bore*sin(t))}
    }
    fun cylinders(degrees:Double):List<CylinderVisual> {
        require(degrees.isFinite());if(design.rotary)return emptyList()
        val angle=(degrees%360)*PI/180
        return List(design.layout.cylinders){i->
            val perBank=design.layout.cylinders/design.layout.banks;val bank=i/perBank;val index=i%perBank
            val phase=angle+when(design.layout){EngineLayout.I4->if(i==1||i==2)PI else 0.0;EngineLayout.I3->i*2*PI/3;EngineLayout.I6->minOf(i,5-i)*2*PI/3;EngineLayout.V6->index*2*PI/3+bank*PI/3;EngineLayout.B4->index*PI;EngineLayout.V8->index*PI/2+bank*PI/2;EngineLayout.V10->index*2*PI/5+bank*PI/5;EngineLayout.V12->minOf(index,5-index)*2*PI/3+bank*PI/3;EngineLayout.R2->error("Rotor is not a piston")}
            val x=radius*sin(phase);val y=radius*cos(phase)
            CylinderVisual(6+pitch*(index+.5),y+sqrt(rod*rod-x*x)-(rod-radius),x,y,design.valves,bank)
        }
    }
}
