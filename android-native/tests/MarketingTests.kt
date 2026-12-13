package org.tycoon2.nativegame

fun marketingTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS marketing: $name")}
    fun game()=Game(Edition.automotive,"Marketing",1980,true,Country.DE,true,true,true,true).apply{
        setBasicManufacturing(true);enableIndependentSuppliers();enableInternationalMarkets()
        create("Car","Автомобиль",blueprintModels(0),referencePrice,10,gear=RunningGear())
        repeat(2){advance()};launchBasic("Car")
    }
    test("payment once and audience specific visibility"){
        val g=game();val before=g.cash;g.startMarketing("Car",g.home,CustomerGroup.FAMILY,1000,2)
        check(g.cash==before-1000&&g.marketingLift("Car",g.home,CustomerGroup.FAMILY)==0)
        g.advance()
        check(g.marketingLift("Car",g.home,CustomerGroup.FAMILY) in 1..40)
        check(g.marketingLift("Car",g.home,CustomerGroup.ECONOMY)==0&&g.marketingLift("Car",Country.JP,CustomerGroup.FAMILY)==0)
        g.advance();check(g.marketingLift("Car",g.home,CustomerGroup.FAMILY)>0)
        g.advance();check(g.campaigns("Car").isEmpty()&&g.marketingLift("Car",g.home,CustomerGroup.FAMILY)==0)
    }
    test("invalid duplicate and no retail cannot spend"){
        val g=game();val before=g.cash
        check(runCatching{g.startMarketing("Car",Country.JP,CustomerGroup.FAMILY,1000,2)}.isFailure)
        check(runCatching{g.startMarketing("Car",g.home,CustomerGroup.FAMILY,before+1,2)}.isFailure)
        check(g.cash==before)
        g.startMarketing("Car",g.home,CustomerGroup.FAMILY,1000,2);val after=g.cash
        check(runCatching{g.startMarketing("Car",g.home,CustomerGroup.FAMILY,1000,2)}.isFailure)
        check(g.cash==after)
        g.setRetailMarkets("Car",emptySet());g.advance()
        check(g.retailLast("Car")==0&&g.marketingLift("Car",g.home,CustomerGroup.FAMILY)==0)
    }
    test("deterministic save and old save"){
        val g=game();check(Game.decode(g.edition,g.encode()).campaigns("Car").isEmpty())
        g.startMarketing("Car",g.home,CustomerGroup.FAMILY,1000,3)
        val copy=Game.decode(g.edition,g.encode());check(copy.campaigns("Car")==g.campaigns("Car")&&copy.cash==g.cash)
        repeat(4){g.advance();copy.advance();check(g.cash==copy.cash&&g.projects==copy.projects&&g.campaigns("Car")==copy.campaigns("Car"))}
    }
    test("visibility competes without exceeding existing demand and ceilings"){
        val group=CustomerGroup.FAMILY;val limits=mapOf("A" to 10,"B" to 10);val demand=mapOf(group to 9)
        fun sell(weight:Int)=CustomerMarket.allocate(demand,listOf(CustomerOffer("a","A",10,mapOf(group to weight),mapOf(group to 5)),CustomerOffer("b","B",10,mapOf(group to 50),mapOf(group to 10))),limits,0)
        val base=sell(50);val promoted=sell(70)
        check(promoted.getValue("a")>=base.getValue("a")&&promoted.getValue("a")<=5&&promoted.values.sum()==9)
    }
    test("observed group sales reconcile with retail and survive campaign end"){
        val g=game()
        for(group in CustomerGroup.entries)g.startMarketing("Car",g.home,group,1,1)
        g.advance()
        val rows=g.campaignHistory("Car")
        check(rows.size==4&&rows.all{it.observedMonths==1})
        check(rows.sumOf{it.audienceSales}==g.retailLast("Car").toLong())
        check(rows.sumOf{it.audienceRevenue}==g.retailLast("Car").toLong()*g.projects.single().price)
        g.advance();check(g.campaigns("Car").isEmpty()&&g.campaignHistory("Car")==rows)
        val restored=Game.decode(g.edition,g.encode());check(restored.campaignHistory("Car")==rows)
    }
    test("disabled market and repeated nonoverlapping campaign history"){
        val g=game();g.startMarketing("Car",g.home,CustomerGroup.FAMILY,1,1)
        g.setRetailMarkets("Car",emptySet());g.advance()
        check(g.campaignHistory("Car").single().let{it.observedMonths==1&&it.audienceSales==0L&&it.audienceRevenue==0L})
        g.setRetailMarkets("Car",null);g.startMarketing("Car",g.home,CustomerGroup.FAMILY,1,1)
        val copy=Game.decode(g.edition,g.encode());check(copy.campaignHistory("Car")==g.campaignHistory("Car"))
        g.advance();copy.advance();check(g.campaignHistory("Car")==copy.campaignHistory("Car")&&g.campaignHistory("Car").size==2)
    }
    test("v47 campaign migrates without inventing prior sales"){
        val g=game();g.startMarketing("Car",g.home,CustomerGroup.FAMILY,1000,3);g.advance()
        val old=g.encode().replace("version=48","version=47").lineSequence().filterNot{it.startsWith("ad.0.observed=")||it.startsWith("ad.0.sales=")||it.startsWith("ad.0.revenue=")}.joinToString("\n")
        val copy=Game.decode(g.edition,old)
        check(copy.campaignHistory("Car").single().let{it.observedMonths==0&&it.audienceSales==0L&&it.audienceRevenue==0L})
        copy.advance();check(copy.campaignHistory("Car").single().observedMonths==1)
    }
    println("$passed/7 Marketing PASS")
}
