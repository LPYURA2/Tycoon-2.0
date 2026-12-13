package org.tycoon2.nativegame

import java.util.Properties
import java.io.StringReader
import java.io.StringWriter

data class Milestone(val month:Int,val company:String,val technology:String,val stage:String,val scope:String,val product:String="")
data class Reception(val month:Int,val product:String,val price:Int,val quality:Int,val benchmark:Int,val reference:Int,val value:Int,val enthusiast:Int)
/** Public, dated assessment. Historical price and benchmark are not current model specifications. */
data class PublicModelReview(val company:String,val model:String,val own:Boolean,val assessment:Reception)
enum class PublicationKind(val title:String){COMMERCIAL("Первая продажа"),REVIEW("Обзор модели")}
data class PublicPublication(val id:String,val month:Int,val company:String,val model:String,val own:Boolean,val kind:PublicationKind,val review:Reception?=null)
class MarketMemory(val completeHistory:Boolean=true) {
    private val facts=mutableListOf<Milestone>()
    private val retail=linkedMapOf<String,Long>()
    private val ratings=mutableListOf<Reception>()
    val milestones get()=facts.toList()
    val reviews get()=ratings.toList()
    fun research(month:Int,company:String){if(facts.none{it.company==company&&it.stage=="research"})facts+=Milestone(month,company,"integration","research","industry")}
    fun sold(month:Int,company:String,id:String,kind:String,units:Int,retailUnits:Int,technology:String="integration"){
        require(units>=0 && retailUnits in 0..units)
        if(units>0 && facts.none{it.stage=="commercial"&&it.product==id})facts+=Milestone(month,company,technology,"commercial",kind,id)
        if(retailUnits>0)retail[id]=Math.addExact(retail[id]?:0,retailUnits.toLong())
    }
    fun retailCount(id:String)=retail[id]?:0L
    fun first(scope:String,stage:String)=if(completeHistory)facts.firstOrNull{it.scope==scope&&it.stage==stage}else null
    fun weight(id:String):Int=ratings.lastOrNull{it.product==id}?.let{80+(it.value+it.enthusiast)/5}?:100
    fun evaluate(month:Int,id:String,price:Int,quality:Int,benchmark:Int,reference:Int,scores:Pair<Int,Int>?=null):Reception? {
        if(retailCount(id)==0L)return null
        val old=ratings.lastOrNull{it.product==id}
        if(old!=null && (month-old.month<3 || listOf(old.price,old.quality,old.benchmark,old.reference)==listOf(price,quality,benchmark,reference)))return null
        val affordability=(100L*reference/price).coerceIn(0,100).toInt()
        val relative=(100*quality/benchmark.coerceAtLeast(1)).coerceIn(0,100)
        val r=Reception(month,id,price,quality,benchmark,reference,scores?.first?:(5*affordability+3*quality+2*relative)/10,scores?.second?:(2*affordability+2*quality+6*relative)/10)
        ratings+=r;return r
    }
    fun encode():String {
        val p=Properties();p.setProperty("complete",completeHistory.toString())
        fun rows(k:String,items:List<List<Any>>){p.setProperty(k,items.size.toString());items.forEachIndexed{i,row->row.forEachIndexed{j,x->p.setProperty("$k.$i.$j",x.toString())}}}
        rows("facts",facts.map{listOf(it.month,it.company,it.technology,it.stage,it.scope,it.product)})
        rows("retail",retail.map{listOf(it.key,it.value)})
        rows("reviews",ratings.map{listOf(it.month,it.product,it.price,it.quality,it.benchmark,it.reference,it.value,it.enthusiast)})
        return StringWriter().also{p.store(it,null)}.toString()
    }
    companion object {fun decode(text:String):MarketMemory {
        val p=Properties().apply{load(StringReader(text))};fun get(k:String)=requireNotNull(p.getProperty(k))
        val m=MarketMemory(get("complete").toBooleanStrict())
        fun rows(k:String,n:Int,fn:(List<String>)->Unit){repeat(get(k).toInt().also{require(it>=0)}){i->fn(List(n){j->get("$k.$i.$j")})}}
        rows("facts",6){m.facts+=Milestone(it[0].toInt(),it[1],it[2],it[3],it[4],it[5])}
        rows("retail",2){m.retail[it[0]]=it[1].toLong().also{n->require(n>=0)}}
        rows("reviews",8){m.ratings+=Reception(it[0].toInt(),it[1],it[2].toInt(),it[3].toInt(),it[4].toInt(),it[5].toInt(),it[6].toInt(),it[7].toInt())}
        return m
    }}
}
