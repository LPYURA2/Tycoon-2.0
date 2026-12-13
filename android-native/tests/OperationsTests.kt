package org.tycoon2.nativegame
fun operationsTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS operations: $name")}
    fun ready():Game=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true,true,true).apply{setBasicManufacturing(true);enableInternationalMarkets();create("Car","Автомобиль",blueprintModels(1),6000,10,gear=RunningGear());repeat(2){advance()};launchBasic("Car")}
    test("cash movements reconcile with actual wallet"){
        val c=Commerce();c.addCompany("A",1000);c.addCompany("B",1000);c.register("A","car");c.plant("A",5,20);c.beginCashObservation("A");c.advance();check(c.produce("A","car",5,100)==5);check(c.retail("A","car",3,200)==3);c.pay("B","A",100);c.pay("A","B",50);check(c.endCashObservation()==(700L to 570L));check(c.balance("A")==1130L)
    }
    test("cash reports and old saves"){
        val g=ready();val opening=g.cash;g.advance();val r=g.operationsHistory.last();check(r.opening==opening&&r.closing==g.cash&&r.received==g.retailLast("Car")*6000L&&r.spent>0&&r.made==10&&r.planned==10L);repeat(15){g.advance()};val h=Game.decode(g.edition,g.encode());check(h.operationsHistory==g.operationsHistory&&h.operationsHistory.size==12);val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","34")};val old=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(old.operationsHistory.isEmpty()&&!old.automaticDealerSupply&&old.cash==g.cash)
    }
    test("stock target prevents unwanted accumulation and preserves batch"){
        val g=ready();g.configureSeries("Car",6000,10,23,0);g.setStockTarget("Car",12);repeat(4){g.advance()};check(g.finishedStock("Car")==12L&&g.batchFor("Car")!!.produced==12&&g.operatingPlan("Car")==0);g.updateSeries("Car",6000,10,null);repeat(4){g.advance()};check(g.batchFor("Car")!!.produced==23&&g.finishedStock("Car")<=12L);val h=Game.decode(g.edition,g.encode());check(h.stockTarget("Car")==12&&h.operationsHistory==g.operationsHistory)
    }
    test("dealer expansion increases actual throughput without editing target"){
        val g=ready();repeat(24){g.advance()};g.configureSeries("Car",5500,0,null,0);g.buildFacility("Plant",FacilityKind.ASSEMBLY,Country.DE);g.buildFacility("Salon",FacilityKind.DEALER,Country.DE);repeat(4){g.advance()};g.configureSeries("Car",5500,30,null,0);repeat(2){g.advance()};check(g.finishedStock("Car")>=30);g.updateSeries("Car",5500,0,null);g.setAutomaticDealerSupply(true);g.advance();check(g.retailLast("Car")>10&&g.retailLast("Car")<=30);val h=Game.decode(g.edition,g.encode());check(h.automaticDealerSupply&&h.dealerTarget==10)
    }
    test("regional stock and cargo count toward production target"){
        val g=ready();g.configureSeries("Car",6000,10,null,0);g.advance();g.configureSeries("Car",6000,0,null,0);g.buildFacility("Plant",FacilityKind.ASSEMBLY,Country.DE);repeat(4){g.advance()};g.enableRegionalLogistics();val id="model:Car";val before=g.finishedStock("Car");g.dispatch("Мастерская","Plant",id,3);check(g.finishedStock("Car")==before);g.advance();check(g.finishedStock("Car")==before);g.setStockTarget("Car",before.toInt());g.configure("Car",6000,10);g.advance();check(g.modelProduced("Car")==0)
    }
    println("$passed/5 Operations PASS")
}
