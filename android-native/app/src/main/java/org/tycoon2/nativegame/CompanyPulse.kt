package org.tycoon2.nativegame

/** Read-only operational signals, not missions, bonuses or guaranteed forecasts. */
enum class CompanyFocus(val title:String){
    DESIGN("Создать первую модель"), PROJECTS("Продолжить разработку"), SALES("Настроить продажи"),
    PRODUCTION("Проверить выпуск"), STOCK("Управлять запасами"), FINANCE("Проверить финансы"),
    STAFF("Управлять предприятиями"), EXPAND("Оценить расширение"), MARKET("Изучить рынок")
}
data class CompanySignal(val focus:CompanyFocus,val detail:String,val model:String?=null)
data class ModelPulse(val name:String,val plan:Int,val nextPlan:Int,val made:Int,val sold:Int,val stock:Long,val target:Int?,val retailLimit:Int?,val batchComplete:Boolean)
data class CompanySnapshot(val projectCount:Int,val models:List<ModelPulse>,val report:OperatingMonth?,val assembly:Int,val staffed:Int)
object CompanyPulse {
    fun snapshot(g:Game)=CompanySnapshot(g.projects.size,g.projects.filter{it.stage==3}.map{p->
        ModelPulse(p.name,p.plan,g.operatingPlan(p.name),g.modelProduced(p.name)?:0,p.lastSold,g.finishedStock(p.name),g.stockTarget(p.name),g.retailLimit(p.name),g.batchFor(p.name)?.remaining==0)
    },g.operationsHistory.lastOrNull(),g.capacity,g.staffedAssemblyCapacity)
    fun signals(s:CompanySnapshot):List<CompanySignal>{
        if(s.projectCount==0)return listOf(CompanySignal(CompanyFocus.DESIGN,"Компания создана. Выберите конструкцию, цену и первый тираж."))
        if(s.models.isEmpty())return listOf(CompanySignal(CompanyFocus.PROJECTS,"Автомобиль ещё не выпущен. Проверьте готовность прототипа."))
        val result=mutableListOf<CompanySignal>()
        val r=s.report
        if(r!=null&&r.net<0)result+=CompanySignal(CompanyFocus.FINANCE,"За последний расчётный месяц расходы превысили поступления на $"+(-r.net)+". Это движение денег, не убыток по бухгалтерии.")
        for(p in s.models){
            when{
                p.retailLimit==0&&p.stock>0->result+=CompanySignal(CompanyFocus.SALES,"Розничные продажи приостановлены; в запасе ${p.stock} машин.",p.name)
                p.batchComplete&&p.stock==0L->result+=CompanySignal(CompanyFocus.PRODUCTION,"Тираж завершён и запаса нет. Можно выпустить новую партию или оставить модель снятой с производства.",p.name)
                p.target!=null&&p.stock>=p.target&&p.plan>0&&!p.batchComplete->result+=CompanySignal(CompanyFocus.STOCK,"Достигнут заданный запас (${p.stock} / ${p.target}). Следующий выпуск ограничен автоматически.",p.name)
                r!=null&&p.stock>0&&p.made>p.sold->result+=CompanySignal(CompanyFocus.STOCK,"Выпуск ${p.made}, продажи ${p.sold}, запас ${p.stock}. Проверьте цену, спрос и план.",p.name)
                r!=null&&p.nextPlan>0&&p.made==0->result+=CompanySignal(CompanyFocus.PRODUCTION,"В прошлом месяце выпуск был нулевым; текущий план положительный. Проверьте деньги, комплектующие и площадку.",p.name)
                p.plan==0&&p.stock==0L->result+=CompanySignal(CompanyFocus.PRODUCTION,"Выпуск остановлен, готовых машин нет.",p.name)
            }
        }
        if(s.staffed<s.assembly&&s.models.any{it.nextPlan>0})result+=CompanySignal(CompanyFocus.STAFF,"Оборудование: ${s.assembly}, мощность с учётом штата: ${s.staffed} машин в месяц.")
        if(r!=null&&r.made>0&&r.made>=s.staffed&&r.sold>=r.made.toLong()&&s.models.any{it.nextPlan>0})result+=CompanySignal(CompanyFocus.EXPAND,"В прошлом месяце выпуск достиг текущей укомплектованной мощности; продажи не ниже выпуска. Сравните спрос, запас и инвестиции.")
        if(result.isEmpty())result+=CompanySignal(CompanyFocus.MARKET,"Сравните цены и пригодность моделей на рынках. Новая модель не обязательна.")
        return result
    }
    fun current(g:Game)=signals(snapshot(g))
}
