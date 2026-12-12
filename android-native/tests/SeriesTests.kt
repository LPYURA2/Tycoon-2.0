package org.tycoon2.nativegame

fun seriesTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS series: $name")}
    fun ready():Game=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true).apply{setBasicManufacturing(true);create("Car","Автомобиль",listOf(1,0,0,0),6000,10);repeat(2){advance()};launchBasic("Car")}
    test("finite batch stops exactly at actual production count"){
        val g=ready();g.configureSeries("Car",6000,10,23);repeat(3){g.advance()};check(g.batchFor("Car")==ProductionBatch(23,23)&&g.modelProduced("Car")==3);g.advance();check(g.modelProduced("Car")==0&&g.batchFor("Car")!!.remaining==0);check(g.projects.single().sold<=23)
    }
    test("retail limit and pause preserve unsold stock"){
        val g=ready();g.configureSeries("Car",6000,10,10,0);g.advance();check(g.retailLast("Car")==0&&g.projects.single().stock==10);g.updateSeries("Car",6000,10,3);g.advance();check(g.retailLast("Car")==3&&g.modelProduced("Car")==0);check(g.projects.single().stock+g.showroom("Car")==7);g.updateSeries("Car",6000,10,null);g.advance();check(g.projects.single().sold==10L)
    }
    test("price edit preserves batch and save replay"){
        val g=ready();g.configureSeries("Car",6000,10,27,5);g.advance();g.updateSeries("Car",6100,6,4);val h=Game.decode(g.edition,g.encode());check(g.batchFor("Car")==ProductionBatch(27,10)&&h.batchFor("Car")==g.batchFor("Car")&&h.retailLimit("Car")==4&&h.modelProduced("Car")==10);repeat(5){g.advance();h.advance();check(g.cash==h.cash&&g.projects==h.projects&&g.batchFor("Car")==h.batchFor("Car"))};check(g.batchFor("Car")!!.remaining==0)
    }
    test("continuous mode and old save defaults"){
        val g=ready();g.configureSeries("Car",6000,10,3,2);g.advance();g.configureSeries("Car",6000,10,null,null);g.advance();check(g.batchFor("Car")==null&&g.modelProduced("Car")==10);val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","28")};val h=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(h.batchFor("Car")==null&&h.retailLimit("Car")==null&&h.modelProduced("Car")==null&&h.cash==g.cash)
    }
    test("estimate and atomic invalid settings"){
        val g=ready();val e=g.salesEstimate("Car",6000,100,23);check(e.monthly==10&&e.minimumMonths==3&&e.productionCost==10L*e.unitCost&&e.potentialRevenue==60000L);val before=g.projects;check(runCatching{g.configureSeries("Car",100,10,-1,0)}.isFailure&&g.projects==before);g.configureSeries("Car",6000,5,10,3);g.advance();val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("p.0.batchMade","11")};check(runCatching{Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString())}.isFailure)
    }
    test("retail cap shared by home and exports"){
        val g=ready();g.buildFacility("US dealer",FacilityKind.DEALER,Country.US);g.configureSeries("Car",6000,10,50,0);repeat(3){g.advance()};g.updateSeries("Car",6000,10,4);g.advance();check(g.retailLast("Car") in 1..4&&g.marketSales(Country.US)+g.marketSales(Country.DE)==g.retailLast("Car"))
    }
    println("$passed/6 Series PASS")
}
