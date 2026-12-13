package org.tycoon2.nativegame

fun designerComparisonTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS designer comparison: $name")}
    fun game()=Game(Edition.automotive,"Compare",1980,true,Country.DE,true,true,true,true).apply{setBasicManufacturing(true);buyBody(0)}
    fun draft(g:Game)=VehicleDraft("Car",DesignerGuide.defaults(g,0),null,emptyMap(),RunningGear(),"5500","10","30",true,false,0,null)
    test("stock choice compares exact car cost and new licence without mutation"){
        val g=game();val d=draft(g);val before=g.cash
        val candidate=DesignerComparison.candidate(g,d,"Кузов",1)
        val e=DesignerComparison.effect(g,candidate)
        check(e.compatible&&e.licence==g.bodyRightCost(1)&&e.cost==g.designCost("Автомобиль",candidate.models,gear=d.gear))
        check(candidate.models.drop(1)==d.models.drop(1)&&g.cash==before&&g.ownedBodies==setOf(0)&&g.projects.isEmpty())
    }
    test("heavy engine incompatibility is visible before choosing"){
        val g=game();repeat(12){g.advance()}
        val d=draft(g);val candidate=DesignerComparison.candidate(g,d,"Двигатель",4)
        val e=DesignerComparison.effect(g,candidate)
        check(!e.compatible&&e.cost==null&&e.estimate==null&&e.problem!!.isNotBlank())
        check(candidate.models[1]==d.models[1]&&candidate.models[3]==d.models[3])
    }
    test("own engine selected and standard restores source"){
        val g=game();g.study("Двигатель",0);repeat(2){g.advance()}
        val motor=EngineDesign();g.developEngine("Own",0,motor,1500,0);repeat(motor.months){g.advance()}
        val d=draft(g);val own=DesignerComparison.candidate(g,d,"Двигатель",0,line="Own")
        val e=DesignerComparison.effect(g,own)
        check(e.compatible&&e.estimate!!.power==motor.power&&e.cost==g.designCost("Автомобиль",own.models,selected=own.components,gear=own.gear))
        check(DesignerComparison.candidate(g,own,"Двигатель",0)==d)
    }
    println("$passed/3 Designer comparison PASS")
}
