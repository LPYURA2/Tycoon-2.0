package org.tycoon2.nativegame

fun exteriorTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS exterior: $name")}
    fun game()=Game(Edition.automotive,"Player",1980,true,Country.LOCAL,true,true)
    test("style and material tradeoffs"){val b=VehicleVisual.stock(0,0);val a=b.copy(grille=2,bumper=1,material=2,cabin=2);check(a.extraCost>b.extraCost&&a.mass<b.mass&&a.qualityDelta>b.qualityDelta&&BodyShape.decode(a.encode())==a);check(BodyShape.decode(b.encode())==b);check(runCatching{a.copy(cabin=3)}.isFailure)}
    test("wheel and rim geometry"){val s=VehicleVisual.stock(0,0);val a=VehicleVisual(s,RunningGear());val b=VehicleVisual(s,RunningGear(rimSize=2,rimStyle=2));check(b.rimRadius>a.rimRadius&&b.wheelRadius>a.wheelRadius&&b.spokes==8&&a.spokes==4);check(RunningGear.decode(b.gear.encode())==b.gear)}
    test("equipment affects actual estimates"){val m=listOf(0,0,0,0);val s=VehicleVisual.stock(0,0);val a=VehicleEngineering.estimate(m,s,RunningGear(),true);val b=VehicleEngineering.estimate(m,s.copy(cabin=2),RunningGear(rimSize=1),true);check(b.ride>a.ride&&b.grip>a.grip&&b.mass>a.mass)}
    test("production, sale and restore configuration"){val g=game();g.buyBody(0);g.study("Кузов",0);repeat(2){g.advance()};val s=VehicleVisual.stock(0,0).copy(grille=1,bumper=2,material=1,cabin=1);g.developBody("Custom",s);repeat(3){g.advance()};val gear=RunningGear(rimSize=1,rimStyle=2);g.create("Car","Автомобиль",listOf(0,0,0,0),12000,1,"Custom",gear=gear);val h=Game.decode(g.edition,g.encode());check(h.bodyFor("Car")!!.shape==s&&h.gearFor("Car")==gear&&h.vehicleEstimate("Car")==g.vehicleEstimate("Car"));repeat(2){g.advance()};g.progress("Car");g.progress("Car");g.advance();check(g.projects.single().sold>0)}
    test("old defaults and save version gate"){val g=game();g.buyBody(0);g.create("Old","Автомобиль",listOf(0,0,0,0),9000,1,gear=RunningGear());val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","22")};val restore={Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString())};check(restore().gearFor("Old")==RunningGear());p.setProperty("p.0.gear","0,0,1,1,2");check(runCatching{restore()}.isFailure)}
    println("$passed/5 Exterior PASS")
}
