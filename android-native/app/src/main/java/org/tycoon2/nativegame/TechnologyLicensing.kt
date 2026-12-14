package org.tycoon2.nativegame

/** Permission to manufacture a named, immutable engine design for one future car model.
 * Offers are revocable for future models; accepted terms persist for that model. */
data class TechnologyLicense(val company:String,val model:String,val component:String,val royalty:Int,val units:Long=0){
    init{require(company.isNotBlank()&&model.isNotBlank()&&component.isNotBlank()&&royalty in 1..1000000&&units>=0&&units<=Long.MAX_VALUE/royalty)}
    val revenue get()=units*royalty
}
internal class TechnologyLicensing{
    private val offers=linkedMapOf<String,Int>()
    private val deals=linkedMapOf<Pair<String,String>,TechnologyLicense>()
    val hasHistory get()=offers.isNotEmpty()||deals.isNotEmpty()
    fun offer(name:String)=offers[name]
    fun setOffer(name:String,royalty:Int?){require(royalty==null||royalty in 1..1000000);if(royalty==null)offers.remove(name)else offers[name]=royalty}
    fun proposals()=offers.toMap()
    fun contracts()=deals.values.toList()
    fun contract(company:String,model:String)=deals[company to model]
    fun accept(company:String,model:String,component:String){
        val key=company to model
        require(key !in deals)
        deals[key]=TechnologyLicense(company,model,component,offers.getValue(component))
    }
    fun record(company:String,model:String,units:Int){
        require(units>=0)
        val key=company to model;val old=deals.getValue(key)
        deals[key]=old.copy(units=Math.addExact(old.units,units.toLong()))
    }
    fun encode():String{
        val p=java.util.Properties()
        fun put(k:String,v:Any)=p.setProperty(k,v.toString())
        put("offers",offers.size);offers.entries.forEachIndexed{i,e->put("o.$i.name",e.key);put("o.$i.royalty",e.value)}
        put("deals",deals.size);deals.values.forEachIndexed{i,d->val k="d.$i.";put(k+"company",d.company);put(k+"model",d.model);put(k+"component",d.component);put(k+"royalty",d.royalty);put(k+"units",d.units)}
        return java.io.StringWriter().also{p.store(it,null)}.toString()
    }
    companion object{
        fun decode(raw:String,validOffers:Set<String>,validModels:Map<Pair<String,String>,Pair<Int,Long>>,components:Map<String,Int>):TechnologyLicensing{
            val p=java.util.Properties().apply{load(java.io.StringReader(raw))}
            fun get(k:String)=requireNotNull(p.getProperty(k))
            val out=TechnologyLicensing()
            repeat(get("offers").toInt().also{require(it in 0..validOffers.size)}){i->
                val name=get("o.$i.name");require(name in validOffers&&out.offer(name)==null);out.setOffer(name,get("o.$i.royalty").toInt())
            }
            repeat(get("deals").toInt().also{require(it in 0..validModels.size)}){i->
                val k="d.$i.";val d=TechnologyLicense(get(k+"company"),get(k+"model"),get(k+"component"),get(k+"royalty").toInt(),get(k+"units").toLong())
                val key=d.company to d.model;val facts=validModels.getValue(key)
                require(key !in out.deals&&components[d.component]==facts.first&&d.units<=facts.second)
                out.deals[key]=d
            }
            require(out.hasHistory);return out
        }
    }
}
