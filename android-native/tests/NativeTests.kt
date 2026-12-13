package org.tycoon2.nativegame

fun main() {
    var passed=0
    fun test(name:String, block:()->Unit) { block(); passed++; println("PASS $name") }
    fun game(e:Edition=Edition.automotive)=Game(e,"Чай")
    fun ready(g:Game) { g.research(); repeat(2){g.advance()} }
    fun create(g:Game,k:String=g.edition.kinds.first())=g.create("Model 1",k,List(g.roles(k).size){0},220,10)
    fun launch(g:Game) { repeat(2){g.advance()};g.progress("Model 1");g.progress("Model 1") }
    test("research delay") { val g=game();g.research();check(g.cash==39500L&&!g.researched);g.advance();check(!g.researched);g.advance();check(g.researched) }
    test("research prerequisite") { val g=game();check(runCatching { create(g) }.isFailure);check(g.cash==40000L) }
    test("both editions and all kinds") { for(e in Edition.entries) for(k in e.kinds) { val g=game(e);ready(g);create(g,k);launch(g);g.advance();check(g.projects.single().sold>0) } }
    test("invalid kind") { check(runCatching { game().roles("Консоль") }.isFailure) }
    test("parts cost") { val g=game();check(g.cost("Автомобиль",listOf(1,0,1))==130) }
    test("no sales before release") { val g=game();ready(g);create(g);repeat(4){g.advance()};check(g.projects.single().sold==0L) }
    test("first actual sale belongs to early player") { val g=game();ready(g);create(g);launch(g);g.advance();check(g.first==g.owner&&g.news.count{it.important}==1) }
    test("configuration") { val g=game();ready(g);create(g);launch(g);g.configure("Model 1",180,0);g.advance();check(g.projects.single().sold==0L) }
    test("save resume") { val g=game();ready(g);create(g);launch(g);g.advance();val h=Game.decode(g.edition,g.encode());repeat(4){g.advance();h.advance()};check(g.projects==h.projects&&g.news==h.news&&g.cash==h.cash&&g.first==h.first) }
    test("wrong edition save") { check(runCatching { Game.decode(Edition.technology,game().encode()) }.isFailure) }
    println("$passed/10 PASS")
    commerceTests()
    integrationTests()
    clockTests()
    rivalTests()
    marketTests()
    inboxTests()
    campaignTests()
    progressionTests()
    bodyTests()
    componentTests()
    engineeringTests()
    auditTests()
    competitiveTests()
    facilityTests()
    worldMarketTests()
    designViewportTests()
    learningTests()
    historicalCatalogTests()
    engineDesignTests()
    engineVisualTests()
    engineExpansionTests()
    engineValveTests()
    heavyEngineTests()
    alternativeEngineTests()
    transmissionTests()
    bodyCatalogTests()
    exteriorTests()
    industrialTests()
    logisticsTests()
    supplierTests()
    automakerTests()
    starterManufacturingTests()
    growthGuideTests()
    seriesTests()
    licensedStartTests()
    customerMarketTests()
    internationalMarketTests()
    historicalWorldTests()
    modelLifecycleTests()
    operationsTests()
    strategyCampaignTests()
    companyPulseTests()
    modelWorkspaceTests()
    engineeringRoadmapTests()
    techniqueTreeTests()
    designerGuideTests()
    designerProgressTests()
    vehicleDraftSaveTests()
    platformDesignTests()
    automotiveJourneyTests()
    designerReadinessTests()
    operatingPlannerTests()
    designerComparisonTests()
    enginePresetTests()
    bodyFinishTests()
    modelRetailMarketTests()
    marketingTests()
}
