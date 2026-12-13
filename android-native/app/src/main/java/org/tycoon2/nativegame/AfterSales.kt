package org.tycoon2.nativegame

/** Optional prepaid-by-manufacturer scheduled service, not a simulated mechanical defect. */
data class ServiceCohort(val due:Int,val units:Int,val unitCost:Int){
    init{require(due>0&&units>0&&unitCost>0)}
}
data class ServiceStatus(val enabled:Boolean,val completed:Long,val spent:Long,val pending:List<ServiceCohort>){
    val outstanding get()=pending.sumOf{it.units.toLong()}
    fun overdue(month:Int)=pending.filter{it.due<=month}.sumOf{it.units.toLong()}
    val promised get()=completed+outstanding
    val outstandingCost get()=pending.sumOf{it.units.toLong()*it.unitCost}
    /** Commercial trust is earned through fulfilled promises, never through enabling a program. */
    fun trustPercent(month:Int):Int{
        val late=overdue(month-1)
        val assessed=completed+late
        if(assessed==0L)return 100
        return (85+(20.0*completed/assessed).toInt()).coerceIn(85,105)
    }
}
internal class AfterSales{
    private val plans=linkedMapOf<String,ServiceStatus>()
    val hasHistory get()=plans.isNotEmpty()
    fun status(name:String)=plans[name]?.let{it.copy(pending=it.pending.toList())}?:ServiceStatus(false,0,0,emptyList())
    fun enable(name:String,value:Boolean){
        val old=status(name)
        if(value||name in plans)plans[name]=old.copy(enabled=value)
    }
    fun enroll(name:String,month:Int,units:Int,unitCost:Int){
        require(month>=0&&units>=0&&unitCost>0)
        val old=status(name);if(!old.enabled||units==0)return
        plans[name]=old.copy(pending=old.pending+ServiceCohort(Math.addExact(month,6),units,unitCost))
    }
    fun settle(month:Int,budget:()->Long,debit:(Long)->Unit,onCompleted:(String,Int,Long)->Unit){
        for((name,old) in plans.toList()){
            var completed=old.completed;var spent=old.spent
            val pending=mutableListOf<ServiceCohort>()
            for(c in old.pending){
                if(c.due>month){pending+=c;continue}
                val n=minOf(c.units.toLong(),budget()/c.unitCost).toInt()
                val amount=n.toLong()*c.unitCost
                if(n>0){
                    val nextCompleted=Math.addExact(completed,n.toLong());val nextSpent=Math.addExact(spent,amount)
                    debit(amount);completed=nextCompleted;spent=nextSpent;onCompleted(name,n,amount)
                }
                if(n<c.units)pending+=c.copy(units=c.units-n)
            }
            plans[name]=old.copy(completed=completed,spent=spent,pending=pending)
        }
    }
    fun encode():String{
        val p=java.util.Properties()
        p.setProperty("count",plans.size.toString())
        plans.entries.forEachIndexed{i,e->
            val k="$i.";val s=e.value
            p.setProperty(k+"name",e.key);p.setProperty(k+"enabled",s.enabled.toString())
            p.setProperty(k+"completed",s.completed.toString());p.setProperty(k+"spent",s.spent.toString())
            p.setProperty(k+"pending",s.pending.joinToString(";"){ "${it.due},${it.units},${it.unitCost}" })
        }
        return java.io.StringWriter().also{p.store(it,null)}.toString()
    }
    companion object{
        fun decode(raw:String,month:Int,sold:Map<String,Long>):AfterSales{
            val p=java.util.Properties().apply{load(java.io.StringReader(raw))}
            fun get(key:String)=requireNotNull(p.getProperty(key))
            val out=AfterSales()
            repeat(get("count").toInt().also{require(it in 1..sold.size)}){i->
                val k="$i.";val name=get(k+"name");require(name in sold&&name !in out.plans)
                val done=get(k+"completed").toLong();val spent=get(k+"spent").toLong()
                require(done>=0&&spent>=0&&(done==0L)==(spent==0L)&&spent>=done)
                val rows=get(k+"pending").takeIf{it.isNotEmpty()}?.split(";")?.map{row->
                    val a=row.split(",").map{it.toInt()};require(a.size==3)
                    ServiceCohort(a[0],a[1],a[2]).also{require(it.due.toLong()<=month.toLong()+6&&it.due>=6)}
                }?:emptyList()
                val state=ServiceStatus(get(k+"enabled").toBooleanStrict(),done,spent,rows)
                require(rows.zipWithNext().all{(a,b)->a.due<b.due}&&done<=sold.getValue(name)&&state.outstanding<=sold.getValue(name)-done)
                out.plans[name]=state
            }
            return out
        }
    }
}
