package org.tycoon2.nativegame

import kotlin.math.roundToInt

/** Coordinates in the approved 1440 × 810 design; uniform fitting preserves artwork aspect. */
data class DesignBounds(val left:Int,val top:Int,val right:Int,val bottom:Int)
class DesignViewport(val width:Int,val height:Int) {
    init { require(width>=0 && height>=0) }
    val scale=minOf(width/1440f,height/810f)
    val left=(width-1440*scale)/2f
    val top=(height-810*scale)/2f
    fun bounds(x:Int,y:Int,w:Int,h:Int):DesignBounds {
        require(x>=0 && y>=0 && w>=0 && h>=0 && x+w<=1440 && y+h<=810)
        return DesignBounds((left+x*scale).roundToInt(),(top+y*scale).roundToInt(),(left+(x+w)*scale).roundToInt(),(top+(y+h)*scale).roundToInt())
    }
}
