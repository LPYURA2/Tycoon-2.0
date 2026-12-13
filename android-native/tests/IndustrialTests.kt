package org.tycoon2.nativegame

fun industrialTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS industry: $name")}
    fun game()=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true)
    fun ready():Game=game().apply{buyBody(0);create("Car","Автомобиль",listOf(0,0,0,0),9000,30);repeat(2){advance()};progress("Car");progress("Car")}
    test("foreign build and delayed capacity"){val g=game();g.buildFacility("US plant",FacilityKind.ASSEMBLY,Country.US);check(g.capacity==10&&g.assemblySites.size==1);repeat(4){g.advance()};check(g.capacity==30&&g.assemblySites.last().country==Country.US&&g.siteOutput("US plant")==0)}
    test("site plan capped and no spillover"){val g=ready();g.buildFacility("Plant",FacilityKind.ASSEMBLY,Country.DE);check(runCatching{g.assignSite("Car","Plant")}.isFailure);repeat(4){g.advance()};g.assignSite("Car","Мастерская");g.advance();check(g.lastAssemblyOutput==10&&g.siteOutput("Plant")==0);g.assignSite("Car",null);g.advance();check(g.lastAssemblyOutput==30&&g.siteOutput("Plant")==20)}
    test("foreign variable logistics cost"){val a=ready();val b=ready();a.buildFacility("Plant",FacilityKind.ASSEMBLY,Country.DE);b.buildFacility("Plant",FacilityKind.ASSEMBLY,Country.US);a.configure("Car",9000,0);b.configure("Car",9000,0);repeat(4){a.advance();b.advance()};check(a.cash==b.cash);for(g in listOf(a,b)){g.configure("Car",9000,5);g.assignSite("Car","Plant");g.advance();check(g.siteOutput("Plant")==5&&g.siteOutput("Мастерская")==0)};check(a.cash-b.cash==1750L)}
    test("save report and deterministic replay"){val g=ready();g.buildFacility("Plant",FacilityKind.ASSEMBLY,Country.DE);repeat(4){g.advance()};g.assignSite("Car","Plant");g.advance();val h=Game.decode(g.edition,g.encode());check(h.assignedSite("Car")=="Plant"&&h.siteOutput("Plant")==g.siteOutput("Plant"));repeat(3){g.advance();h.advance();check(g.cash==h.cash&&g.projects==h.projects&&g.siteOutput("Plant")==h.siteOutput("Plant"))}}
    test("migration and legacy country restriction"){val g=ready();g.advance();val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","23")};val h=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(h.cash==g.cash&&h.siteOutput("Мастерская")==null);h.advance();check(h.siteOutput("Мастерская")==h.lastAssemblyOutput);val old=Game(Edition.automotive,"Old",1980,true,Country.DE);check(runCatching{old.buildFacility("Foreign",FacilityKind.ASSEMBLY,Country.US)}.isFailure)}
    test("two models share one site without duplication"){val g=ready();g.create("Second","Автомобиль",listOf(0,0,0,0),9000,10);g.buildFacility("Plant",FacilityKind.ASSEMBLY,Country.DE);repeat(4){g.advance()};g.progress("Second");g.progress("Second");g.configure("Car",9000,15);g.assignSite("Car","Plant");g.assignSite("Second","Plant");g.advance();check(g.siteOutput("Plant")==20&&g.siteOutput("Мастерская")==0&&g.lastAssemblyOutput==20)}
    test("reject corrupted site reports and assignments"){val g=ready();g.advance();val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("po.0.units","11")};val decode={Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString())};check(runCatching{decode()}.isFailure);p.setProperty("po.0.units","10");p.setProperty("plantAssignments","1");p.setProperty("pa.0.model","Car");p.setProperty("pa.0.site","Unknown");check(runCatching{decode()}.isFailure)}
    test("expansion investment is delayed, paid once and survives save"){
        val g=game();g.buildFacility("Plant",FacilityKind.ASSEMBLY);check(runCatching{g.expandFacility("Plant")}.isFailure);repeat(4){g.advance()}
        val control=Game.decode(g.edition,g.encode());val cash=g.cash;g.expandFacility("Plant")
        check(g.cash==cash-20000L&&g.capacity==30&&g.siteCapacity("Plant")==20)
        check(runCatching{g.expandFacility("Plant")}.isFailure&&g.cash==cash-20000L)
        val h=Game.decode(g.edition,g.encode());check(h.facilityProjects==g.facilityProjects)
        g.advance();h.advance();control.advance();check(g.capacity==30&&g.cash==h.cash&&control.cash-g.cash==20000L)
        g.advance();h.advance();control.advance();check(g.capacity==40&&g.siteCapacity("Plant")==30&&g.cash==h.cash&&control.cash-g.cash==20500L)
        check(g.facilityProjects.single().expansionDue==null&&g.facilityProjects.single().expansions==1)
        check(Game.decode(g.edition,g.encode()).capacity==40)
    }
    test("dealer expansion adds local capacity and recurring cost"){
        val g=game();g.buildFacility("Salon",FacilityKind.DEALER,Country.US);repeat(2){g.advance()}
        val control=Game.decode(g.edition,g.encode());val cash=g.cash;g.expandFacility("Salon")
        check(g.cash==cash-8000L&&g.marketCapacity(Country.US)==20)
        g.advance();control.advance();check(g.marketCapacity(Country.US)==30&&g.dealerCapacity==40&&control.cash-g.cash==8120L)
        check(Game.decode(g.edition,g.encode()).facilityProjects==g.facilityProjects)
    }
    test("v37 facility migration and invalid expansion save"){
        val g=game();g.buildFacility("Plant",FacilityKind.ASSEMBLY);repeat(4){g.advance()}
        val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","37");remove("facility.0.expansions");remove("facility.0.expansionDue")}
        fun decode()=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString())
        check(decode().capacity==30&&decode().facilityProjects.single().expansions==0)
        p.setProperty("version","38");p.setProperty("facility.0.expansions","-1");p.setProperty("facility.0.expansionDue","-1");check(runCatching{decode()}.isFailure)
    }
    test("manual staff changes payroll once and leaves physical capacity intact"){
        val g=game();g.buildFacility("Plant",FacilityKind.ASSEMBLY);repeat(4){g.advance()}
        val control=Game.decode(g.edition,g.encode());val cash=g.cash;g.configureStaff("Plant",5)
        check(g.cash==cash&&g.capacity==30&&g.staffedAssemblyCapacity==15&&g.facilityProjects.single().payroll==125L)
        check(runCatching{g.configureStaff("Plant",21)}.isFailure)
        val h=Game.decode(g.edition,g.encode());check(h.facilityProjects==g.facilityProjects)
        g.advance();h.advance();control.advance();check(g.cash==h.cash&&g.cash-control.cash==375L)
        g.configureStaff("Plant",null);check(g.staffedAssemblyCapacity==30)
        g.advance();control.advance();check(g.cash-control.cash==375L)
    }
    test("staff limits actual assigned production and manual staffing survives expansion"){
        val g=ready();g.buildFacility("Plant",FacilityKind.ASSEMBLY);g.configure("Car",9000,0);repeat(4){g.advance()}
        g.configureStaff("Plant",3);g.assignSite("Car","Plant");g.configure("Car",9000,10);g.advance()
        check(g.siteOutput("Plant")==3&&g.siteCapacity("Plant")==20&&g.staffedSiteCapacity("Plant")==3)
        g.configure("Car",9000,0);g.expandFacility("Plant");repeat(2){g.advance()}
        check(g.siteCapacity("Plant")==30&&g.staffedSiteCapacity("Plant")==3)
        check(Game.decode(g.edition,g.encode()).facilityProjects==g.facilityProjects)
    }
    test("dealer payroll and migration to automatic staffing"){
        val g=game();g.buildFacility("Salon",FacilityKind.DEALER,Country.US);repeat(2){g.advance()}
        val control=Game.decode(g.edition,g.encode());g.configureStaff("Salon",0);g.advance();control.advance()
        check(g.marketCapacity(Country.US)==20&&g.staffedDealerCapacity==10&&g.cash-control.cash==120L)
        g.configureStaff("Salon",null)
        val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","38");remove("facility.0.staffTarget")}
        val old=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString())
        check(old.staffedDealerCapacity==30&&old.facilityProjects.single().staffTarget==null)
    }
    test("training is paid once, delayed and capped by equipment"){
        val g=game();g.buildFacility("Plant",FacilityKind.ASSEMBLY);repeat(4){g.advance()}
        g.configureStaff("Plant",16);val cash=g.cash;g.trainFacility("Plant")
        check(g.cash==cash-4000L&&g.staffedSiteCapacity("Plant")==16)
        check(runCatching{g.trainFacility("Plant")}.isFailure)
        val h=Game.decode(g.edition,g.encode());g.advance();h.advance()
        check(g.staffedSiteCapacity("Plant")==16&&g.cash==h.cash)
        g.advance();h.advance();check(g.staffedSiteCapacity("Plant")==20&&g.cash==h.cash&&g.facilityProjects==h.facilityProjects)
        g.configureStaff("Plant",null);check(g.staffedSiteCapacity("Plant")==20)
        check(runCatching{g.trainFacility("Plant")}.isFailure)
    }
    test("modernization reduces actual assembly costs only after completion"){
        val g=ready();g.configure("Car",9000,0);g.buildFacility("Plant",FacilityKind.ASSEMBLY);repeat(4){g.advance()}
        g.assignSite("Car","Plant");val control=Game.decode(g.edition,g.encode());val cash=g.cash;g.modernizeFacility("Plant")
        check(g.cash==cash-12000L&&g.facilityProjects.single().assemblySaving==0)
        repeat(2){g.advance();control.advance();check(g.facilityProjects.single().assemblySaving==0)}
        g.advance();control.advance();check(g.facilityProjects.single().assemblySaving==100)
        check(control.cash-g.cash==12000L)
        val h=Game.decode(g.edition,g.encode());check(h.facilityProjects==g.facilityProjects)
        for(x in listOf(g,control,h))x.configureSeries("Car",9000,5,null,0)
        g.advance();control.advance();h.advance()
        check(g.siteOutput("Plant")==5&&control.siteOutput("Plant")==5&&g.cash==h.cash)
        check(control.cash-g.cash==11500L)
    }
    test("v39 migration and invalid dealer modernization"){
        val g=game();g.buildFacility("Salon",FacilityKind.DEALER);repeat(2){g.advance()}
        check(runCatching{g.modernizeFacility("Salon")}.isFailure)
        val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","39");for(k in listOf("trained","trainingDue","modernized","modernizationDue"))remove("facility.0."+k)}
        val old=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString())
        check(!old.facilityProjects.single().trained&&!old.facilityProjects.single().modernized)
    }
    println("$passed/16 Industry PASS")
}
