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
    test("wholesale spot and contract continue with all retail disabled"){
        val g=game();g.setRetailMarkets("Car",emptySet());g.setStockTarget("Car",20)
        repeat(3){g.advance()}
        val price=g.referencePrice;val before=g.projects.single().sold;val buyerBefore=g.boughtProduct(Game.RIVAL,"Car")
        g.offerSale("wholesale-spot","Car",2,price)
        g.proposeSale("wholesale-contract","Car",3,price,2)
        val restored=Game.decode(g.edition,g.encode())
        var delivered=0L
        repeat(3){
            val stock=g.finishedStock("Car");val oldSold=g.projects.single().sold;val cash=g.cash
            g.advance();restored.advance()
            check(g.retailLast("Car")==0&&g.marketSales(g.home)==0&&g.marketSales(Country.JP)==0)
            val sold=g.projects.single().sold-oldSold;delivered+=sold
            check(g.finishedStock("Car")+sold==stock+(g.modelProduced("Car")?:0))
            val report=g.operationsHistory.last();check(report.opening==cash&&report.closing==g.cash&&report.received>=sold*price)
            check(g.cash==restored.cash&&g.projects==restored.projects&&g.contracts()==restored.contracts()&&g.offers()==restored.offers())
        }
        check(g.offers().getValue("wholesale-spot").state=="accepted")
        check(g.contracts().getValue("wholesale-contract").state=="fulfilled")
        check(delivered==8L&&g.projects.single().sold==before+8&&g.boughtProduct(Game.RIVAL,"Car")==buyerBefore+8)
        println("WHOLESALE_ONLY_RESULT sold=$delivered revenue=${delivered*price} retail=${g.retailLast("Car")}")
    }
    test("public comparisons and country shares reconcile with actual retail"){
        val g=game();g.enableAutonomousIndustry();g.enableCompetitivePricing();repeat(18){g.advance()}
        val before=g.encode()
        for(c in g.marketCountries()){
            val shares=g.marketShare(c)
            check(shares.sumOf{it.units}==g.worldRetail(c))
            check((shares.firstOrNull{it.own}?.units?:0)==g.marketSales(c))
            check(shares.all{it.total==g.worldRetail(c)&&it.tenthsPercent?.let{v->v in 0..1000}!=false})
        }
        val rows=g.marketComparison(g.home,CustomerGroup.FAMILY)
        check(rows.isNotEmpty()&&rows.any{!it.own})
        check(rows.sumOf{it.worldRetail}==g.retailTotal)
        val mine=rows.single{it.own}
        check(mine.appeal==g.customerAppeal("Car",g.home).getValue(CustomerGroup.FAMILY))
        check(mine.fit==g.modelFit("Car",CustomerGroup.FAMILY).percent)
        val h=Game.decode(g.edition,before)
        check(h.marketComparison(g.home,CustomerGroup.FAMILY)==rows&&h.marketShare(g.home)==g.marketShare(g.home))
        check(g.cash==h.cash&&g.projects==h.projects)
        g.updateSeries("Car",1000000,10,null)
        check(g.marketComparison(g.home,CustomerGroup.FAMILY).single{it.own}.appeal<=mine.appeal)
    }
    test("buyer capacity is shared and commitments prevent excessive contracts"){
        // Legacy local market retains the capacity constraint without resale.
        val g=game(false);g.enableCompetitivePricing();g.setRetailMarkets("Car",emptySet());g.setStockTarget("Car",20)
        repeat(3){g.advance()}
        check(g.wholesaleRoom()==40)
        g.proposeSale("too-large","Car",20,1000,3)
        g.proposeSale("reasonable","Car",5,1000,3)
        g.advance()
        check(g.contracts().getValue("too-large").state=="rejected")
        check(g.contracts().getValue("reasonable").state=="active")
        check(g.wholesaleRoom()==25)
        check(Game.decode(g.edition,g.encode()).wholesaleRoom()==25)
        g.offerSale("too-much","Car",30,1000)
        repeat(3){g.advance()}
        check(g.offers().getValue("too-much").state=="rejected")
        check(g.contracts().getValue("reasonable").state=="fulfilled")
        check(g.boughtProduct(Game.RIVAL,"Car")==15&&g.wholesaleRoom()==25)
        g.offerSale("last-1","Car",10,1000);g.advance()
        check(g.offers().getValue("last-1").state=="accepted"&&g.wholesaleRoom()==15)
        g.offerSale("last-2","Car",10,1000);g.advance()
        check(g.offers().getValue("last-2").state=="accepted"&&g.wholesaleRoom()==5)
        g.offerSale("overflow","Car",6,1000);g.advance()
        check(g.offers().getValue("overflow").state=="rejected"&&g.wholesaleRoom()==5)
    }
    test("resale shares retail demand and renews wholesale need without double counting"){
        val g=game();g.enableCompetitivePricing();g.setRetailMarkets("Car",emptySet());g.setStockTarget("Car",20)
        repeat(3){g.advance()}
        val initial=g.projects.single().sold;val initialBuyer=g.boughtProduct(Game.RIVAL,"Car")
        val price=g.referencePrice;var delivered=0L;var resold=0L
        repeat(12){i->
            if(g.projects.single().stock>=5&&g.wholesaleRoom()>=5)g.offerSale("cycle-$i","Car",5,price)
            val prev=g.projects.single().sold
            val copy=Game.decode(g.edition,g.encode())
            g.advance();copy.advance()
            val n=g.projects.single().sold-prev;delivered+=n;resold+=g.wholesaleResoldLast("Car")
            check(g.retailLast("Car")==0&&g.marketSales(g.home)==0)
            check(g.boughtProduct(Game.RIVAL,"Car").toLong()==initialBuyer+delivered-resold)
            check(g.marketParticipants(g.home).getOrDefault(Game.RIVAL,0)>=g.wholesaleResoldLast("Car"))
            check(g.worldRetail(g.home)<=g.marketDemand(g.home)&&g.retailTotal==g.marketCountries().sumOf{g.worldRetail(it)})
            check(g.operationsHistory.last().received>=n*price)
            check(copy.projects==g.projects&&copy.cash==g.cash&&copy.wholesaleResoldLast("Car")==g.wholesaleResoldLast("Car"))
            check(copy.boughtProduct(Game.RIVAL,"Car")==g.boughtProduct(Game.RIVAL,"Car"))
            val h=Game.decode(g.edition,g.encode())
            check(h.wholesaleResoldLast("Car")==g.wholesaleResoldLast("Car")&&h.retailTotal==g.retailTotal&&h.marketShare(g.home)==g.marketShare(g.home))
        }
        check(delivered>40&&resold>0&&g.projects.single().sold==initial+delivered)
        println("WHOLESALE_RESALE delivered=$delivered resold=$resold room=${g.wholesaleRoom()}")
    }
    test("dated public reviews preserve historical prices and model identity"){
        val g=game();g.enableAutonomousIndustry();repeat(18){g.advance()}
        val rows=g.publicReviews()
        val own=g.publicReviews(true,"Car")
        check(own.isNotEmpty()&&own.all{it.own&&it.model=="Car"&&it.company==g.owner})
        check(rows.zipWithNext().all{(a,b)->a.assessment.month>=b.assessment.month})
        check(g.publicReviews(false).all{!it.own})
        check(g.publicReviews(true,"Missing").isEmpty())
        check(Game.decode(g.edition,g.encode()).publicReviews()==rows)
        val old=own.first().assessment
        g.updateSeries("Car",1000000,10,null)
        check(g.publicReviews(true,"Car").first().assessment==old)
        check(g.publicReviews()==rows)
    }
    test("public search combines stable sale and review records without private research"){
        val g=game();g.enableAutonomousIndustry();repeat(18){g.advance()}
        val all=g.publicPublications()
        check(all.isNotEmpty()&&all.map{it.id}.distinct().size==all.size)
        check(all.zipWithNext().all{(a,b)->a.month>=b.month})
        val car=g.publicPublications("  mArKeTs   cAr  ")
        check(car.isNotEmpty()&&car.all{it.own&&it.model=="Car"})
        check(car.count{it.kind==PublicationKind.COMMERCIAL}==1)
        check(g.publicPublications("Car",PublicationKind.REVIEW).all{it.review!=null})
        check(g.publicPublications("несуществующий запрос").isEmpty())
        check(all.none{it.kind==PublicationKind.COMMERCIAL&&it.review!=null})
        check(Game.decode(g.edition,g.encode()).publicPublications()==all)
        val old=car.first();g.updateSeries("Car",1000000,10,null)
        check(g.publicPublications("Markets Car").first()==old)
    }
    println("$passed/10 Model markets PASS")
}
