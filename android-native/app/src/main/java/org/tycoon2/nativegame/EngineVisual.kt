package org.tycoon2.nativegame

import kotlin.math.*

/** Parametric I4 geometry; crank motion only, not a combustion simulation. */
data class CylinderVisual(val center:Double,val piston:Double,val crankX:Double,val crankY:Double,val valves:Int)
class EngineVisual(val design:EngineDesign) {
    val pitch=design.bore+12.0
    val blockLength=pitch*4+12
    val blockWidth=design.bore+34.0
    val blockHeight=design.stroke+64.0
    val radius=design.stroke/2.0
    val rod=radius*3.5
    val valveLabel=if(design.valves==4)"16V" else "8V"
    val fuelLabel=if(design.injection)"EFI — электронный впрыск" else "Карбюратор"
    fun cylinders(degrees:Double):List<CylinderVisual> {
        require(degrees.isFinite())
        val angle=(degrees%360)*PI/180
        return List(4){i->
            val phase=angle+if(i==1||i==2)PI else 0.0
            val x=radius*sin(phase);val y=radius*cos(phase)
            CylinderVisual(6+pitch*(i+.5),y+sqrt(rod*rod-x*x)-(rod-radius),x,y,design.valves)
        }
    }
}
