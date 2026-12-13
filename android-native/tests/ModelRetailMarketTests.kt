package org.tycoon2.nativegame

fun modelRetailMarketTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS model markets: $name")}
    fun game(world:Boolean=true)=Game(Edition.automotive,"Markets",1980,true,Country.DE,true,true,true,true).apply{
        setBasicManufacturing(true);enableIndependentSuppliers();if(world)enableInternationalMarkets()
        create("Car","Автомобиль",blueprintModels(0),referencePrice,10,gear=RunningGear())
        repeat(2){advance()};launchBasic("Car");buildFacility("Japan dealer",FacilityKind.DEALER,Country.JP);repeat(2){advance()}
    }
    test("specific export market and home stock stay independent"){
        val g=game();g.setRetailMarkets("Car",setOf(Country.JP))
        val oldHome=g.marketStock("Car",g.home);var sold=0
        repeat(12){g.advance();check(g.marketSales(g.home)==0&&g.marketStock("Car",g.home)==oldHome);sold+=g.marketSales(Country.JP)}
        check(sold>0)
    }
    test("empty markets conserve stock in old market mode too"){
        for(world in listOf(false,true)){
            val g=game(world);g.setRetailMarkets("Car",emptySet())
            val before=g.projects.single().sold;val stock=g.finishedStock("Car");var output=0L
            repeat(3){g.advance();output+=(g.modelProduced("Car")?:0).toLong();check(g.retailLast("Car")==0)}
            check(g.projects.single().sold==before&&g.finishedStock("Car")==stock+output)
        }
    }
    test("choice is model specific and deterministic through restore"){
        val g=game();g.create("Other","Автомобиль",g.blueprintModels(0),g.referencePrice,0,gear=RunningGear())
        g.setRetailMarkets("Car",emptySet());val copy=Game.decode(g.edition,g.encode())
        check(copy.retailMarketsFor("Car")==emptySet<Country>()&&copy.retailMarketsFor("Other")==null)
        repeat(3){g.advance();copy.advance();check(g.cash==copy.cash&&g.projects==copy.projects&&g.finishedStock("Car")==copy.finishedStock("Car"))}
        g.setRetailMarkets("Car",null);check(g.retailMarketsFor("Car")==null&&g.retailMarketEnabled("Car",g.home))
    }
    test("invalid model or market selection leaves policy unchanged"){
        val g=game();g.setRetailMarkets("Car",setOf(g.home))
        check(runCatching{g.setRetailMarkets("Car",setOf(Country.LOCAL))}.isFailure)
        check(runCatching{g.setRetailMarkets("Missing",emptySet())}.isFailure)
        check(g.retailMarketsFor("Car")==setOf(g.home))
    }
    println("$passed/4 Model markets PASS")
}
