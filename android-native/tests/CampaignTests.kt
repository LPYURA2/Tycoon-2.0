package org.tycoon2.nativegame

fun campaignTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS campaign: $name")}
    fun game()=Game(Edition.automotive,"Player",1980)
    fun start(g:Game){g.buyBody(0);g.create("Starter","Автомобиль",listOf(0,0,0,0),6900,10);repeat(2){g.advance()};g.progress("Starter");g.progress("Starter");g.advance()}
    test("1980 startup and license payment"){val g=game();check(g.date=="01.1980"&&g.cash==150000L&&g.capacity==10);val s=g.companyBalance(Game.SUPPLIER);g.buyBody(0);check(g.cash==138000L&&g.companyBalance(Game.SUPPLIER)==s+12000);check(runCatching{g.buyBody(0)}.isFailure&&g.cash==138000L)}
    test("unowned body blocked without spending"){val g=game();check(runCatching{g.create("Car","Автомобиль",listOf(0,0,0,0),6900,10)}.isFailure&&g.cash==150000L);g.buyBody(0);check(runCatching{g.create("Car","Автомобиль",listOf(1,0,0,0),6900,10)}.isFailure)}
    test("starter production without research"){val g=game();start(g);check(!g.researched&&g.projects.single().sold>0&&g.projects.single().sold<=10&&g.inventory("part:Кузов:0")==0);check(g.salesHistory.last()==g.projects.single().lastSold);check(g.cash>0)}
    test("rights reused and persisted"){val g=game();start(g);val h=Game.decode(g.edition,g.encode());check(h.startYear==1980&&h.ownedBodies==setOf(0)&&h.salesHistory==g.salesHistory);h.create("Second","Автомобиль",listOf(0,0,0,0),6900,10);check(h.projects.size==2&&h.cash==g.cash-5000)}
    test("dynamic demand deterministic and bounded"){val g=game();val d=(0..24240).map{g.demandAt(it)};check(d.distinct().size>20&&d.all{it in 30..90}&&d.zipWithNext().all{(a,b)->kotlin.math.abs(a-b)<=2});check(d[24240]==g.demandAt(24240))}
    test("calendar 4000 and Gregorian centuries"){val c=GameClock();c.restore(29999);check(c.day((2100-1980)*12+1,1980)==28&&c.day((4000-1980)*12+1,1980)==29)}
    test("120 months and save replay"){val g=game();start(g);repeat(60){g.advance()};val h=Game.decode(g.edition,g.encode());repeat(60){g.advance();h.advance();check(g.cash==h.cash&&g.projects==h.projects&&g.salesHistory==h.salesHistory&&g.demandAt()==h.demandAt())};check(g.salesHistory.size==12&&g.year==1990)}
    println("$passed/7 Campaign PASS")
}
