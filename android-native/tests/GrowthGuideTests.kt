package org.tycoon2.nativegame

fun growthGuideTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS growth guide: $name")}
    fun game()=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true).apply{setBasicManufacturing(true);enableRegionalLogistics()}
    fun ready():Game=game().apply{create("Car","Автомобиль",listOf(1,0,0,0),6000,10);repeat(2){advance()};launchBasic("Car")}
    test("first car through recurring production"){
        val g=game();check(GrowthGuide.advise(g).stage==GrowthStage.FIRST_CAR);g.create("Car","Автомобиль",listOf(1,0,0,0),6000,10);check(GrowthGuide.advise(g).stage==GrowthStage.DEVELOPMENT);repeat(2){g.advance()};g.launchBasic("Car");check(GrowthGuide.advise(g).stage==GrowthStage.FIRST_SALES);repeat(3){g.advance()};check(GrowthGuide.advise(g).stage==GrowthStage.SERIES&&GrowthGuide.advise(g).simpleMenus)
    }
    test("advice has no economic side effects and survives save"){
        val g=ready();repeat(4){g.advance()};val before=g.cash;val projects=g.projects;val h=Game.decode(g.edition,g.encode());repeat(100){check(GrowthGuide.advise(g)==GrowthGuide.advise(h))};check(g.cash==before&&g.projects==projects);check(g.projects==h.projects)
    }
    test("early independent choices remain possible"){
        val g=game();g.buildFacility("Plant",FacilityKind.ASSEMBLY,Country.DE);check(GrowthGuide.advise(g).stage==GrowthStage.NETWORK&&!GrowthGuide.advise(g).simpleMenus);g.buildFacility("Foreign",FacilityKind.DEALER,Country.US);check(GrowthGuide.advise(g).stage==GrowthStage.INTERNATIONAL)
    }
    test("component specialist without car"){
        val g=game();g.study("Двигатель",0);repeat(2){g.advance()};g.developEngine("Engine",0,EngineDesign(),1800,0);check(g.projects.isEmpty()&&GrowthGuide.advise(g).stage==GrowthStage.INDUSTRY&&!GrowthGuide.advise(g).simpleMenus)
    }
    test("demand and capacity advice avoids automatic investment"){
        val g=ready();repeat(6){g.advance()};val a=GrowthGuide.advise(g);check(a.stage==GrowthStage.SERIES);check(a.action==GrowthAction.EXPAND||a.action==GrowthAction.PRODUCTION);check(g.facilityProjects.isEmpty());g.configure("Car",6000,0);repeat(2){g.advance()};check(GrowthGuide.advise(g).action==GrowthAction.PRODUCTION)
    }
    test("pooled first expansion works without manual shipping"){
        val g=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true).apply{setBasicManufacturing(true);enableIndependentSuppliers()};check(!g.regionalLogistics);g.create("Car","Автомобиль",listOf(1,0,0,0),6500,10);repeat(2){g.advance()};g.launchBasic("Car");repeat(5){g.advance()};g.buildFacility("Plant",FacilityKind.ASSEMBLY,Country.DE);repeat(4){g.advance()};g.assignSite("Car","Plant");g.configure("Car",6500,5);g.advance();check(g.siteOutput("Plant")==5&&g.inTransit.isEmpty()&&!g.regionalLogistics);val h=Game.decode(g.edition,g.encode());check(!h.regionalLogistics&&GrowthGuide.advise(h)==GrowthGuide.advise(g));h.enableRegionalLogistics();check(h.regionalLogistics&&h.cash==g.cash)
    }
    println("$passed/6 Growth guide PASS")
}
