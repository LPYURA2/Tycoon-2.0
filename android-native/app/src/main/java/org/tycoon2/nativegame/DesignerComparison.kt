package org.tycoon2.nativegame

/** Read-only comparisons of complete cars with exactly one changed selection. */
data class ChoiceEffect(val cost:Int?,val estimate:VehicleEstimate?,val problem:String?,val licence:Long){
    val compatible get()=problem==null
}
object DesignerComparison{
    fun candidate(g:Game,d:VehicleDraft,role:String,model:Int,line:String?=null,shape:String?=null):VehicleDraft{
        val roles=g.roles("Автомобиль");val i=roles.indexOf(role)
        require(i>=0&&model in g.availableModels(role))
        require(shape==null||i==0&&line==null)
        val models=d.models.toMutableList().apply{set(i,model)}.toList()
        val selected=d.components.toMutableMap().apply{remove(role);if(line!=null)put(role,line)}.toMap()
        return d.copy(models=models,components=selected,body=if(i==0)shape else d.body)
    }
    fun effect(g:Game,d:VehicleDraft):ChoiceEffect{
        val licence=if(d.models[0] !in g.ownedBodies&&"Кузов" !in d.components)g.bodyRightCost(d.models[0])else 0L
        return try{
            val cost=g.designCost("Автомобиль",d.models,d.body,d.components,d.gear)
            ChoiceEffect(cost,g.estimateVehicle(d.models,d.body,d.gear,d.components),null,licence)
        }catch(e:IllegalArgumentException){
            ChoiceEffect(null,null,e.message?:"Несовместимая конструкция",licence)
        }catch(e:NoSuchElementException){
            ChoiceEffect(null,null,"Компонент не найден",licence)
        }
    }
}
