package org.tycoon2.nativegame

/** Fictional supplier rollout in the 1980 campaign, not invention dates.
 * Stable numeric IDs are part of the save and physical inventory format. */
data class HistoricalFamily(val name:String,val release:Int,val cost:Int,val quality:Int,
    val massDelta:Int=0,val power:Int=0,val consumptionDelta:Int=0,val performanceDelta:Int=0)
object HistoricalCatalog {
    private val engines=listOf(
        HistoricalFamily("1.3 л · бензин · I4 · 78 л.с.",0,1200,65,0,78,0),
        HistoricalFamily("2.0 л · бензин · I4 · 145 л.с.",18,1800,85,45,145,15),
        HistoricalFamily("1.8 л · бензин · турбо · 180 л.с.",36,2600,88,65,180,22),
        HistoricalFamily("2.0 л · турбодизель · 110 л.с.",60,2300,76,80,110,-12))
    private val transmissions=listOf(
        HistoricalFamily("4-ступ. МКПП",0,500,65),
        HistoricalFamily("5-ступ. МКПП",24,800,85,10,0,-4,3),
        HistoricalFamily("4-ступ. АКПП",48,1250,80,30,0,8,-3),
        HistoricalFamily("6-ступ. МКПП",120,1500,90,15,0,-7,5))
    fun families(role:String):List<HistoricalFamily> = when(role) {
        "Двигатель" -> engines.toList()
        "Трансмиссия" -> transmissions.toList()
        else -> emptyList()
    }
    fun get(role:String,id:Int):HistoricalFamily? = families(role).getOrNull(id)
}
