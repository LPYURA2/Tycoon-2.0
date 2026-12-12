package org.tycoon2.nativegame

fun engineeringTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS engineering: $name")}
    val basic=listOf(0,0,0,0);val advanced=listOf(0,1,1,1)
    fun game()=Game(Edition.automotive,"Player",1980).apply{buyBody(0)}
    fun launch(g:Game,gear:RunningGear?){g.create("Car","Автомобиль",basic,6900,5,gear=gear);repeat(2){g.advance()};g.progress("Car");g.progress("Car");g.advance()}
    test("tyre clearance"){check(runCatching{VehicleEngineering.estimate(basic,null,RunningGear(2))}.isFailure);check(VehicleEngineering.estimate(advanced,null,RunningGear(2)).grip>0)}
    test("tyre and suspension tradeoffs"){val a=VehicleEngineering.estimate(basic,null,RunningGear());val b=VehicleEngineering.estimate(basic,null,RunningGear(1,2,0));check(b.grip>a.grip&&b.ride<a.ride&&b.consumption>a.consumption&&b.braking>a.braking)}
    test("engine and gearing influence performance"){val a=VehicleEngineering.estimate(basic,null,RunningGear());val b=VehicleEngineering.estimate(advanced,null,RunningGear(2,2,0));check(b.power>a.power&&b.performance>a.performance&&b.segment(10000,6900)=="Спортивный")}
    test("price and engineering infer segment"){val e=VehicleEngineering.estimate(basic,null,RunningGear());check(e.segment(6900,6900)=="Доступный"&&e.segment(10000,6900)=="Премиальный"&&e.scores(10000,6900).first<e.scores(6900,6900).first)}
    test("invalid design does not spend"){val g=game();val cash=g.cash;check(runCatching{g.create("Bad","Автомобиль",basic,6900,5,gear=RunningGear(2))}.isFailure&&g.cash==cash&&g.projects.isEmpty())}
    test("actual assembly expense and critic"){val a=game();val b=game();val gear=RunningGear(1,1,1);launch(a,gear);launch(b,null);check(a.projects.single().sold==5L&&b.projects.single().sold==5L);check(b.cash-a.cash==gear.extraCost*5L);val e=a.vehicleEstimate("Car")!!;val r=a.reviews.last{it.product=="model:Car"};check((r.value to r.enthusiast)==e.scores(6900,6900))}
    test("saved configuration and deterministic sales"){val g=game();launch(g,RunningGear(1,1,0));val h=Game.decode(g.edition,g.encode());check(g.gearFor("Car")==h.gearFor("Car")&&g.vehicleEstimate("Car")==h.vehicleEstimate("Car"));repeat(8){g.advance();h.advance();check(g.cash==h.cash&&g.news==h.news&&g.reviews==h.reviews)}}
    test("legacy saves preserve costs"){val g=game();launch(g,null);val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","8")};val h=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(h.gearFor("Car")==null&&g.cash==h.cash&&g.reviews==h.reviews)}
    println("$passed/8 Engineering PASS")
}
