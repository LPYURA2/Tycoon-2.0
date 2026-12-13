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
    test("optional automatic return conserves vehicles and respects transit"){
        val g=ready();val id="model:Car"
        for(role in g.roles("Автомобиль")){val part="part:$role:0";check(g.buy(part,1,3000)==1);g.dispatch("Мастерская","US",part,1)}
        g.configureSeries("Car",9000,1,null,0);g.advance();g.advance()
        check(g.siteInventory("US",id)==1&&g.inTransit.isEmpty())
        g.configureSeries("Car",9000,0,null,0)
        val before=g.finishedStock("Car");val route=g.route("US","Мастерская")
        g.setAutomaticFinishedFreight(true);g.advance()
        check(g.siteInventory("US",id)==0&&g.inventory(id)==0&&g.finishedStock("Car")==before)
        val cargo=g.inTransit.single();check(cargo.id==id&&cargo.quantity==1&&cargo.due==g.month+route.first)
        check(g.operationsHistory.last().spent>=route.second.toLong())
        val h=Game.decode(g.edition,g.encode());check(h.automaticFinishedFreight&&h.inTransit==g.inTransit)
        g.setAutomaticFinishedFreight(false);h.setAutomaticFinishedFreight(false)
        repeat(route.first){g.advance();h.advance();check(g.finishedStock("Car")==before&&g.inTransit==h.inTransit&&g.cash==h.cash)}
        check(g.inTransit.isEmpty()&&g.inventory(id)==1)
    }
    test("v35 defaults to manual finished freight and rejects enabling without logistics"){
        val g=ready();g.setAutomaticFinishedFreight(true)
        val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","35");remove("automaticFinishedFreight")}
        val h=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString())
        check(!h.automaticFinishedFreight&&h.regionalLogistics)
        val legacy=Game(Edition.automotive,"Player")
        check(runCatching{legacy.setAutomaticFinishedFreight(true)}.isFailure)
    }
    test("local dealer delivery bypasses central stock and conserves cars"){
        val g=ready();val id="model:Car"
        g.buildFacility("US dealer",FacilityKind.DEALER,Country.US);repeat(2){g.advance()}
        for(role in g.roles("Автомобиль")){val part="part:$role:0";check(g.buy(part,2,3000)==2);g.dispatch("Мастерская","US",part,2)}
        g.configureSeries("Car",9000,2,null,0);repeat(2){g.advance()}
        check(g.siteInventory("US",id)==2)
        g.configureSeries("Car",9000,0,null,1);g.setDirectDealerSupply(true)
        val h=Game.decode(g.edition,g.encode());check(h.directDealerSupply)
        val control=Game.decode(g.edition,g.encode());control.setDirectDealerSupply(false)
        val sold=g.projects.single().sold;g.advance();h.advance();control.advance()
        val retail=g.projects.single().sold-sold
        check(retail in 0L..1L&&g.siteInventory("US",id)==1&&g.inventory(id)==0&&g.inTransit.isEmpty())
        check(g.marketStock("Car",Country.US).toLong()+retail==1L&&g.finishedStock("Car")+retail==2L)
        check(g.cash-control.cash==retail*9000L-g.tradeFreight(Country.US,Country.US))
        check(g.cash==h.cash&&g.finishedStock("Car")==h.finishedStock("Car"))
    }
    test("direct supply requires logistics and v36 retains manual mode"){
        val g=ready();g.setDirectDealerSupply(true)
        val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","36");remove("directDealerSupply")}
        val old=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString())
        check(!old.directDealerSupply&&old.regionalLogistics)
        check(runCatching{Game(Edition.automotive,"Player").setDirectDealerSupply(true)}.isFailure)
    }
    test("modernized regional assembly charges less without changing parts or stock"){
        val g=ready();val id="model:Car";val control=Game.decode(g.edition,g.encode());g.modernizeFacility("US")
        repeat(3){g.advance();control.advance()}
        for(x in listOf(g,control)){
            for(role in x.roles("Автомобиль")){val part="part:$role:0";check(x.buy(part,1,3000)==1);x.dispatch("Мастерская","US",part,1)}
            x.configureSeries("Car",9000,1,null,0);repeat(2){x.advance()}
        }
        check(g.siteInventory("US",id)==1&&control.siteInventory("US",id)==1)
        check(control.cash-g.cash==11900L&&g.inTransit.isEmpty())
    }
    test("international direct cargo is paid once, delayed and survives disabling and save"){
        val g=ready();val id="model:Car"
        for(role in g.roles("Автомобиль")){val part="part:$role:0";check(g.buy(part,2,3000)==2);g.dispatch("Мастерская","US",part,2)}
        g.configureSeries("Car",9000,2,null,0);repeat(2){g.advance()}
        check(g.siteInventory("US",id)==2)
        g.configureSeries("Car",9000,0,null,1);val control=Game.decode(g.edition,g.encode());g.setInternationalDealerSupply(true)
        g.advance();control.advance()
        val freight=g.tradeFreight(Country.US,g.home);val duration=g.tradeDuration(Country.US,g.home)
        check(g.cash==control.cash-freight&&g.dealerInTransit.single().due==g.month+duration&&g.dealerInTransit.single().quantity==1)
        check(g.siteInventory("US",id)==1&&g.marketStock("Car",g.home)==0&&g.finishedStock("Car")==2L)
        val h=Game.decode(g.edition,g.encode());check(h.internationalDealerSupply&&h.dealerInTransit==g.dealerInTransit)
        g.setInternationalDealerSupply(false);h.setInternationalDealerSupply(false)
        repeat(duration){g.advance();h.advance();control.advance();check(g.cash==h.cash&&g.dealerInTransit==h.dealerInTransit)}
        val sold=g.projects.single().sold
        check(g.dealerInTransit.isEmpty()&&g.inventory(id)==0&&g.finishedStock("Car")+sold==2L)
        check(g.marketStock("Car",g.home).toLong()+sold==1L&&g.cash-control.cash==sold*9000L-freight)
    }
    test("international cargo waits for dealer staff and remains in target stock"){
        val g=ready();val id="model:Car";g.buildFacility("JP dealer",FacilityKind.DEALER,Country.JP);repeat(2){g.advance()}
        for(role in g.roles("Автомобиль")){val part="part:$role:0";check(g.buy(part,2,3000)==2);g.dispatch("Мастерская","US",part,2)}
        g.configureSeries("Car",9000,2,null,0);repeat(2){g.advance()}
        g.configureSeries("Car",9000,0,null,1);g.setInternationalDealerSupply(true);g.advance()
        check(g.dealerInTransit.size==2&&g.dealerInTransit.any{it.country==Country.JP})
        g.setInternationalDealerSupply(false);g.configureStaff("JP dealer",0);g.configureSeries("Car",9000,0,null,0)
        repeat(3){g.advance()}
        check(g.dealerInTransit.single().country==Country.JP&&g.marketStock("Car",Country.JP)==0&&g.finishedStock("Car")==2L)
        val h=Game.decode(g.edition,g.encode());check(h.dealerInTransit==g.dealerInTransit)
        g.configureStaff("JP dealer",null);g.advance()
        check(g.dealerInTransit.isEmpty()&&g.marketStock("Car",Country.JP)==1&&g.finishedStock("Car")==2L)
    }
    test("v40 migration and international route guard"){
        val g=ready();g.setInternationalDealerSupply(true)
        val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","40");remove("internationalDealerSupply");remove("dealerShipments")}
        val old=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString())
        check(!old.internationalDealerSupply&&old.dealerInTransit.isEmpty())
        check(runCatching{Game(Edition.automotive,"Player").setInternationalDealerSupply(true)}.isFailure)
    }
    test("local dealer receives priority and export uses physical surplus"){
        val g=ready();val id="model:Car"
        g.buildFacility("US dealer",FacilityKind.DEALER,Country.US);repeat(2){g.advance()}
        g.configureStaff("US dealer",1)
        for(role in g.roles("Автомобиль")){val part="part:$role:0";check(g.buy(part,2,3000)==2);g.dispatch("Мастерская","US",part,2)}
        g.configureSeries("Car",9000,2,null,0);repeat(2){g.advance()}
        check(g.siteInventory("US",id)==2)
        g.configureSeries("Car",9000,0,null,1);g.setDirectDealerSupply(true);g.setInternationalDealerSupply(true)
        val before=g.projects.single().sold;g.advance()
        check(g.siteInventory("US",id)==0)
        check(g.dealerInTransit.single().let{it.from=="US"&&it.country==g.home&&it.quantity==1})
        val sold=g.projects.single().sold-before
        check(g.marketStock("Car",Country.US).toLong()+sold==1L&&g.finishedStock("Car")+sold==2L)
        check(Game.decode(g.edition,g.encode()).dealerInTransit==g.dealerInTransit)
    }
    println("$passed/14 Logistics PASS")
}
