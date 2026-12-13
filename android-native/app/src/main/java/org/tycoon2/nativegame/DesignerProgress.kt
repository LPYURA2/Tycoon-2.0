package org.tycoon2.nativegame

/** UI draft, not a released product or an economic transaction. */
data class VehicleDraft(val name:String,val models:List<Int>,val body:String?,val components:Map<String,String>,val gear:RunningGear,val price:String,val plan:String,val batch:String,val limited:Boolean,val advanced:Boolean,val tab:Int,val predecessor:String?){
    init { require(models.size==4&&tab in 0..5) }
    fun encode():String{
        val p=java.util.Properties()
        fun put(k:String,v:Any){p.setProperty(k,v.toString())}
        put("name",name);put("models",models.joinToString(","));put("body",body?:"");put("gear",gear.encode())
        put("price",price);put("plan",plan);put("batch",batch);put("limited",limited);put("advanced",advanced);put("tab",tab);put("predecessor",predecessor?:"")
        put("components",components.size);components.entries.forEachIndexed{i,e->put("c.$i.role",e.key);put("c.$i.name",e.value)}
        return java.io.StringWriter().also{p.store(it,null)}.toString()
    }
    companion object{
        fun decode(s:String):VehicleDraft{
            val p=java.util.Properties().apply{load(java.io.StringReader(s))}
            fun get(k:String)=requireNotNull(p.getProperty(k))
            val components=linkedMapOf<String,String>()
            repeat(get("components").toInt().also{require(it in 0..4)}){i->require(components.put(get("c.$i.role"),get("c.$i.name"))==null)}
            return VehicleDraft(get("name"),get("models").split(',').map{it.toInt()},get("body").ifEmpty{null},components,RunningGear.decode(get("gear")),get("price"),get("plan"),get("batch"),get("limited").toBooleanStrict(),get("advanced").toBooleanStrict(),get("tab").toInt(),get("predecessor").ifEmpty{null})
        }
    }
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
