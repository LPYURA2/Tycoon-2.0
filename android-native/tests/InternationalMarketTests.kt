package org.tycoon2.nativegame

fun internationalMarketTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS world market: $name")}
    fun game(home:Country=Country.RU)=Game(Edition.automotive,"Player",1980,true,home,true,true,true).apply{setBasicManufacturing(true);enableIndependentSuppliers();enableAutonomousIndustry()}
    fun player(g:Game){g.create("Car","Автомобиль",g.blueprintModels(1),g.referencePrice,10,gear=RunningGear());repeat(2){g.advance()};g.launchBasic("Car")}
    fun invariants(g:Game){val countries=Country.playable(g.month);check(countries.sumOf{g.worldRetail(it)}==g.retailTotal);for(c in countries){check(g.worldRetail(c)<=g.marketDemand(c));check((g.marketParticipants(c)[g.owner]?:0)==g.marketSales(c));check(g.marketSales(c)<=g.marketCapacity(c))}}
    test("rivals have their own home markets and finite local demand"){
        val g=game();g.enableInternationalMarkets();repeat(60){g.advance();invariants(g)};check(g.automakerReports().all{it.models.any{p->p.sold>0}});check(g.automakerReports().all{g.marketParticipants(it.country).containsKey(it.name)});check(g.automakerReports().all{g.automakerNetwork(it.name)!=null});check(g.news.any{it.text.contains("открытие сети")})
    }
    test("player and competitors share country demand, retail limit spans markets"){
        val g=game();g.enableInternationalMarkets();player(g);g.buildFacility("Japan dealer",FacilityKind.DEALER,Country.JP);g.configureSeries("Car",g.referencePrice,10,null,7);var exported=0;var contested=false;repeat(48){g.advance();invariants(g);check(g.retailLast("Car")<=7);exported+=g.marketSales(Country.JP);if(g.marketParticipants(Country.JP).values.count{it>0}>1)contested=true};check(exported>0&&contested)
    }
    test("activation preserves all old showroom stock and money"){
        val g=game();repeat(36){g.advance()};val firms=g.automakerReports();val before=g.cash;val stocks=firms.flatMap{f->f.models.filter{it.stage==3}.map{p->g.automakerMarketStock(f.name,p.name,g.home)}};g.enableInternationalMarkets();check(g.cash==before&&g.automakerReports()==firms);check(firms.flatMap{f->f.models.filter{it.stage==3}.map{p->g.automakerMarketStock(f.name,p.name,g.home)}}==stocks);g.advance();invariants(g)
    }
    test("save before and after foreign expansion, deterministic replay"){
        val g=game(Country.DE);g.enableInternationalMarkets();player(g);repeat(25){g.advance()};val h=Game.decode(g.edition,g.encode());repeat(80){g.advance();h.advance();invariants(g);check(g.cash==h.cash&&g.automakerReports()==h.automakerReports()&&Country.playable(g.month).all{g.marketParticipants(it)==h.marketParticipants(it)})};val j=Game.decode(g.edition,g.encode());check(g.automakerReports()==j.automakerReports());check(g.automakerReports().all{g.automakerNetwork(it.name)==j.automakerNetwork(it.name)})
    }
    test("v31 keeps old rules; corrupt country totals rejected"){
        val g=game();g.enableCustomerMarkets();repeat(12){g.advance()};val props=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","31")};val decode={Game.decode(g.edition,java.io.StringWriter().also{props.store(it,null)}.toString())};val old=decode();check(!old.internationalMarkets&&old.cash==g.cash&&old.automakerReports()==g.automakerReports());old.enableInternationalMarkets();repeat(20){old.advance()};props.clear();props.load(java.io.StringReader(old.encode()));props.setProperty("ws.0.units","1000000");check(runCatching{decode()}.isFailure)
    }
    println("$passed/5 World market PASS")
}
