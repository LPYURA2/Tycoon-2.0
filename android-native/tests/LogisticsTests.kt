package org.tycoon2.nativegame

fun logisticsTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS logistics: $name")}
    fun ready()=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true).apply{buyBody(0);create("Car","Автомобиль",listOf(0,0,0,0),9000,0);repeat(2){advance()};progress("Car");progress("Car");buildFacility("US",FacilityKind.ASSEMBLY,Country.US);repeat(4){advance()};enableRegionalLogistics();assignSite("Car","US")}
    val engine="part:Двигатель:0"
    test("physical cargo and delayed arrival"){val g=ready();check(g.buy(engine,2,2000)==2);val cash=g.cash;g.dispatch("Мастерская","US",engine,2);check(g.cash==cash-900&&g.inventory(engine)==0&&g.siteInventory("US",engine)==0&&g.inTransit.single().quantity==2);g.advance();check(g.siteInventory("US",engine)==0);g.advance();check(g.siteInventory("US",engine)==2&&g.inTransit.isEmpty())}
    test("invalid dispatch leaves money and stock unchanged"){val g=ready();g.buy(engine,1,2000);val cash=g.cash;check(runCatching{g.dispatch("Мастерская","US",engine,2)}.isFailure);check(runCatching{g.dispatch("Мастерская","Мастерская",engine,1)}.isFailure);check(g.cash==cash&&g.inventory(engine)==1&&g.inTransit.isEmpty())}
    test("regional assembly and return delivery"){val g=ready();g.configure("Car",9000,1);g.advance();check(g.siteOutput("US")==0);for(role in g.roles("Автомобиль")){val id="part:$role:0";check(g.buy(id,1,3000)==1);g.dispatch("Мастерская","US",id,1)};g.advance();check(g.siteOutput("US")==0);g.advance();check(g.siteOutput("US")==1&&g.siteInventory("US","model:Car")==1&&g.inventory("model:Car")==0);for(role in g.roles("Автомобиль"))check(g.siteInventory("US","part:$role:0")==0);g.configure("Car",9000,0);g.dispatch("US","Мастерская","model:Car",1);check(g.siteInventory("US","model:Car")==0);g.advance();g.advance();check(g.projects.single().sold==1L||g.inventory("model:Car")==1||g.marketStock("Car",g.home)==1)}
    test("shipment survives restore deterministically"){val g=ready();g.buy(engine,2,2000);g.dispatch("Мастерская","US",engine,2);val h=Game.decode(g.edition,g.encode());check(h.regionalLogistics&&h.inTransit==g.inTransit);repeat(3){g.advance();h.advance();check(g.cash==h.cash&&g.siteInventory("US",engine)==h.siteInventory("US",engine)&&g.inTransit==h.inTransit)}}
    test("legacy v24 keeps pooled mode"){val g=ready();val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","24")};val h=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(!h.regionalLogistics&&h.cash==g.cash&&h.assignedSite("Car")=="US")}
    println("$passed/5 Logistics PASS")
}
