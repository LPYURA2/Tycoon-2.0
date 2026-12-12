package org.tycoon2.nativegame

fun licensedStartTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS licensed start: $name")}
    fun game()=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true,true).apply{setBasicManufacturing(true)}
    fun first(g:Game,b:Int){g.create("First","Автомобиль",g.blueprintModels(b),g.referencePrice,10,gear=RunningGear());g.configureSeries("First",g.referencePrice,10,23);repeat(2){g.advance()};g.launchBasic("First")}
    test("three available licence packages from January 1980"){
        for(b in 0..2){val g=game();check(g.starterBlueprints==listOf(0,1,2));val m=g.blueprintModels(b);check(HistoricalCatalog.compatible(m)&&g.roles("Автомобиль").zip(m).all{(r,id)->id in g.availableModels(r)});val fee=g.bodyRightCost(b);g.create("First","Автомобиль",m,g.referencePrice,10,gear=RunningGear());check(g.cash==150000-fee-g.prototypeCost&&g.ownedBodies==setOf(b));check(g.roles("Автомобиль").zip(m).all{(r,id)->g.isBasicLicensed(r,id)});check(!g.canDevelop("Двигатель",0));check(g.basicLicenceCost(b)==0L)}
    }
    test("wagon actual finite production with no manual purchases"){
        val g=game();first(g,2);repeat(3){g.advance()};check(g.batchFor("First")==ProductionBatch(23,23)&&g.modelProduced("First")==3);check(g.roles("Автомобиль").zip(g.blueprintModels(2)).all{(r,id)->g.inventory("part:$r:$id")==0});g.advance();check(g.modelProduced("First")==0&&g.projects.single().sold>0);check(g.projects.single().sold+g.projects.single().stock+g.showroom("First")==23L)
    }
    test("licence and mastery distinguished and research saved"){
        val g=game();g.buyBody(2);val steps=g.researchPath();check(steps.first{it.role=="Двигатель"&&it.model==0}.let{it.licensed&&it.canStudy&&!it.mastered});check(steps.first{it.role=="Платформа"&&it.model==1}.let{it.licensed&&!it.canStudy&&!it.mastered});g.study("Двигатель",0);val h=Game.decode(g.edition,g.encode());check(h.licensedStart&&h.researchPath()==g.researchPath());repeat(2){g.advance();h.advance()};check(g.canDevelop("Двигатель",0)&&h.researchPath()==g.researchPath())
    }
    test("second car can reuse licence or install an independently engineered engine"){
        val g=game();first(g,1);repeat(3){g.advance()};val orig=g.projects.single();val cash=g.cash;g.derive("Derivative","First",g.referencePrice,0);check(g.cash==cash-g.prototypeCost&&g.projects.first()==orig&&g.projects.last().models==orig.models&&g.gearFor("Derivative")==g.gearFor("First"));g.study("Двигатель",0);repeat(2){g.advance()};val d=EngineDesign(bore=78);g.developEngine("New motor",0,d,1600,10);repeat(d.months){g.advance()};g.create("Own engine car","Автомобиль",orig.models,g.referencePrice,5,selected=mapOf("Двигатель" to "New motor"),gear=RunningGear());repeat(2){g.advance()};g.launchBasic("Own engine car");g.advance();check(g.modelProduced("Own engine car")==5&&g.vehicleEstimate("Own engine car")!!.power==d.power);check(g.projects.first().models==orig.models&&g.componentSelection("First").isEmpty());check(Game.decode(g.edition,g.encode()).componentSelection("Own engine car")==mapOf("Двигатель" to "New motor"))
    }
    test("legacy campaign retains original catalogue and package coverage"){
        val g=Game(Edition.automotive,"Legacy",1980,true,Country.DE,true,true).apply{setBasicManufacturing(true)};check(g.availableModels("Кузов")==listOf(0,1));val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","29");remove("licensedStart")};val h=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(!h.licensedStart&&h.starterBlueprints==listOf(0,1)&&h.cash==g.cash&&h.availableModels("Платформа")==listOf(0));check(runCatching{h.blueprintModels(2)}.isFailure)
    }
    println("$passed/5 Licensed start PASS")
}
