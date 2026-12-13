package org.tycoon2.nativegame

fun engineeringRoadmapTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS engineering roadmap: $name")}
    fun game()=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true,true,true).apply{setBasicManufacturing(true)}
    test("research status distinguishes licence, prerequisites and completion"){
        val g=game()
        check(EngineeringRoadmap.research(g,"Кузов",1).status==StudyStatus.NEED_RIGHT)
        check(EngineeringRoadmap.research(g,"Двигатель",0).status==StudyStatus.AVAILABLE)
        g.study("Двигатель",0);check(EngineeringRoadmap.research(g,"Двигатель",0).status==StudyStatus.IN_PROGRESS)
        repeat(2){g.advance()}
        check(EngineeringRoadmap.research(g,"Двигатель",0).status==StudyStatus.MASTERED)
        repeat(16){g.advance()}
        check(EngineeringRoadmap.research(g,"Двигатель",1).status==StudyStatus.AVAILABLE)
        check(EngineeringRoadmap.research(g,"Трансмиссия",0).status==StudyStatus.AVAILABLE)
    }
    test("model comparisons use real engineering and omit incompatible families"){
        val g=game();g.create("Car","Автомобиль",g.blueprintModels(1),6000,0,gear=RunningGear());repeat(2){g.advance()};g.launchBasic("Car");repeat(34){g.advance()}
        val before=g.projects;val cash=g.cash;val options=EngineeringRoadmap.alternatives(g,"Car")
        check(options.isNotEmpty()&&options.all{HistoricalCatalog.compatible(it.models)})
        val engine=options.single{it.role=="Двигатель"&&it.model==1}
        check(engine.powerDelta>0&&engine.costDelta>0&&engine.consumptionDelta>0)
        check(options.none{it.role=="Двигатель"&&it.model>=4})
        check(g.projects==before&&g.cash==cash)
        check(EngineeringRoadmap.alternatives(Game.decode(g.edition,g.encode()),"Car")==options)
    }
    test("comparison does not overwrite existing model or unlock research"){
        val g=game();g.create("Car","Автомобиль",g.blueprintModels(1),6000,0,gear=RunningGear());repeat(18){g.advance()};g.launchBasic("Car")
        val p=g.projects.single();val alternative=EngineeringRoadmap.alternatives(g,"Car").single{it.role=="Двигатель"&&it.model==1}
        check(alternative.research.status==StudyStatus.NEED_BASE)
        check(!g.canDevelop("Двигатель",1)&&g.projects.single()==p)
        g.study("Двигатель",0);repeat(2){g.advance()}
        check(EngineeringRoadmap.alternatives(g,"Car").single{it.role=="Двигатель"&&it.model==1}.research.status==StudyStatus.AVAILABLE)
    }
    println("$passed/3 Engineering roadmap PASS")
}
