package org.tycoon2.nativegame
fun historicalWorldTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS historical world: $name")}
    fun game()=Game(Edition.automotive,"Player",1980,true,Country.RU,true,true,true,true).apply{setBasicManufacturing(true);enableIndependentSuppliers();enableAutonomousIndustry();enableInternationalMarkets()}
    fun launch(g:Game){g.create("Car","Автомобиль",g.blueprintModels(1),g.referencePrice,10,gear=RunningGear());repeat(2){g.advance()};g.launchBasic("Car")}
    test("territories and dated trade rules"){
        val g=game();check(g.jurisdiction(Country.RU)=="СССР"&&g.jurisdiction(Country.UA)=="СССР"&&Country.UA in g.marketCountries());check(g.marketDemand(Country.UA)>0);check(HistoricalWorld.freight(Country.RU,Country.UA,143)==100&&HistoricalWorld.freight(Country.RU,Country.UA,144)==300);check(HistoricalWorld.duration(Country.RU,Country.UA,143)==1&&HistoricalWorld.duration(Country.RU,Country.UA,144)==2);check(HistoricalWorld.freight(Country.DE,Country.SE,179)==250&&HistoricalWorld.freight(Country.DE,Country.SE,180)==150)
    }
    test("temporary and permanent economic effects"){
        check(HistoricalWorld.demand(Country.DE,100,128)==115&&HistoricalWorld.demand(Country.DE,100,129)==138);check(HistoricalWorld.demand(Country.RU,100,143)==100&&HistoricalWorld.demand(Country.RU,100,144)==70&&HistoricalWorld.demand(Country.RU,100,180)==100);check(HistoricalWorld.reference(Country.UA,144)==4320);check(HistoricalWorld.demand(Country.US,100,344)==140&&HistoricalWorld.demand(Country.US,100,345)==105&&HistoricalWorld.demand(Country.US,100,369)==140)
    }
    test("USSR split preserves ownership, cargo, licences and replay"){
        val g=game();launch(g);repeat(25){g.advance()};g.buildFacility("Plant",FacilityKind.ASSEMBLY,Country.UA);g.buildFacility("Salon",FacilityKind.DEALER,Country.UA);g.enableRegionalLogistics();while(g.month<143)g.advance();val engine="part:Двигатель:0";g.buy(engine,2,2000);check(g.inventory(engine)>=2);val cash=g.cash;g.dispatch("Мастерская","Plant",engine,2);check(g.cash==cash-200&&g.inTransit.single().due==144);val assets=g.facilityProjects;val rights=g.ownedBodies;val h=Game.decode(g.edition,g.encode());g.advance();h.advance();check(g.home==Country.RU&&g.jurisdiction(g.home)=="Россия"&&g.jurisdiction(Country.UA)=="Украина");check(g.facilityProjects==assets&&g.ownedBodies==rights&&g.siteInventory("Plant",engine)==2&&g.inTransit.isEmpty());check(g.route("Мастерская","Plant")== (2 to 300));check(g.cash==h.cash&&g.projects==h.projects&&g.news==h.news);check(g.news.count{it.text.startsWith("Распад СССР и формирование СНГ")}==1);val j=Game.decode(g.edition,g.encode());check(j.worldEvents()==g.worldEvents()&&j.siteInventory("Plant",engine)==2);j.buy(engine,1,2000);val before=j.cash;j.dispatch("Мастерская","Plant",engine,1);check(j.cash==before-300&&j.inTransit.single().due==146);j.advance();check(j.siteInventory("Plant",engine)==2);j.advance();check(j.siteInventory("Plant",engine)==3)
    }
    test("campaign through multiple eras, finite markets and restoration"){
        val g=game();launch(g);repeat(25){g.advance()};g.buildFacility("Germany dealer",FacilityKind.DEALER,Country.DE);g.configureSeries("Car",g.referencePrice,10,null,null);while(g.month<480){g.advance();check(g.cash>=0);check(g.marketCountries().sumOf{g.worldRetail(it)}==g.retailTotal);for(c in g.marketCountries())check(g.worldRetail(c)<=g.marketDemand(c));if(g.month in listOf(129,144,180,345,369,480)){val h=Game.decode(g.edition,g.encode());check(h.cash==g.cash&&h.projects==g.projects&&h.worldEvents()==g.worldEvents()&&h.automakerReports()==g.automakerReports())}};check(g.worldEvents().size==6&&g.projects.single().sold>0);println("CAMPAIGN: month=${g.month}; cash=${g.cash}; sold=${g.projects.single().sold}; events=${g.worldEvents().size}")
    }
    test("v32 campaign keeps legacy territory rules"){
        val g=Game(Edition.automotive,"Legacy",1980,true,Country.RU,true,true,true);val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","32");remove("historicalWorld")};val h=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(!h.historicalWorld&&Country.UA !in h.marketCountries()&&h.cash==g.cash)
    }
    println("$passed/5 Historical world PASS")
}
