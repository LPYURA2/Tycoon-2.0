package org.tycoon2.nativegame

/** A named original component compatible with one existing interface family. */
data class ComponentLine(val name:String,val role:String,val model:Int,val due:Int,val unitCost:Int,val price:Int,val plan:Int,val sold:Long=0,val engine:EngineDesign?=null,val transmission:TransmissionDesign?=null,val platform:PlatformDesign?=null) {
    val id get()="own:$name"
    companion object {const val INVESTMENT=30000L;const val OVERHEAD=400L;const val CAPACITY=20}
}
