package org.tycoon2.nativegame

/** Scripted management campaigns: exercise the economy, not a claim of human enjoyment or optimal balance. */
fun strategyCampaignTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS strategy: $name")}
    fun game(home:Country=Country.DE)=Game(Edition.automotive,"Strategy",1980,true,home,true,true,true,true).apply{
        setBasicManufacturing(true);enableIndependentSuppliers();enableAutonomousIndustry();enableInternationalMarkets();enableLifecycleMarkets();setAutomaticDealerSupply(true)
    }
    fun launch(g:Game,body:Int,price:Int,plan:Int){
        g.create("First","Автомобиль",g.blueprintModels(body),price,plan,gear=RunningGear())
        repeat(2){g.advance()};g.launchBasic("First")
    }
    fun verify(g:Game,opening:Long,stock:Long,sold:Long){
        val report=g.operationsHistory.last();val p=g.projects.single()
        check(report.month==g.month&&report.opening==opening&&report.closing==g.cash&&report.opening+report.received-report.spent==report.closing)
        check(g.cash>=0&&g.finishedStock(p.name)>=0)
        check(g.finishedStock(p.name)+p.sold==stock+sold+report.made){"Vehicle conservation failed at month ${g.month}"}
        check(report.stock==g.finishedStock(p.name)&&report.sold==p.lastSold.toLong()&&report.made==(g.modelProduced(p.name)?:0))
        check(g.assemblySites.sumOf{g.siteOutput(it.name)?:0}==report.made&&report.made<=g.staffedAssemblyCapacity)
        check(g.marketCountries().sumOf{g.worldRetail(it)}==g.retailTotal)
        for(c in g.marketCountries()){check(g.worldRetail(c)<=g.marketDemand(c));check(g.marketSales(c)<=g.marketCapacity(c))}
        check(g.operationsHistory.size<=12)
    }
    fun tick(g:Game){
        val p=g.projects.single();val opening=g.cash;val stock=g.finishedStock(p.name);val sold=p.sold
        g.advance();verify(g,opening,stock,sold)
    }
    fun restored(g:Game):Game{
        val h=Game.decode(g.edition,g.encode())
        check(h.month==g.month&&h.cash==g.cash&&h.projects==g.projects&&h.facilityProjects==g.facilityProjects)
        check(h.operationsHistory==g.operationsHistory&&h.inTransit==g.inTransit&&h.dealerInTransit==g.dealerInTransit)
        check(h.automakerReports()==g.automakerReports()&&h.worldEvents()==g.worldEvents())
        check(h.finishedStock("First")==g.finishedStock("First"))
        return h
    }
    fun report(g:Game,strategy:String,produced:Long,lowestCash:Long,foreign:Long=0){
        println("STRATEGY_RESULT name=$strategy month=${g.month} cash=${g.cash} minCash=$lowestCash produced=$produced sold=${g.projects.single().sold} stock=${g.finishedStock("First")} foreignSales=$foreign facilities=${g.facilityProjects.size} events=${g.worldEvents().size}")
    }
    test("60 months single affordable model, stock discipline and cash reconciliation"){
        val g=game();launch(g,1,5500,10);g.setStockTarget("First",20)
        var made=0L;var low=g.cash
        while(g.month<60){tick(g);made+=g.operationsHistory.last().made;low=minOf(low,g.cash);check(g.finishedStock("First")<=20);if(g.month%12==0)restored(g)}
        check(g.projects.single().sold>0&&made>0&&g.projects.size==1)
        report(g,"affordable",made,low)
    }
    test("120 months low-volume price strategy with adaptation and paid research"){
        val g=game();launch(g,2,7600,4);g.setStockTarget("First",12)
        var made=0L;var low=g.cash;var price=7600
        while(g.month<120){
            if(g.month==12&&g.cash>=20000)g.study("Двигатель",0)
            if(g.month%6==0){
                val p=g.projects.single()
                price=if(g.finishedStock(p.name)>=8)maxOf(5000,price-200)else if(p.lastSold>=4)minOf(9000,price+100)else price
                g.updateSeries("First",price,4,null)
            }
            tick(g);made+=g.operationsHistory.last().made;low=minOf(low,g.cash)
            if(g.month%24==0)restored(g)
        }
        check(g.projects.single().sold>0&&g.projects.size==1)
        report(g,"low_volume_adaptive",made,low)
    }
    test("360 months regional expansion, direct freight, modernization and historical crisis"){
        var g=game();launch(g,1,6500,10);g.setStockTarget("First",20)
        var made=0L;var low=g.cash;var foreign=0L;var cargoSeen=false;var regionalMade=0L;var usSales=0L;var jpSales=0L
        while(g.month<360){
            if(g.month>=24&&g.facilityProjects.isEmpty()&&g.cash>=120000){
                g.buildFacility("US Plant",FacilityKind.ASSEMBLY,Country.US)
                g.buildFacility("US Dealer",FacilityKind.DEALER,Country.US)
                g.buildFacility("JP Dealer",FacilityKind.DEALER,Country.JP)
                low=minOf(low,g.cash)
            }
            val plant=g.facilityProjects.firstOrNull{it.name=="US Plant"&&it.due<=g.month}
            if(plant!=null&&!g.regionalLogistics){
                // Deliberate export strategy: keep a smaller US retail channel and export surplus.
                // With full local capacity (20) and plan 8, local-first dispatch can legitimately consume every car.
                g.configureStaff("US Dealer",4)
                g.enableRegionalLogistics();g.assignSite("First",plant.name);g.setAutoLogistics(true);g.setDirectDealerSupply(true);g.setInternationalDealerSupply(true)
                g.updateSeries("First",7400,8,null);g.setStockTarget("First",24)
            }
            if(plant!=null&&g.cash>=60000){
                if(!plant.trained&&plant.trainingDue==null)g.trainFacility(plant.name)
                if(!plant.modernized&&plant.modernizationDue==null&&g.cash>=60000)g.modernizeFacility(plant.name)
            }
            if(g.month%12==0&&plant!=null){
                val price=if(g.finishedStock("First")>=18)6500 else 7400
                g.updateSeries("First",price,8,null)
            }
            low=minOf(low,g.cash);tick(g);made+=g.operationsHistory.last().made;low=minOf(low,g.cash)
            usSales+=g.marketSales(Country.US);jpSales+=g.marketSales(Country.JP);foreign=usSales+jpSales
            regionalMade+=(g.siteOutput("US Plant")?:0)
            if(g.dealerInTransit.isNotEmpty())cargoSeen=true
            if(g.month in listOf(60,120,129,144,180,240,300,345,360))g=restored(g)
        }
        println("STRATEGY_COVERAGE regional=${g.regionalLogistics} regionalMade=$regionalMade usSales=$usSales jpSales=$jpSales directCargoSeen=$cargoSeen cash=${g.cash} stock=${g.finishedStock("First")} facilities=${g.facilityProjects}")
        check(g.regionalLogistics){"Regional logistics never activated"}
        check(regionalMade>0){"No regional production"}
        check(foreign>0){"No foreign retail sales"}
        check(cargoSeen){"No direct international cargo"}
        check(usSales>0&&jpSales>0){"Regional strategy must actually sell in both foreign markets"}
        check(g.worldEvents().any{it.id=="crisis"}&&g.projects.single().sold>0)
        report(g,"regional_network",made,low,foreign)
    }
    test("expensive unsold cars tie up cash; stock control and repricing restore trade"){
        val normal=game();normal.enableCompetitivePricing();launch(normal,1,5500,10)
        val costly=Game.decode(normal.edition,normal.encode())
        val base=normal.retailPotential("First",normal.home,5500)
        val expensive=normal.retailPotential("First",normal.home,1_000_000)
        check(base>0&&expensive==0)
        costly.updateSeries("First",1_000_000,10,null);costly.setStockTarget("First",20)
        repeat(6){tick(normal);tick(costly)}
        check(normal.projects.single().sold>0&&costly.projects.single().sold==0L)
        check(costly.finishedStock("First") in 1L..20L&&costly.cash<normal.cash)
        val before=costly.cash;costly.updateSeries("First",5500,0,null)
        repeat(6){tick(costly)}
        check(costly.projects.single().sold>0&&costly.finishedStock("First")==0L&&costly.cash>before)
        println("STRATEGY_PRICE_RISK basePotential=$base excessivePotential=$expensive recoveredSales=${costly.projects.single().sold} recoveredCash=${costly.cash}")
    }
    println("$passed/4 Strategy campaigns PASS")
}
