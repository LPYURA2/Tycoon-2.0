package org.tycoon2.nativegame
fun designerReadinessTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS designer readiness: $name")}
    fun game()=Game(Edition.automotive,"Readiness",1980,true,Country.DE,true,true,true,true).apply{setBasicManufacturing(true)}
    fun draft(g:Game)=VehicleDraft("Car",DesignerGuide.defaults(g,0),null,emptyMap(),RunningGear(),"5500","10","30",true,false,0,null)
    test("licence and incomplete fields have actionable locations without debiting money"){
        val g=game();val d=draft(g);val before=g.cash
        val a=DesignerReadiness.assess(g,d.copy(name="",price="",batch=""))
        check(!a.ready&&a.licenceCost==12000L&&a.issues.any{it.tab==0}&&a.issues.count{it.tab==5}==3&&g.cash==before)
        g.buyBody(0);val ready=DesignerReadiness.assess(g,d)
        check(ready.ready&&ready.projectCost==g.prototypeCost.toLong()&&ready.unitCost==g.designCost("Автомобиль",d.models,gear=d.gear))
        check(g.projects.isEmpty())
    }
    test("invalid combinations and wrong own component are caught before launch"){
        val g=game();g.buyBody(0);repeat(12){g.advance()}
        val d=draft(g).copy(models=listOf(0,0,4,0))
        check(DesignerReadiness.assess(g,d).issues.any{it.tab==1})
        val missing=draft(g).copy(components=mapOf("Двигатель" to "Missing"))
        check(DesignerReadiness.assess(g,missing).issues.any{it.tab==2})
        check(g.projects.isEmpty())
    }
    test("ready own component and duplicate name checks survive save"){
        val g=game();g.buyBody(0);g.study("Двигатель",0);repeat(2){g.advance()}
        val motor=EngineDesign();g.developEngine("Own",0,motor,1500,0);repeat(motor.months){g.advance()}
        val d=draft(g).copy(components=mapOf("Двигатель" to "Own"))
        check(DesignerReadiness.assess(g,d).ready)
        val h=Game.decode(g.edition,g.encode());check(DesignerReadiness.assess(h,d)==DesignerReadiness.assess(g,d))
        g.create("Car","Автомобиль",d.models,5500,10,selected=d.components,gear=d.gear)
        check(DesignerReadiness.assess(g,d).issues.any{it.tab==5})
    }
    println("$passed/3 Designer readiness PASS")
}
