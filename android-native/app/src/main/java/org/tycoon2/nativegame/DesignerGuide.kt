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

/** Read-only preflight for the extended automobile designer. */
data class DesignIssue(val tab:Int,val message:String)
data class DesignReadiness(val issues:List<DesignIssue>,val unitCost:Int?,val licenceCost:Long,val projectCost:Long){
    val ready get()=issues.isEmpty()
}
object DesignerReadiness{
    fun assess(g:Game,d:VehicleDraft):DesignReadiness{
        require(g.extendedCatalog)
        val issues=mutableListOf<DesignIssue>()
        val roles=g.roles("Автомобиль")
        val m=d.models
        val valid=roles.indices.all{i->m[i] in g.availableModels(roles[i])}
        if(!valid)issues+=DesignIssue(0,"Выберите доступные семейства компонентов.")
        for((role,name) in d.components){
            val i=roles.indexOf(role)
            if(i<0||g.componentChoices(role).none{it.name==name&&it.model==m[i]})
                issues+=DesignIssue(i.coerceAtLeast(0),"Собственный компонент «$name» не соответствует выбранному семейству.")
        }
        if(d.body!=null&&g.bodyProjects.none{it.name==d.body&&it.due<=g.month&&it.shape.base==m[0]&&it.shape.fits(m[1])})
            issues+=DesignIssue(0,"Выбранный кузов не готов или несовместим с платформой.")
        if(valid&&!HistoricalCatalog.compatible(m)){
            val tab=if(m[2]>=4&&m[1]!=2)1 else if(m[2]>=4&&m[3]!=4)3 else 1
            issues+=DesignIssue(tab,"Проверьте сочетание кузова, платформы, двигателя и трансмиссии.")
        }
        val cost=if(issues.isEmpty())runCatching{g.designCost("Автомобиль",m,d.body,d.components,d.gear)}.getOrElse{
            val msg=it.message?:"Проверьте совместимость конструкции."
            issues+=DesignIssue(if(msg.contains("трансмисси",ignoreCase=true))3 else if(msg.contains("платформ",ignoreCase=true))1 else 0,msg)
            null
        }else null
        val licence=if(valid&&m[0] !in g.ownedBodies&&"Кузов" !in d.components)g.bodyRightCost(m[0])else 0L
        if(licence>0)issues+=DesignIssue(0,"Приобретите лицензию на выбранный кузов.")
        if(d.name.trim().isEmpty()||d.name.trim().length>40||g.projects.any{it.name==d.name.trim()})issues+=DesignIssue(5,"Введите уникальное название модели (до 40 символов).")
        if(d.price.toIntOrNull()?.let{it in 1..1000000}!=true)issues+=DesignIssue(5,"Введите допустимую цену продажи.")
        if(d.plan.toIntOrNull()?.let{it in 0..10000}!=true)issues+=DesignIssue(5,"Введите допустимый месячный план.")
        if(d.limited&&d.batch.toIntOrNull()?.let{it in 1..1000000}!=true)issues+=DesignIssue(5,"Укажите размер тиража.")
        val investment=g.prototypeCost.toLong()+licence
        if(g.cash<investment)issues+=DesignIssue(5,"Недостаточно денег на подготовку проекта и лицензию.")
        return DesignReadiness(issues.toList(),cost,licence,investment)
    }
}
