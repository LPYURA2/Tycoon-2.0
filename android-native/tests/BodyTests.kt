package org.tycoon2.nativegame

fun bodyTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS body: $name")}
    val shape=BodyShape(0,4200,1690,1410,2520,1,4,1)
    fun game()=Game(Edition.automotive,"Player",1980)
    fun ready()=game().apply{buyBody(0);research();repeat(2){advance()}}
    fun developed()=ready().apply{developBody("S1",shape);repeat(3){advance()}}
    test("geometry and estimates"){check(runCatching{shape.copy(wheelbase=2800,length=3500)}.isFailure);check(shape.copy(wings=2).mass>shape.mass&&shape.copy(wings=2).extraCost>shape.extraCost&&shape.copy(roof=2).dragIndex<shape.dragIndex)}
    test("research and rights"){val g=game();val cash=g.cash;check(runCatching{g.developBody("S1",shape)}.isFailure&&g.cash==cash);g.research();repeat(2){g.advance()};check(runCatching{g.developBody("S1",shape)}.isFailure)}
    test("development paid once and timed"){val g=ready();val cash=g.cash;g.developBody("S1",shape);check(g.cash==cash-shape.developmentCost);check(runCatching{g.developBody("S1",shape)}.isFailure);check(runCatching{g.create("Car","Автомобиль",listOf(0,0,0,0),8000,10,"S1")}.isFailure);repeat(3){g.advance()};check(g.news.count{it.text.contains("кузов S1 готов")}==1)}
    test("platform mismatch atomic"){val g=ready();g.developBody("Wide",shape.copy(width=1850));repeat(3){g.advance()};val cash=g.cash;check(runCatching{g.create("Wide Car","Автомобиль",listOf(0,0,0,0),8000,10,"Wide")}.isFailure&&cash==g.cash&&g.projects.isEmpty())}
    test("reusable design and conversion costs"){val g=developed();val models=listOf(0,0,0,0);check(g.designCost("Автомобиль",models,"S1")==g.cost("Автомобиль",models)+shape.extraCost);g.create("A","Автомобиль",models,8500,5,"S1");g.create("B","Автомобиль",models,8500,5,"S1");check(g.bodyFor("A")==g.bodyFor("B")&&g.bodyProjects.size==1)}
    test("real production and paid conversion"){val a=developed();val b=Game.decode(a.edition,a.encode());val models=listOf(0,0,0,0);a.create("Car","Автомобиль",models,8000,5,"S1");b.create("Car","Автомобиль",models,8000,5);for(g in listOf(a,b)){repeat(2){g.advance()};g.progress("Car");g.progress("Car");g.advance()};check(a.projects.single().sold==5L&&b.projects.single().sold==5L);check(b.cash-a.cash==5L*shape.extraCost);check(a.inventory("part:Кузов:0")==0)}
    test("save project and assignment"){val g=ready();g.developBody("S1",shape);val h=Game.decode(g.edition,g.encode());repeat(3){g.advance();h.advance()};for(x in listOf(g,h))x.create("Car","Автомобиль",listOf(0,0,0,0),8000,5,"S1");val j=Game.decode(h.edition,h.encode());check(g.bodyProjects==j.bodyProjects&&g.bodyFor("Car")==j.bodyFor("Car"));repeat(2){g.advance();j.advance()};check(g.cash==j.cash&&g.news==j.news)}
    test("old saves no invented designs"){val g=ready();val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","6");remove("bodies")};val h=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(h.bodyProjects.isEmpty()&&h.ownedBodies==g.ownedBodies&&h.cash==g.cash)}
    println("$passed/8 Body PASS")
}
