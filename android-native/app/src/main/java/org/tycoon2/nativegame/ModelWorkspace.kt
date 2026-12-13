package org.tycoon2.nativegame

/** Read-only model workspace; all figures come from the campaign's existing ledgers. */
data class ModelWarehouse(val name:String,val quantity:Int)
data class ModelMarket(val country:Country,val stock:Int,val incoming:Long,val capacity:Int)
data class ModelWorkspace(val model:Product,val predecessor:String?,val successors:List<String>,val warehouses:List<ModelWarehouse>,val markets:List<ModelMarket>,val plantCargo:Long,val dealerCargo:Long,val nextPlan:Int,val made:Int?,val retail:Int,val batch:ProductionBatch?,val target:Int?,val assigned:String?){
    val stock:Long get()=warehouses.sumOf{it.quantity.toLong()}+markets.sumOf{it.stock.toLong()}+plantCargo+dealerCargo
}
object ModelWorkspaceReader{
    fun read(g:Game,name:String):ModelWorkspace{
        require(g.extendedCatalog&&g.historical)
        val p=g.projects.first{it.name==name}
        val id="model:$name"
        val markets=(listOf(g.home)+g.marketCountries()).distinct().filter{it==g.home||g.marketCapacity(it)>0||g.marketStock(name,it)>0||g.dealerInTransit.any{s->s.model==name&&s.country==it}}.map{c->
            ModelMarket(c,g.marketStock(name,c),g.dealerInTransit.filter{it.model==name&&it.country==c}.sumOf{it.quantity.toLong()},g.marketCapacity(c))
        }
        val warehouses=if(g.regionalLogistics)g.assemblySites.map{ModelWarehouse(it.name,g.siteInventory(it.name,id))}else listOf(ModelWarehouse("Общий склад",p.stock))
        return ModelWorkspace(p,g.predecessor(name),g.projects.filter{g.predecessor(it.name)==name}.map{it.name},warehouses,markets,g.inTransit.filter{it.id==id}.sumOf{it.quantity.toLong()},g.dealerInTransit.filter{it.model==name}.sumOf{it.quantity.toLong()},g.operatingPlan(name),g.modelProduced(name),g.retailLast(name),g.batchFor(name),g.stockTarget(name),g.assignedSite(name))
    }
}
