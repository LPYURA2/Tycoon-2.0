package org.tycoon2.nativegame

/** Optional starting points for an actual EngineDesign; no new technology or free investment. */
data class EnginePreset(val title:String,val design:EngineDesign)
object EnginePresets {
    fun choices(g:Game,model:Int):List<EnginePreset>{
        require(model in g.engineDesignModels)
        if(!g.canDevelop("Двигатель",model))return emptyList()
        val titles=listOf("Экономичный","Сбалансированный","Мощный")
        val dimensions=when(model){
            0->listOf(70 to 72,75 to 74,79 to 80)
            1->listOf(81 to 80,86 to 86,90 to 90)
            2->listOf(76 to 78,83 to 83,90 to 90)
            3->listOf(82 to 80,85 to 85,90 to 90)
            else->listOf(82 to 82,85 to 85,90 to 90)
        }
        val layouts=if(model>=4)listOf(EngineLayout.V8,EngineLayout.I6,EngineLayout.V6,EngineLayout.V10,EngineLayout.V12) else listOf(EngineLayout.I4)
        return dimensions.mapIndexedNotNull{i,(bore,stroke)->
            val design=layouts.firstNotNullOfOrNull{layout->
                runCatching{
                    val diesel=model==3
                    EngineDesign(bore=bore,stroke=stroke,compression=if(diesel)180 else listOf(85,90,95)[i],
                        rpm=if(diesel)listOf(3500,4000,4500)[i] else listOf(4800,5500,6000)[i],
                        layout=layout,turbo=model in listOf(2,3,5),fuel=if(diesel)EngineFuel.DIESEL else EngineFuel.GASOLINE)
                        .also{g.validateEngine(model,it)}
                }.getOrNull()
            }
            design?.let{EnginePreset(titles[i],it)}
        }
    }
}
