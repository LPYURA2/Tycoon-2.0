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
    println("$passed/5 Model lifecycle PASS")
}
