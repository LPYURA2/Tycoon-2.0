package org.tycoon2.nativegame
fun customerMarketTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS customer market: $name")}
    test("finite demand and country differences"){for(c in Country.entries)for(n in 0..100)check(CustomerMarket.demand(n,c,0).values.sum()==n);check(CustomerMarket.demand(100,Country.JP,0)!=CustomerMarket.demand(100,Country.US,0));check(CustomerMarket.demand(100,Country.JP,0)!=CustomerMarket.demand(100,Country.JP,360))}
    test("different engineering choices favour different customers"){val economy=VehicleEstimate(1000,78,55,80,60,65,55,85);val sport=VehicleEstimate(1200,240,88,55,87,120,95,50);check(CustomerMarket.appeal(CustomerGroup.ECONOMY,1,economy,70,6000,7000)>CustomerMarket.appeal(CustomerGroup.ECONOMY,3,sport,85,10000,7000));check(CustomerMarket.appeal(CustomerGroup.SPORT,3,sport,85,10000,7000)>CustomerMarket.appeal(CustomerGroup.SPORT,1,economy,70,6000,7000))}
    test("shared company capacity and physical stock"){val groups=CustomerGroup.entries.associateWith{20};val weights=CustomerGroup.entries.associateWith{100};val offers=listOf(CustomerOffer("a","A",3,weights,groups),CustomerOffer("b","A",20,weights,groups),CustomerOffer("c","B",5,weights,groups));val out=CustomerMarket.allocate(groups,offers,mapOf("A" to 7,"B" to 10),0);check(out.getValue("a")<=3&&out.getValue("a")+out.getValue("b")==7&&out.getValue("c")==5&&out.values.sum()==12)}
    test("actual campaigns use finite market and replay"){val g=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true,true);g.setBasicManufacturing(true);g.enableIndependentSuppliers();g.enableAutonomousIndustry();g.enableCustomerMarkets();g.create("Car","Автомобиль",g.blueprintModels(1),g.referencePrice,10,gear=RunningGear());repeat(2){g.advance()};g.launchBasic("Car");g.configureSeries("Car",g.referencePrice,10,null,4);repeat(24){g.advance();check(g.retailTotal<=g.demandAt()&&g.retailLast("Car")<=4)};check(g.projects.single().sold>0);val h=Game.decode(g.edition,g.encode());check(h.customerMarkets&&h.customerAppeal("Car",Country.DE)==g.customerAppeal("Car",Country.DE));repeat(12){g.advance();h.advance();check(g.cash==h.cash&&g.projects==h.projects&&g.retailTotal==h.retailTotal)}}
    test("migration keeps previous rules"){val g=Game(Edition.automotive,"Old",1980,true,Country.DE,true,true,true);val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","30");remove("customerMarkets")};val h=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(!h.customerMarkets&&h.cash==g.cash);h.enableCustomerMarkets();check(h.customerMarkets&&h.cash==g.cash)}
    test("price affects every group without erasing premium positioning"){
        for(group in CustomerGroup.entries){
            val cheap=CustomerMarket.priceAdjustedAppeal(group,75,5000,7000)
            val expensive=CustomerMarket.priceAdjustedAppeal(group,75,20000,7000)
            check(cheap>expensive&&expensive in 1..100)
        }
        check(CustomerMarket.priceAdjustedAppeal(CustomerGroup.COMFORT,90,10000,7000)>CustomerMarket.priceAdjustedAppeal(CustomerGroup.ECONOMY,90,10000,7000))
        check(CustomerMarket.priceAdjustedAppeal(CustomerGroup.SPORT,90,10000,7000)>CustomerMarket.priceAdjustedAppeal(CustomerGroup.SPORT,50,10000,7000))
    }
    test("competitive pricing preview is read only and saves preserve rule"){
        val g=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true,true,true)
        g.setBasicManufacturing(true);g.enableInternationalMarkets();g.enableCompetitivePricing()
        g.create("Car","Автомобиль",g.blueprintModels(1),6000,10,gear=RunningGear());repeat(2){g.advance()};g.launchBasic("Car")
        val original=g.projects;val cash=g.cash
        val a=g.customerAppeal("Car",g.home,5000);val z=g.customerAppeal("Car",g.home,20000)
        check(CustomerGroup.entries.all{a.getValue(it)>z.getValue(it)}&&g.projects==original&&g.cash==cash)
        val h=Game.decode(g.edition,g.encode());check(h.competitivePricing&&h.customerAppeal("Car",h.home)==g.customerAppeal("Car",g.home))
        repeat(24){g.advance();h.advance();check(g.cash==h.cash&&g.projects==h.projects&&g.worldRetail(g.home)<=g.marketDemand(g.home))}
        val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","41");remove("competitivePricing")}
        val old=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString())
        check(!old.competitivePricing&&old.lifecycleMarkets&&old.cash==g.cash&&old.projects==g.projects)
    }
    test("actual buyers respond to price and retain finite demand"){
        fun run(price:Int):Game{
            val g=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true,true,true)
            g.setBasicManufacturing(true);g.enableInternationalMarkets();g.enableCompetitivePricing()
            g.create("Car","Автомобиль",g.blueprintModels(1),price,10,gear=RunningGear());repeat(2){g.advance()};g.launchBasic("Car");g.setStockTarget("Car",20)
            repeat(36){g.advance();check(g.worldRetail(g.home)<=g.marketDemand(g.home)&&g.finishedStock("Car")<=20)}
            return g
        }
        val affordable=run(5500);val expensive=run(25000)
        check(affordable.projects.single().sold>expensive.projects.single().sold)
        println("PRICE_COMPARISON affordableSold=${affordable.projects.single().sold} expensiveSold=${expensive.projects.single().sold}")
    }
    println("$passed/8 Customer market PASS")
}
