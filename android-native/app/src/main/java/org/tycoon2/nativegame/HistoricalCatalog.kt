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
        HistoricalFamily("2.0 л · турбодизель · 110 л.с.",60,2300,76,80,110,-12),
        HistoricalFamily("4.0 л · бензин · V8 · 240 л.с.",12,4200,85,155,240,45),
        HistoricalFamily("5.0 л · бензин · Turbo · 400 л.с.",36,6500,88,210,400,65))
    private val transmissions=listOf(
        HistoricalFamily("4-ступ. МКПП",0,500,65),
        HistoricalFamily("5-ступ. МКПП",24,800,85,10,0,-4,3),
        HistoricalFamily("4-ступ. АКПП",48,1250,80,30,0,8,-3),
        HistoricalFamily("6-ступ. МКПП",120,1500,90,15,0,-7,5),
        HistoricalFamily("Усиленная 4-ступ. МКПП",12,1800,82,45,0,8,2))
    private val platforms=listOf(HistoricalFamily("Standard",0,600,65),HistoricalFamily("Pro",12,900,85),HistoricalFamily("Усиленная продольная платформа",12,1600,85))
    private val bodies=listOf(HistoricalFamily("Седан",0,1600,65),HistoricalFamily("Хэтчбек",0,1300,65),HistoricalFamily("Универсал",6,1850,70),HistoricalFamily("Купе",12,1950,72),HistoricalFamily("Кабриолет",18,2300,73),HistoricalFamily("Внедорожник",24,2500,75),HistoricalFamily("Пикап",30,2400,72),HistoricalFamily("Минивэн",36,2600,75))
    fun compatible(m:List<Int>):Boolean = m.size==4 && (when(m[0]){0->true;1->m[1]!=2;2,5,6,7->m[1] in 1..2;3,4->m[1] in 0..2;else->false}) && (if(m[2]>=4)m[1]==2 && m[3]==4 else m[3]!=4 || m[1]==2)
    fun families(role:String):List<HistoricalFamily> = when(role) {
        "Двигатель" -> engines.toList()
        "Трансмиссия" -> transmissions.toList()
        "Платформа" -> platforms.toList()
        "Кузов" -> bodies.toList()
        else -> emptyList()
    }
    fun get(role:String,id:Int):HistoricalFamily? = families(role).getOrNull(id)
}
