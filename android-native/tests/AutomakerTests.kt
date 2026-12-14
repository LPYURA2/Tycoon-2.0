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
    test("shared production plan preserves real capacity and excludes discontinued lines"){
        val requested=linkedMapOf("A" to 24,"B" to 24,"Old" to 0)
        val a=AutomakerCommercialPolicy.allocatePlans(requested,24,0)
        check(a==mapOf("A" to 12,"B" to 12,"Old" to 0))
        val first=AutomakerCommercialPolicy.allocatePlans(requested,1,0)
        val second=AutomakerCommercialPolicy.allocatePlans(requested,1,1)
        check(first.values.sum()==1&&second.values.sum()==1&&first!=second)
        check(AutomakerCommercialPolicy.allocatePlans(requested,0,1).values.all{it==0})
        check(AutomakerCommercialPolicy.allocatePlans(mapOf("A" to 2,"B" to 3),24,0)==mapOf("A" to 2,"B" to 3))
    }
    test("multi-model firms share paid assembly capacity through 120 months"){
        val g=game();g.enableIndependentSuppliers();g.enableAutonomousIndustry();g.enableInternationalMarkets();g.enableCompetitivePricing()
        var multi=0;var maxPlanned=0
        repeat(120){
            g.advance()
            for(f in g.automakerReports()){
                val live=f.models.filter{it.stage==3}
                val plan=live.sumOf{it.plan};check(plan<=f.capacity)
                check(f.cash>=0)
                if(live.count{it.plan>0}>=2)multi++
                maxPlanned=maxOf(maxPlanned,plan)
            }
            check(g.rivalProjects.filter{it.stage==3}.sumOf{it.plan}<=40)
            check(g.marketCountries().all{g.worldRetail(it)<=g.marketDemand(it)})
            if(g.month%12==0)check(Game.decode(g.edition,g.encode()).automakerReports()==g.automakerReports())
        }
        check(multi>0&&maxPlanned>0)
        println("AUTOMAKER_SHARED_CAPACITY months=120 multiModelMonths=$multi maxPlanned=$maxPlanned")
    }
    test("engine rights become real independent production royalties, survive withdrawn offer and save"){
        var g=game();g.enableIndependentSuppliers();g.enableCompetitivePricing();g.enableInternationalMarkets()
        g.study("Двигатель",0);repeat(2){g.advance()}
        val d=EngineDesign();g.developEngine("Licensed",0,d,2000,0)
        check(runCatching{g.setTechnologyRoyalty("Licensed",50)}.isFailure)
        repeat(d.months){g.advance()};g.setTechnologyRoyalty("Licensed",50)
        g.enableAutonomousIndustry()
        val before=g.technologyLicenses()
        check(before.isEmpty())
        var income=0L
        repeat(40){
            val old=g.technologyLicenses().sumOf{it.revenue}
            g.advance();val new=g.technologyLicenses().sumOf{it.revenue}
            check(new>=old&&g.operationsHistory.last().received>=new-old)
            income+=new-old
        }
        check(g.technologyLicenses().isNotEmpty()&&income>0&&g.inventory("own:Licensed")==0&&g.componentLines.single().sold==0L)
        val contracts=g.technologyLicenses()
        check(contracts.all{it.royalty==50&&it.component=="Licensed"})
        g.setTechnologyRoyalty("Licensed",null)
        val h=Game.decode(g.edition,g.encode());check(h.technologyRoyalty("Licensed")==null&&h.technologyLicenses()==contracts)
        repeat(12){g.advance();h.advance();check(g.technologyLicenses()==h.technologyLicenses()&&g.cash==h.cash&&g.automakerReports()==h.automakerReports())}
        check(g.technologyLicenses().size==contracts.size)
        println("TECHNOLOGY_ROYALTIES income=$income contracts=${contracts.size}")
    }
    println("$passed/10 Automaker PASS")
}
