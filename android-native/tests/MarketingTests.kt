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
    println("$passed/4 Marketing PASS")
}
