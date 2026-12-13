package org.tycoon2.nativegame
fun operatingPlannerTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS operating planner: $name")}
    fun game()=Game(Edition.automotive,"Planner",1980,true,Country.DE,true,true,true,true).apply{
        setBasicManufacturing(true);enableCompetitivePricing();create("Car","Автомобиль",DesignerGuide.defaults(this,0),5500,10,gear=RunningGear());repeat(2){advance()};launchBasic("Car")
    }
    test("stock and batch restrict preview without changing actual settings"){
        val g=game();g.configureSeries("Car",5500,10,null,0);g.advance()
        val cash=g.cash;val stock=g.finishedStock("Car");val before=g.projects
        val a=OperatingPlanner.preview(g,"Car",6000,10,8,2,(stock+3).toInt())
        check(a.potentialOutput==3&&a.localSalesLimit==2&&a.stock==stock)
        check(a.scenarios.map{it.sold}==listOf(0,1,2))
        check(a.scenario(2).cashAfterNewOutput==12000-200-a.productionCost)
        check(g.cash==cash&&g.projects==before&&g.retailLimit("Car")==0&&g.stockTarget("Car")==null)
        val z=OperatingPlanner.preview(g,"Car",6000,10,8,null,0)
        check(z.potentialOutput==0&&z.cashRecoverySales==0L&&z.scenarios.single().sold==0)
    }
    test("cash recovery and poor sales are calculated, not guaranteed"){
        val g=game();val a=OperatingPlanner.preview(g,"Car",5500,10,null,null,null)
        check(a.potentialOutput==10&&a.localSalesLimit==10&&a.knownFacilityOverhead==800L)
        val recovery=checkNotNull(a.cashRecoverySales)
        check(recovery==(a.productionCost+5399)/5400)
        check(a.scenario(0).cashAfterNewOutput==-a.productionCost)
        val bad=OperatingPlanner.preview(g,"Car",100,10,null,null,null)
        check(bad.cashRecoverySales==null&&bad.scenario(10).cashAfterNewOutput<0)
    }
    test("facility staff and costs reflect current network and save replay"){
        val g=game();g.buildFacility("Dealer",FacilityKind.DEALER,Country.DE);repeat(2){g.advance()}
        g.configureStaff("Dealer",4)
        val a=OperatingPlanner.preview(g,"Car",7000,10,null,5,20)
        check(a.knownFacilityOverhead==800L+g.facilityProjects.single().runningCost&&a.localSalesLimit<=5)
        val h=Game.decode(g.edition,g.encode())
        check(OperatingPlanner.preview(h,"Car",7000,10,null,5,20)==a)
    }
    println("$passed/3 Operating planner PASS")
}
