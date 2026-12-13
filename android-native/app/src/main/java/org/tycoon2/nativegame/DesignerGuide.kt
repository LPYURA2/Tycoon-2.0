package org.tycoon2.nativegame

data class DesignerLicence(val body:Int,val owned:Boolean,val price:Long,val basicProduction:Boolean)
object DesignerGuide {
    fun licence(g:Game,body:Int):DesignerLicence{
        require(g.extendedCatalog&&body in g.availableModels("Кузов"))
        val owned=body in g.ownedBodies
        return DesignerLicence(body,owned,if(owned)0 else g.bodyRightCost(body),g.basicManufacturing&&body in g.starterBlueprints)
    }
    fun defaults(g:Game,body:Int):List<Int>{
        require(g.extendedCatalog&&body in g.availableModels("Кузов"))
        if(body in g.starterBlueprints)return g.blueprintModels(body)
        val roles=g.roles("Автомобиль")
        for(platform in g.availableModels(roles[1]))for(engine in g.availableModels(roles[2]))for(transmission in g.availableModels(roles[3])){
            val models=listOf(body,platform,engine,transmission)
            if(HistoricalCatalog.compatible(models))return models
        }
        error("Нет совместимой конструкции в каталоге")
    }
}
