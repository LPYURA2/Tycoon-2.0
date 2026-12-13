package org.tycoon2.nativegame

/** Full player progression under the same options as a new Automotive Empire campaign. */
fun automotiveJourneyTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS automotive journey: $name")}
    fun game()=Game(Edition.automotive,"Journey",1980,true,Country.DE,true,true,true,true).apply{
        enableIndependentSuppliers();enableAutonomousIndustry();setBasicManufacturing(true);enableInternationalMarkets();enableCompetitivePricing();setAutomaticDealerSupply(true)
    }
    fun tick(g:Game){
        val opening=g.cash
        val before=g.projects.filter{it.stage==3}.associate{it.name to (it.sold+g.finishedStock(it.name))}
        g.advance()
        val r=g.operationsHistory.last()
        check(r.opening==opening&&r.closing==g.cash&&r.opening+r.received-r.spent==r.closing&&g.cash>=0){"Cash mismatch at month ${g.month}"}
        check(r.made<=g.staffedAssemblyCapacity)
        for(p in g.projects.filter{it.stage==3}){
            check(p.sold+g.finishedStock(p.name)==before.getValue(p.name)+(g.modelProduced(p.name)?:0)){"Stock mismatch ${p.name}, month ${g.month}"}
        }
        check(g.marketCountries().all{g.worldRetail(it)<=g.marketDemand(it)})
    }
    fun restore(g:Game):Game{
        val h=SaveTransfer.decode(g.edition,SaveTransfer.encode(g.edition,g.encode(),0,false)).game
        check(h.cash==g.cash&&h.month==g.month&&h.projects==g.projects&&h.ownedBodies==g.ownedBodies&&h.componentLines==g.componentLines&&h.bodyProjects==g.bodyProjects&&h.vehicleDraft==g.vehicleDraft)
        check(h.operationsHistory==g.operationsHistory&&h.competitivePricing)
        return h
    }
    fun launch(g:Game,name:String){repeat(2){tick(g)};g.launchBasic(name)}
    test("licence to four own assemblies, two generations and 72 month campaign"){
        var g=game()
        val m=DesignerGuide.defaults(g,0);val fee=DesignerGuide.licence(g,0).price
        g.buyBody(0);check(g.cash==150000-fee&&DesignerGuide.licence(g,0).owned)
        check(g.roles("Автомобиль").none{DesignerProgress.read(g,it,0).canDesign})
        val before=g.cash;g.create("First","Автомобиль",m,5500,10,gear=RunningGear());check(g.cash==before-g.prototypeCost)
        launch(g,"First");g.setStockTarget("First",20)
        repeat(34){tick(g)}
        check(g.month==36&&g.projects.single().sold>0&&g.cash>150000)
        val firstSales=g.projects.single().sold;val initialInvestmentCash=g.cash
        val d=VehicleDraft("Second",m,null,emptyMap(),RunningGear(0,0,1),"6500","5","",false,false,2,"First")
        g.setVehicleDraft(d);g=restore(g)
        for(role in g.roles("Автомобиль"))g.study(role,0)
        check(g.roles("Автомобиль").none{DesignerProgress.read(g,it,0).canDesign})
        repeat(2){tick(g)}
        check(g.roles("Автомобиль").all{DesignerProgress.read(g,it,0).canDesign})
        val shape=VehicleVisual.stock(m[0],m[1]).copy(cabin=1)
        val engine=EngineDesign(bore=78)
        val transmission=TransmissionDesign(torqueLimit=220)
        val platform=PlatformDesign(shape.wheelbase,1,2)
        val invest=shape.developmentCost+engine.investment+transmission.investment+platform.investment
        val cash=g.cash
        g.developBody("Body II",shape)
        g.developEngine("Motor II",0,engine,4000,5)
        g.developTransmission("Gear II",0,transmission,2000,5)
        g.developPlatform("Platform II",0,platform,2000,5)
        check(g.cash==cash-invest&&g.vehicleDraft==d)
        check(g.roles("Автомобиль").all{DesignerProgress.read(g,it,0).pending.size==1})
        g=restore(g)
        val due=maxOf(g.bodyProjects.single().due,g.componentLines.maxOf{it.due})
        while(g.month<due)tick(g)
        check(g.roles("Автомобиль").all{DesignerProgress.read(g,it,0).ready.size==1})
        val selected=mapOf("Платформа" to "Platform II","Двигатель" to "Motor II","Трансмиссия" to "Gear II")
        val own=d.copy(body="Body II",components=selected,advanced=true)
        g.setVehicleDraft(own);g=restore(g);check(g.vehicleDraft==own)
        val estimate=g.estimateVehicle(m,own.body,own.gear,selected)
        check(estimate.power==engine.power&&estimate.ride>g.estimateVehicle(m,null,own.gear).ride)
        g.updateSeries("First",5500,5,null)
        val beforeSecond=g.cash
        g.create(own.name,"Автомобиль",m,own.price.toInt(),own.plan.toInt(),own.body,selected,own.gear,own.predecessor)
        check(g.cash==beforeSecond-g.prototypeCost&&g.ownedBodies==setOf(0))
        g.setVehicleDraft(null);launch(g,"Second");g.setStockTarget("Second",20)
        var newMade=0L
        while(g.month<72){
            tick(g);newMade+=g.modelProduced("Second")?:0
            if(g.month%12==0)g=restore(g)
        }
        val first=g.projects.first{it.name=="First"};val second=g.projects.first{it.name=="Second"}
        check(first.sold>firstSales&&second.sold>0&&newMade>0&&g.predecessor("Second")=="First")
        check(g.componentSelection("First").isEmpty()&&g.componentSelection("Second")==selected&&g.bodyFor("Second")?.shape==shape)
        check(g.vehicleEstimate("Second")==estimate&&g.vehicleDraft==null)
        println("JOURNEY_RESULT name=own_manufacturing month=${g.month} cash=${g.cash} preResearchCash=$initialInvestmentCash firstSold=${first.sold} secondSold=${second.sold} secondMade=$newMade ownCost=${g.designCost("Автомобиль",m,own.body,selected,own.gear)} investments=$invest")
    }
    test("supplier-only business is viable without mandatory research or new licence"){
        var g=game();val m=DesignerGuide.defaults(g,1);g.buyBody(1)
        g.create("Compact","Автомобиль",m,5500,10,gear=RunningGear());launch(g,"Compact");g.setStockTarget("Compact",20)
        repeat(18){tick(g)}
        val before=g.cash;g.create("Compact Plus","Автомобиль",m,6500,3,gear=RunningGear(1,1,1),predecessor="Compact")
        check(g.cash==before-g.prototypeCost)
        g.updateSeries("Compact",5500,7,null);launch(g,"Compact Plus");g.setStockTarget("Compact Plus",15)
        while(g.month<60){tick(g);if(g.month%12==0)g=restore(g)}
        check(g.projects.all{it.sold>0}&&g.ownedBodies==setOf(1)&&g.componentLines.isEmpty()&&g.bodyProjects.isEmpty()&&g.cash>150000)
        check(g.roles("Автомобиль").none{g.canDevelop(it,0)})
        println("JOURNEY_RESULT name=licensed_assembly month=${g.month} cash=${g.cash} sold=${g.projects.sumOf{it.sold}} models=${g.projects.size}")
    }
    println("$passed/2 Automotive journey PASS")
}
