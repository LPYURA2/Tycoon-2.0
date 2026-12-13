package org.tycoon2.nativegame

/** Initial editable geometry only; never selects an economic or performance class. */
object EngineStartingPoint {
    fun design(g:Game,model:Int):EngineDesign? {
        require(model in g.engineDesignModels)
        if(!g.canDevelop("Двигатель",model))return null
        val dimensions=when(model){0->75 to 74;1->86 to 86;2->83 to 83;3->85 to 85;else->85 to 85}
        val layouts=if(model>=4)listOf(EngineLayout.V8,EngineLayout.I6,EngineLayout.V6,EngineLayout.V10,EngineLayout.V12) else listOf(EngineLayout.I4)
        return layouts.firstNotNullOfOrNull{layout->
            runCatching{
                val diesel=model==3
                EngineDesign(bore=dimensions.first,stroke=dimensions.second,compression=if(diesel)180 else 90,rpm=if(diesel)4000 else 5500,
                    layout=layout,turbo=model in listOf(2,3,5),fuel=if(diesel)EngineFuel.DIESEL else EngineFuel.GASOLINE).also{g.validateEngine(model,it)}
            }.getOrNull()
        }
    }
}
