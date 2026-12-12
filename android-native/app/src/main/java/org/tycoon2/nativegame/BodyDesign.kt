package org.tycoon2.nativegame

/** Immutable derivative of a licensed body. Dimensions in millimetres. */
data class BodyShape(val base:Int,val length:Int,val width:Int,val height:Int,val wheelbase:Int,val wings:Int,val doors:Int,val roof:Int) {
    init {
        require(base in 0..1 && length in 3500..4800 && width in 1550..1900 && height in 1250..1650)
        require(wheelbase in 2250..2800 && length-wheelbase in 1100..1900)
        require(wings in 0..2 && doors in listOf(2,4) && roof in 0..2)
    }
    val mass get()=220+(length-3500)/10+(width-1550)/10+(height-1250)/20+wings*8+doors*3+roof*5
    val dragIndex get()=(44+(height-1400)/25+wings*2-roof*2).coerceIn(25,65)
    val extraCost get()=200+(mass-220)*4+wings*80+roof*60
    val developmentCost get()=12000L+extraCost*10L
    val qualityDelta get()=(doors-2)*2+roof*2-wings
    fun fits(platform:Int)=when(platform){0->wheelbase in 2350..2600 && width<=1750;1->wheelbase in 2500..2800 && width<=1900;2->base==0 && wheelbase in 2650..2800 && width in 1750..1900;else->false}
    fun encode()=listOf(base,length,width,height,wheelbase,wings,doors,roof).joinToString(",")
    companion object {
        fun decode(s:String):BodyShape {val a=s.split(',').map{it.toInt()};require(a.size==8);return BodyShape(a[0],a[1],a[2],a[3],a[4],a[5],a[6],a[7])}
    }
}
data class BodyProject(val name:String,val shape:BodyShape,val due:Int)
