package org.tycoon2.nativegame

/** Immutable derivative of a licensed body. Dimensions in millimetres. */
data class BodyShape(val base:Int,val length:Int,val width:Int,val height:Int,val wheelbase:Int,val wings:Int,val doors:Int,val roof:Int,val paint:Int=0,val lights:Int=0,val spoiler:Int=0) {
    init {
        require(base in 0..7 && length in 3500..5100 && width in 1550..2000 && height in 1150..1950)
        require(wheelbase in 2250..3100 && length-wheelbase in 1100..2100)
        require(wings in 0..2 && doors in listOf(2,4) && roof in 0..2 && paint in 0..5 && lights in 0..2 && spoiler in 0..2)
    }
    val roofProfile get()=when(base){0->listOf(.23f,.39f,.70f,.84f);1->listOf(.23f,.39f,.84f,.94f);2->listOf(.23f,.37f,.87f,.95f);3->listOf(.28f,.42f,.61f,.88f);4->listOf(.27f,.40f,.61f,.84f);5->listOf(.20f,.34f,.83f,.95f);6->listOf(.20f,.35f,.57f,.65f);else->listOf(.13f,.26f,.88f,.96f)}
    val mass get()=220+(length-3500)/10+(width-1550)/10+(height-1250)/20+wings*8+doors*3+roof*5+spoiler*3
    val dragIndex get()=(44+(height-1400)/25+wings*2-roof*2+spoiler).coerceIn(25,65)
    val extraCost get()=200+(mass-220)*4+wings*80+roof*60+lights*45+spoiler*65
    val developmentCost get()=12000L+extraCost*10L
    val qualityDelta get()=(doors-2)*2+roof*2-wings
    fun fits(platform:Int)=when(platform){0->base in listOf(0,1,3,4) && wheelbase in 2350..2600 && width<=1750;1->wheelbase in 2500..2800 && width<=1900;2->base!=1 && wheelbase in 2650..3100 && width in 1750..2000;else->false}
    fun encode()=listOf(base,length,width,height,wheelbase,wings,doors,roof,paint,lights,spoiler).joinToString(",")
    companion object {
        fun decode(s:String):BodyShape {val a=s.split(',').map{it.toInt()};require(a.size in listOf(8,11));return BodyShape(a[0],a[1],a[2],a[3],a[4],a[5],a[6],a[7],a.getOrElse(8){0},a.getOrElse(9){0},a.getOrElse(10){0})}
    }
}
data class BodyProject(val name:String,val shape:BodyShape,val due:Int)
