package org.tycoon2.nativegame

fun heavyEngineTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS heavy engine: $name")}
    fun game()=Game(Edition.automotive,"Player",1980,true,Country.LOCAL,true,true)
    test("supplier rollout"){val g=game();check(g.catalog().size==5);repeat(12){g.advance()};check(4 in g.availableModels("Двигатель")&&2 in g.availableModels("Платформа")&&4 in g.availableModels("Трансмиссия"));check(g.buy("part:Двигатель:4",1,4200)==1)}
    test("V8 V10 V12 geometry"){for(l in listOf(EngineLayout.V8,EngineLayout.V10,EngineLayout.V12)){val d=EngineDesign(bore=90,stroke=90,layout=l);check(d.displacement>4500&&d.displacement<=7000&&EngineDesign.decode(d.encode())==d);check(EngineVisual(d).cylinders(30.0).groupBy{it.bank}.values.all{it.size==l.cylinders/2})}}
    test("atomic compatibility"){val g=game();g.buyBody(0);repeat(12){g.advance()};val cash=g.cash;for(m in listOf(listOf(0,0,4,4),listOf(0,2,4,0),listOf(1,2,4,4)))check(runCatching{g.create("Bad","Автомобиль",m,15000,1)}.isFailure);check(g.cash==cash);g.create("Large","Автомобиль",listOf(0,2,4,4),15000,1,gear=RunningGear());check(g.vehicleEstimate("Large")!!.power==240)}
    test("own V8 production and installation"){val g=game();g.study("Двигатель",0);repeat(12){g.advance()};g.study("Двигатель",4);g.studyTechnique(EngineTechnique.V8);repeat(6){g.advance()};val d=EngineDesign(bore=80,stroke=80,layout=EngineLayout.V8);check(runCatching{g.validateEngine(1,d)}.isFailure);g.developEngine("V8",4,d,4500,2);repeat(d.months){g.advance()};check(g.inventory("own:V8")==2);g.buyBody(0);g.create("Sport","Автомобиль",listOf(0,2,4,4),18000,1,selected=mapOf("Двигатель" to "V8"),gear=RunningGear());check(g.vehicleEstimate("Sport")!!.power==d.power);val h=Game.decode(g.edition,g.encode());check(h.projects==g.projects&&h.componentLines==g.componentLines)}
    test("save replay and rival compatibility"){val g=game();repeat(14){g.advance()};val h=Game.decode(g.edition,g.encode());repeat(8){g.advance();h.advance();check(g.catalog()==h.catalog()&&g.cash==h.cash&&g.rivalProjects==h.rivalProjects)};check(g.rivalProjects.all{HistoricalCatalog.compatible(it.models)})}
    println("$passed/5 Heavy engine PASS")
}
