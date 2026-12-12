package org.tycoon2.nativegame

import kotlin.math.*

/** Parametric inline geometry; crank motion only, not a combustion simulation. */
data class CylinderVisual(val center:Double,val piston:Double,val crankX:Double,val crankY:Double,val valves:Int)
class EngineVisual(val design:EngineDesign) {
    val pitch=design.bore+12.0
    val blockLength=pitch*design.layout.cylinders+12
    val blockWidth=design.bore+34.0
    val blockHeight=design.stroke+64.0
    val radius=design.stroke/2.0
    val rod=radius*3.5
    val valveLabel="${design.valves*design.layout.cylinders}V"
    val fuelLabel=if(design.injection)"EFI — электронный впрыск" else "Карбюратор"
    fun cylinders(degrees:Double):List<CylinderVisual> {
        require(degrees.isFinite())
        val angle=(degrees%360)*PI/180
        return List(design.layout.cylinders){i->
            val phase=angle+when(design.layout){EngineLayout.I4->if(i==1||i==2)PI else 0.0;EngineLayout.I3->i*2*PI/3;EngineLayout.I6->minOf(i,5-i)*2*PI/3}
            val x=radius*sin(phase);val y=radius*cos(phase)
            CylinderVisual(6+pitch*(i+.5),y+sqrt(rod*rod-x*x)-(rod-radius),x,y,design.valves)
        }
    }
}
