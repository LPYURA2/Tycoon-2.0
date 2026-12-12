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
    println("$passed/5 Automaker PASS")
}
