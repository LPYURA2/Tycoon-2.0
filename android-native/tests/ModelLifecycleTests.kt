package org.tycoon2.nativegame

fun modelLifecycleTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS model lifecycle: $name")}
    fun game()=Game(Edition.automotive,"Player",1980,true,Country.RU,true,true,true,true).apply{setBasicManufacturing(true);enableIndependentSuppliers();enableAutonomousIndustry();enableInternationalMarkets()}
    fun first(g:Game){g.create("Car","Автомобиль",g.blueprintModels(1),g.referencePrice,10,gear=RunningGear());repeat(2){g.advance()};g.launchBasic("Car")}
    test("gradual expectations depend on engineering, not model age"){
        val basic=VehicleEngineering.estimate(listOf(1,0,0,0),null,RunningGear(),true)
        val improved=VehicleEngineering.estimate(listOf(1,1,3,3),null,RunningGear(1,0,2),true)
        val early=ModelLifecycle.fit(CustomerGroup.ECONOMY,basic,65,0);val late=ModelLifecycle.fit(CustomerGroup.ECONOMY,basic,65,360);val better=ModelLifecycle.fit(CustomerGroup.ECONOMY,improved,85,360)
        check(early.percent==100&&late.percent<early.percent&&better.percent>late.percent);check(late.quota(30)<early.quota(30)&&late.quota(1)==1&&late.quota(0)==0);check(late==ModelLifecycle.fit(CustomerGroup.ECONOMY,basic,65,480))
    }
    test("lineage is explicit and original car stays intact"){
        val g=game();g.enableLifecycleMarkets();first(g);val old=g.projects.single();g.derive("Car II","Car",g.referencePrice,5);check(g.predecessor("Car II")=="Car"&&g.projects.first()==old);val before=g.cash;check(runCatching{g.create("Bad","Автомобиль",g.blueprintModels(1),6000,0,predecessor="Car II")}.isFailure&&g.cash==before);val h=Game.decode(g.edition,g.encode());check(h.predecessor("Car II")=="Car"&&h.lifecycleMarkets&&h.projects==g.projects)
    }
    test("late baseline loses demand, reissuing identical car does not reset requirements"){
        val g=game();g.enableLifecycleMarkets();first(g);val early=g.customerAppeal("Car",g.home);repeat(360-g.month){g.advance();check(g.retailLast("Car")<=g.modelProduced("Car")!!+g.projects.single().sold&&g.worldRetail(g.home)<=g.marketDemand(g.home))};val late=g.customerAppeal("Car",g.home);check(late.values.sum()<early.values.sum());g.derive("Same","Car",g.projects.first().price,0);check(g.customerAppeal("Same",g.home)==late);val h=Game.decode(g.edition,g.encode());repeat(12){g.advance();h.advance();check(g.projects==h.projects&&g.cash==h.cash&&g.retailTotal==h.retailTotal)}
    }
    test("legacy saves preserve market mode and activation is explicit"){
        val g=game();first(g);val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","33");remove("lifecycleMarkets");remove("p.0.predecessor")};val h=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(!h.lifecycleMarkets&&h.cash==g.cash&&h.projects==g.projects);h.enableLifecycleMarkets();check(h.cash==g.cash&&h.projects==g.projects)
    }
    test("40-year campaign comparison, shared finite demand and sale counts"){
        val old=game();val modern=game();modern.enableLifecycleMarkets();first(old);first(modern);while(old.month<480){old.advance();modern.advance();for(g in listOf(old,modern)){check(g.cash>=0&&g.marketCountries().sumOf{g.worldRetail(it)}==g.retailTotal);for(c in g.marketCountries())check(g.worldRetail(c)<=g.marketDemand(c))}};val a=old.projects.single();val b=modern.projects.single();println("LIFECYCLE COMPARISON: legacy sold=${a.sold}, cash=${old.cash}; changing requirements sold=${b.sold}, cash=${modern.cash}");check(b.sold<a.sold&&b.sold>0)
    }
    test("scheduled service tracks actual retail, costs and promises through save"){
        val g=game();g.enableCompetitivePricing();first(g)
        repeat(3){g.advance()};check(g.projects.single().sold>0&&g.serviceStatus("Car").promised==0L)
        g.setServiceProgram("Car",true);g.advance()
        val units=g.retailLast("Car")+g.wholesaleResoldLast("Car")
        check(units>0);val price=g.serviceUnitCost("Car");val due=g.month+6
        check(g.serviceStatus("Car").pending.single()==ServiceCohort(due,units,price))
        g.setServiceProgram("Car",false)
        val h=Game.decode(g.edition,g.encode())
        check(h.serviceStatus("Car")==g.serviceStatus("Car"))
        repeat(5){g.advance();h.advance();check(g.serviceStatus("Car").completed==0L)}
        g.advance();h.advance()
        check(g.serviceStatus("Car").completed==units.toLong()&&g.serviceStatus("Car").spent==units.toLong()*price&&g.serviceStatus("Car").outstanding==0L)
        check(g.serviceStatus("Car")==h.serviceStatus("Car")&&g.cash==h.cash)
        val report=g.operationsHistory.last();check(report.opening+report.received-report.spent==report.closing)
    }
    test("service arrears survive disabled program and are settled only with cash"){
        val s=AfterSales();s.enable("Car",true);s.enroll("Car",2,5,20);s.enable("Car",false)
        var cash=45L;var done=0
        s.settle(7,{cash},{cash-=it}){_,n,_->done+=n};check(done==0&&cash==45L)
        s.settle(8,{cash},{cash-=it}){_,n,_->done+=n}
        check(cash==5L&&done==2&&s.status("Car").overdue(8)==3L)
        val h=AfterSales.decode(s.encode(),8,mapOf("Car" to 5L));check(h.status("Car")==s.status("Car"))
        cash=60;h.settle(9,{cash},{cash-=it}){_,n,_->done+=n}
        check(cash==0L&&done==5&&h.status("Car").spent==100L&&h.status("Car").outstanding==0L)
        check(runCatching{AfterSales.decode(s.encode(),8,mapOf("Car" to 4L))}.isFailure)
    }
    test("service trust uses completed and overdue promises, not activation"){
        val s=AfterSales();s.enable("Car",true);check(s.status("Car").trustPercent(1)==100)
        s.enroll("Car",1,4,20)
        check(s.status("Car").trustPercent(7)==100&&s.status("Car").trustPercent(8)==85)
        var cash=40L
        s.settle(8,{cash},{cash-=it}){_,_,_->}
        check(s.status("Car").trustPercent(8)==95)
        cash=40L;s.settle(9,{cash},{cash-=it}){_,_,_->}
        check(s.status("Car").trustPercent(9)==105)
        s.enable("Car",false);check(s.status("Car").trustPercent(10)==105)
    }
    test("production can stop while stock and service obligations survive and resume"){
        val g=game();g.enableCompetitivePricing();first(g);g.setServiceProgram("Car",true)
        repeat(3){g.advance()};check(g.serviceStatus("Car").promised>0)
        g.updateSeries("Car",1000000,10,null);g.setStockTarget("Car",20);repeat(3){g.advance()}
        val stock=g.finishedStock("Car");check(stock>0)
        val p=g.projects.single();val promised=g.serviceStatus("Car").promised
        val before=g.cash;g.stopProduction("Car");check(g.cash==before&&g.projects.single().plan==0&&g.finishedStock("Car")==stock)
        g.updateSeries("Car",g.referencePrice,0,null)
        val h=Game.decode(g.edition,g.encode())
        repeat(8){g.advance();h.advance();check(g.modelProduced("Car")==0&&g.projects==h.projects&&g.serviceStatus("Car")==h.serviceStatus("Car"))}
        check(g.projects.single().sold>p.sold||g.finishedStock("Car")<stock)
        check(g.serviceStatus("Car").completed>=promised&&g.serviceTrust("Car")==105)
        val appeal=g.customerAppeal("Car",g.home);check(appeal.values.all{it in 1..100})
        g.updateSeries("Car",g.referencePrice,5,null)
        repeat(3){g.advance()}
        check(g.modelProduced("Car")!!>0||g.finishedStock("Car")>=20)
    }
    println("$passed/9 Model lifecycle PASS")
}
