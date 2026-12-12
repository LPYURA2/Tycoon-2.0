package org.tycoon2.nativegame

fun historicalCatalogTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS historical catalog: $name")}
    fun game()=Game(Edition.automotive,"Player",1980,true,Country.LOCAL,true,true)
    test("start remains restricted"){val g=game();check(g.catalog().size==5&&g.availableModels("Кузов")==listOf(0,1)&&g.availableModels("Двигатель")==listOf(0)&&g.availableModels("Трансмиссия")==listOf(0))}
    test("locked purchase and research are atomic"){val g=game();val cash=g.cash;check(runCatching{g.buy("part:Двигатель:2",1,3000)}.isFailure);check(runCatching{g.study("Двигатель",2)}.isFailure);check(g.cash==cash)}
    test("supplier rollout and real inventory"){val g=game();repeat(35){g.advance()};check(2 !in g.availableModels("Двигатель"));g.advance();check(2 in g.availableModels("Двигатель")&&g.catalog().any{it.first=="part:Двигатель:2"&&it.second==2600});check(g.news.any{it.month==36&&it.text.contains("180 л.с.")});check(g.buy("part:Двигатель:2",1,2600)==1&&g.inventory("part:Двигатель:2")==1)}
    test("separate knowledge for new engine"){val g=game();g.study("Двигатель",0);repeat(36){g.advance()};val before=g.cash;g.study("Двигатель",2);check(g.cash==before-7500L&&!g.canDevelop("Двигатель",2));repeat(6){g.advance()};check(g.canDevelop("Двигатель",2)&&!g.canDevelop("Двигатель",1)&&!g.canDevelop("Трансмиссия",0))}
    test("engineering tradeoffs"){val g=game();val base=g.estimateVehicle(listOf(0,0,0,0),null,RunningGear());val turbo=g.estimateVehicle(listOf(0,0,2,0),null,RunningGear());val diesel=g.estimateVehicle(listOf(0,0,3,0),null,RunningGear());val automatic=g.estimateVehicle(listOf(0,0,0,2),null,RunningGear());check(turbo.power==180&&turbo.mass>base.mass&&turbo.consumption>base.consumption);check(diesel.power==110&&diesel.consumption<base.consumption);check(automatic.mass>base.mass&&automatic.consumption>base.consumption)}
    test("v15 save replay"){val g=game();g.buyBody(0);g.study("Двигатель",0);repeat(36){g.advance()};g.study("Двигатель",2);g.create("Turbo","Автомобиль",listOf(0,0,2,0),9000,2,gear=RunningGear());val h=Game.decode(g.edition,g.encode());check(h.extendedCatalog&&g.projects==h.projects&&g.cash==h.cash);repeat(8){g.advance();h.advance();check(g.cash==h.cash&&g.news==h.news&&g.projects==h.projects&&g.catalog()==h.catalog())}}
    test("legacy v14 keeps two-family behavior"){val g=Game(Edition.automotive,"Legacy",1980,true,Country.LOCAL,true);repeat(36){g.advance()};val h=Game.decode(g.edition,g.encode());check(!h.extendedCatalog&&h.availableModels("Двигатель")==listOf(0,1)&&h.partLabel("Двигатель",1)=="Pro");check(h.estimateVehicle(listOf(0,0,1,1),null,RunningGear())==VehicleEngineering.estimate(listOf(0,0,1,1),null,RunningGear()))}
    println("$passed/7 Historical catalog PASS")
}
