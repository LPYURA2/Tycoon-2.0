package org.tycoon2.nativegame

fun progressionTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS progression: $name")}
    fun game()=Game(Edition.automotive,"Player",1980)
    test("basic catalog only"){val g=game();check(g.catalog().size==4&&g.roles("Автомобиль").all{g.availableModels(it)==listOf(0)})}
    test("locked parts and rights cannot be bought"){val g=game();val cash=g.cash;check(runCatching{g.buyBody(1)}.isFailure&&runCatching{g.buy("part:Двигатель:1",1,2000)}.isFailure&&runCatching{g.proposeSupply("x","part:Двигатель:1",1,2000,2)}.isFailure&&g.cash==cash)}
    test("locked design rejected atomically"){val g=game();g.buyBody(0);val cash=g.cash;check(runCatching{g.create("Locked","Автомобиль",listOf(0,0,1,0),6900,10)}.isFailure&&g.cash==cash&&g.projects.isEmpty())}
    test("supplier releases and real stock"){val g=game();repeat(5){g.advance()};check(g.catalog().size==4);g.advance();check(g.catalog().size==5&&g.catalog().any{it.first=="part:Кузов:1"&&it.third>0});g.buyBody(1);check(g.ownedBodies==setOf(1));repeat(18){g.advance()};check(g.catalog().size==8&&g.news.count{it.text.contains("новая позиция в каталоге")}==4)}
    test("rival respects availability"){val g=game();repeat(24){g.advance();check(g.rivalProjects.all{p->g.roles(p.kind).zip(p.models).all{(r,m)->m in g.availableModels(r)}})}}
    test("save at release boundary"){val g=game();repeat(5){g.advance()};val h=Game.decode(g.edition,g.encode());g.advance();h.advance();check(h.progressive&&g.catalog()==h.catalog()&&g.news==h.news)}
    test("legacy catalog remains accessible"){val g=Game(Edition.automotive,"Legacy",1980,false);g.buyBody(1);val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","5");remove("progressive")};val h=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(!h.progressive&&h.ownedBodies==setOf(1)&&h.catalog().size==8)}
    println("$passed/7 Progression PASS")
}
