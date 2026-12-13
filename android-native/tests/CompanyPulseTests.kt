package org.tycoon2.nativegame

fun companyPulseTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS company pulse: $name")}
    val model=ModelPulse("Car",10,10,10,10,0,null,null,false)
    val report=OperatingMonth(1,10000,5000,4000,11000,10,10,10,0,10,10)
    fun snapshot(p:ModelPulse=model,r:OperatingMonth?=report,staffed:Int=10)=CompanySnapshot(1,listOf(p),r,10,staffed)
    fun focus(s:CompanySnapshot)=CompanyPulse.signals(s).map{it.focus}
    test("first project and prototype lead to real actions"){
        check(focus(CompanySnapshot(0,emptyList(),null,10,10))==listOf(CompanyFocus.DESIGN))
        check(focus(CompanySnapshot(1,emptyList(),null,10,10))==listOf(CompanyFocus.PROJECTS))
    }
    test("cash decline and stock accumulation are independent signals"){
        val r=report.copy(spent=6000,closing=9000)
        val s=snapshot(model.copy(sold=2,stock=8),r)
        check(focus(s).take(2)==listOf(CompanyFocus.FINANCE,CompanyFocus.STOCK))
    }
    test("paused retail and completed batch are not automatic failures"){
        check(focus(snapshot(model.copy(stock=5,retailLimit=0))).first()==CompanyFocus.SALES)
        check(focus(snapshot(model.copy(nextPlan=0,batchComplete=true))).first()==CompanyFocus.PRODUCTION)
    }
    test("staffing and target stock distinguish physical capacity from plan"){
        check(CompanyFocus.STAFF in focus(snapshot(model.copy(made=3,sold=3),staffed=3)))
        check(focus(snapshot(model.copy(stock=20,target=20,nextPlan=0))).first()==CompanyFocus.STOCK)
    }
    test("analysis is read only and works after save"){
        val g=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true,true,true)
        check(CompanyPulse.current(g).single().focus==CompanyFocus.DESIGN)
        g.setBasicManufacturing(true);g.create("Car","Автомобиль",g.blueprintModels(1),6000,10,gear=RunningGear());repeat(2){g.advance()};g.launchBasic("Car");g.advance()
        val cash=g.cash;val projects=g.projects;val reports=g.operationsHistory
        val signals=CompanyPulse.current(g);check(signals.isNotEmpty())
        check(g.cash==cash&&g.projects==projects&&g.operationsHistory==reports)
        check(CompanyPulse.current(Game.decode(g.edition,g.encode()))==signals)
    }
    println("$passed/5 Company pulse PASS")
}
