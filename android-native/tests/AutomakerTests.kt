package org.tycoon2.nativegame

fun automakerTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS automakers: $name")}
    fun game()=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true)
    test("independent wallets and paid research"){
        val g=game();val initial=g.cash;g.enableAutonomousIndustry();g.enableAutonomousIndustry();check(g.cash==initial&&g.automakerReports().size==2);val before=g.automakerReports();g.advance();val after=g.automakerReports();check(after.zip(before).all{(a,b)->a.cash<b.cash&&a.researchCount==1&&a.researched==0&&a.models.isEmpty()});check(g.news.any{it.text.contains("Aster Motors: исследование")})
    }
    test("independent research release and finite competition"){
        val g=game();g.enableIndependentSuppliers();g.enableAutonomousIndustry();g.buyBody(0);g.create("Player Car","Автомобиль",listOf(0,0,0,0),6000,8);repeat(2){g.advance()};g.progress("Player Car");g.progress("Player Car");repeat(48){g.advance();check(g.retailTotal<=g.demandAt());for(f in g.automakerReports()){check(f.cash>=0&&f.models.all{HistoricalCatalog.compatible(it.models)});check(f.models.sumOf{g.automakerRetail(f.name,it.name)}<=f.capacity)}};val firms=g.automakerReports();check(firms.all{f->f.models.any{it.stage==3&&it.sold>0}});check(firms[0].models.first().models[0]==1&&firms[1].models.first().models[0]==0);check(firms.all{f->g.milestones.any{it.company==f.name&&it.stage=="commercial"}})
    }
    test("multiple model lines and feedback"){
        val g=game();g.enableAutonomousIndustry();repeat(72){g.advance()};val f=g.automakerReports();check(f.all{it.models.filter{p->p.stage==3}.map{p->p.models.first()}.distinct().size>=2});check(f.all{it.models.count{p->p.plan>0}<=2});check(f.any{it.models.size>2})
    }
    test("save in research and deterministic replay"){
        val g=game();g.enableIndependentSuppliers();g.enableAutonomousIndustry();repeat(3){g.advance()};val h=Game.decode(g.edition,g.encode());repeat(42){g.advance();h.advance();check(g.automakerReports()==h.automakerReports()&&g.cash==h.cash&&g.retailTotal==h.retailTotal&&g.news==h.news)};val j=Game.decode(g.edition,g.encode());check(j.automakerReports()==g.automakerReports())
    }
    test("v26 legacy mode and corrupt state rejected"){
        val g=game();repeat(10){g.advance()};val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","26")};val h=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(!h.autonomousIndustry&&h.cash==g.cash&&h.rivalProjects==g.rivalProjects);h.enableAutonomousIndustry();h.advance();val bad=java.util.Properties().apply{load(java.io.StringReader(h.encode()));setProperty("ai.0.k.0.due","-1")};check(runCatching{Game.decode(h.edition,java.io.StringWriter().also{bad.store(it,null)}.toString())}.isFailure)
    }
    test("commercial decisions follow sales and inventory rather than player progress"){
        val weak=AutomakerCommercialPolicy.decide(7000,4000,20,1,8,24)
        check(weak.price==6650&&weak.plan==0)
        val one=AutomakerCommercialPolicy.decide(7000,4000,1,1,8,24)
        check(one.price==7000&&one.plan==8)
        val strong=AutomakerCommercialPolicy.decide(7000,4000,0,20,8,24)
        check(strong.price==7050&&strong.plan==24)
        val clearance=AutomakerCommercialPolicy.decide(7000,4000,5,0,8,24,true)
        check(clearance.price==6650&&clearance.plan==0)
        check(AutomakerCommercialPolicy.decide(4201,4000,100,0,8,24).price==4200)
        check(AutomakerCommercialPolicy.decide(4100,4000,100,0,8,24).price==4100)
    }
    test("adaptive competitors operate without any player product and replay after save"){
        val g=game();g.enableAutonomousIndustry();g.enableIndependentSuppliers();g.enableInternationalMarkets();g.enableCompetitivePricing()
        repeat(30){g.advance()}
        val h=Game.decode(g.edition,g.encode());var changes=0
        repeat(24){
            val before=g.automakerReports().flatMap{f->f.models.map{(f.name to it.name) to it.price}}.toMap()
            g.advance();h.advance()
            check(g.automakerReports()==h.automakerReports()&&g.rivalProjects==h.rivalProjects&&g.news==h.news)
            check(g.projects.isEmpty()&&g.automakerReports().all{it.cash>=0})
            for(f in g.automakerReports())for(p in f.models){
                if(before[f.name to p.name]?.let{it!=p.price}==true)changes++
                check(p.plan in 0..f.capacity)
                if(p.stage==3&&f.models.last{it.stage==3&&it.models.first()==p.models.first()}.name!=p.name)check(p.plan==0)
            }
            check(g.marketCountries().all{g.worldRetail(it)<=g.marketDemand(it)})
        }
        check(g.automakerReports().any{f->f.models.any{it.sold>0}}&&changes>0)
        println("AUTOMAKER_ADAPTATION priceChanges=$changes playerModels=${g.projects.size}")
    }
    println("$passed/7 Automaker PASS")
}
