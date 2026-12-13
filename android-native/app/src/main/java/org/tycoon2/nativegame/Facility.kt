package org.tycoon2.nativegame

/** Provisional local network expansion. Capacities are pooled by facility type. */
enum class FacilityKind(val title:String,val units:Int,val investment:Long,val months:Int,val overhead:Int) {
    ASSEMBLY("Сборочный завод",20,50000,4,1200), DEALER("Автосалон",20,20000,2,300)
}
data class Facility(val name:String,val kind:FacilityKind,val due:Int,val country:Country=Country.LOCAL,
                    val expansions:Int=0,val expansionDue:Int?=null,val staffTarget:Int?=null,
                    val trained:Boolean=false,val trainingDue:Int?=null,
                    val modernized:Boolean=false,val modernizationDue:Int?=null) {
    val trainingCost:Long get()=4000L
    val trainingMonths:Int get()=2
    val modernizationCost:Long get()=12000L
    val modernizationMonths:Int get()=3
    val assemblySaving:Int get()=if(modernized)100 else 0
    val expansionCost:Long get()=if(kind==FacilityKind.ASSEMBLY)20000L else 8000L
    val expansionMonths:Int get()=if(kind==FacilityKind.ASSEMBLY)2 else 1
    val expansionOverhead:Int get()=if(kind==FacilityKind.ASSEMBLY)500 else 120
    val units:Int get()=Math.addExact(kind.units,Math.multiplyExact(expansions,10))
    val overhead:Int get()=Math.addExact(kind.overhead,Math.multiplyExact(expansions,expansionOverhead))
    // Abstract staffing units; baseline payroll is part of the existing overhead, not a second charge.
    val wage:Int get()=if(kind==FacilityKind.ASSEMBLY)25 else 6
    val staff:Int get()=staffTarget?:units
    val staffedUnits:Int get()=minOf(units.toLong(),staff.toLong()*(if(trained)125 else 100)/100).toInt()
    val payroll:Long get()=staff.toLong()*wage
    val runningCost:Int get()=Math.toIntExact(overhead.toLong()-units.toLong()*wage+payroll)
    internal val reservedOverhead:Long get()=kind.overhead.toLong()+(expansions.toLong()+if(expansionDue==null)0 else 1)*expansionOverhead
}

/** Physical cargo, removed from origin until delivery. */
data class PlantShipment(val from:String,val to:String,val id:String,val quantity:Int,val due:Int)

/** Paid cargo bound for a dealer market, including cargo awaiting unloading. */
data class DealerShipment(val from:String,val country:Country,val model:String,val quantity:Int,val due:Int)
