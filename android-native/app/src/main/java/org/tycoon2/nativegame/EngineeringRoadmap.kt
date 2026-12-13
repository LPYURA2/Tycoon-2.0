package org.tycoon2.nativegame

enum class StudyStatus { MASTERED, IN_PROGRESS, AVAILABLE, NEED_BASE, NEED_RIGHT }
data class FamilyResearch(val role:String,val model:Int,val status:StudyStatus,val cost:Long,val months:Int,val due:Int?)
data class ModelAlternative(val role:String,val model:Int,val models:List<Int>,val costDelta:Int,val powerDelta:Int,val consumptionDelta:Int,val rideDelta:Int,val performanceDelta:Int,val research:FamilyResearch)
data class MarketDevelopmentOption(val alternative:ModelAlternative,val before:Int,val after:Int,val improvements:List<String>,val regressions:List<String>){
    val gain get()=after-before
}
object EngineeringRoadmap {
    /** Actual requirements comparison; no sales or profit prediction and no mutation. */
    fun forAudience(g:Game,name:String,group:CustomerGroup):List<MarketDevelopmentOption>{
        val base=g.modelFit(name,group)
        return alternatives(g,name).map{a->
            val next=g.alternativeFit(name,group,a.role,a.model)
            val pairs=base.requirements.zip(next.requirements)
            MarketDevelopmentOption(a,base.percent,next.percent,pairs.filter{(x,y)->y.gap<x.gap}.map{it.first.name},pairs.filter{(x,y)->y.gap>x.gap}.map{it.first.name})
        }.filter{it.gain>0||it.improvements.isNotEmpty()}
            .sortedWith(compareByDescending<MarketDevelopmentOption>{it.gain}.thenBy{it.alternative.costDelta}.thenBy{it.alternative.role}.thenBy{it.alternative.model})
    }
    fun research(g:Game,role:String,model:Int):FamilyResearch {
        require(g.extendedCatalog&&model in g.availableModels(role))
        val s=g.researchPath().single{it.role==role&&it.model==model}
        val status=when {
            s.mastered->StudyStatus.MASTERED
            s.due!=null->StudyStatus.IN_PROGRESS
            s.canStudy->StudyStatus.AVAILABLE
            role=="Кузов"->StudyStatus.NEED_RIGHT
            else->StudyStatus.NEED_BASE
        }
        return FamilyResearch(role,model,status,g.studyCost(role,model),g.studyMonths(model),s.due)
    }
    /** Compare one compatible supplier-family substitution, not a fictional future custom part. */
    fun alternatives(g:Game,name:String):List<ModelAlternative> {
        require(g.extendedCatalog)
        val p=g.projects.first{it.name==name}
        val gear=g.gearFor(name)?:RunningGear()
        val body=g.bodyFor(name)?.name
        val parts=g.componentSelection(name)
        val current=g.estimateVehicle(p.models,body,gear,parts)
        val cost=g.designCost(p.kind,p.models,body,parts,gear)
        return g.roles(p.kind).flatMapIndexed{i,role->
            if(role=="Кузов")emptyList() else g.availableModels(role).filter{it!=p.models[i]}.mapNotNull{model->
                val models=p.models.toMutableList().apply{set(i,model)}.toList()
                val selected=parts-role
                if(!HistoricalCatalog.compatible(models))null else runCatching{
                    val nextCost=g.designCost(p.kind,models,body,selected,gear)
                    val next=g.estimateVehicle(models,body,gear,selected)
                    ModelAlternative(role,model,models,nextCost-cost,next.power-current.power,next.consumption-current.consumption,next.ride-current.ride,next.performance-current.performance,research(g,role,model))
                }.getOrNull()
            }
        }
    }
}
