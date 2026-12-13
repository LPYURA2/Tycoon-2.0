package org.tycoon2.nativegame

/** UI draft, not a released product or an economic transaction. */
data class VehicleDraft(val name:String,val models:List<Int>,val body:String?,val components:Map<String,String>,val gear:RunningGear,val price:String,val plan:String,val batch:String,val limited:Boolean,val advanced:Boolean,val tab:Int,val predecessor:String?){
    init { require(models.size==4&&tab in 0..5) }
}
data class DesignProgress(val research:FamilyResearch,val ready:List<String>,val pending:List<Pair<String,Int>>,val canDesign:Boolean)
object DesignerProgress{
    fun read(g:Game,role:String,model:Int):DesignProgress{
        val research=EngineeringRoadmap.research(g,role,model)
        val lines=g.componentLines.filter{it.role==role&&it.model==model}
        val bodies=if(role=="Кузов")g.bodyProjects.filter{it.shape.base==model}.map{it.name to it.due}else emptyList()
        val all=lines.map{it.name to it.due}+bodies
        val allowed=research.status==StudyStatus.MASTERED&&(role!="Кузов"||model in g.ownedBodies)
        return DesignProgress(research,all.filter{it.second<=g.month}.map{it.first},all.filter{it.second>g.month},allowed)
    }
}
