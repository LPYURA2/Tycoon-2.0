package org.tycoon2.nativegame

fun componentTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS components: $name")}
    fun game()=Game(Edition.automotive,"Player",1980)
    fun ready()=game().apply{research();repeat(2){advance()}}
    fun motor()=ready().apply{developComponent("Motor","Двигатель",0,1100,20);repeat(4){advance()}}
    test("research and line investment"){val g=game();val cash=g.cash;check(runCatching{g.developComponent("M","Двигатель",0,1000,20)}.isFailure&&g.cash==cash);g.research();repeat(2){g.advance()};val before=g.cash;g.developComponent("M","Двигатель",0,1000,20);check(g.cash==before-30000&&g.componentChoices("Двигатель").isEmpty());repeat(3){g.advance()};check(g.inventory("own:M")==0);g.advance();check(g.componentChoices("Двигатель").size==1)}
    test("independent business and real sales"){val g=motor();repeat(4){g.advance()};val l=g.componentLines.single();check(g.projects.isEmpty()&&l.sold>0&&g.rivalSold>0);check(g.news.count{it.text.contains("первая закупка Motor")}==1)}
    test("line capacity and stock without buyers"){val g=ready();g.developComponent("M","Двигатель",0,2000,20);repeat(4){g.advance()};check(g.inventory("own:M")==20&&g.componentLines.single().sold==0L);g.configureComponent("M",2000,0);val money=g.cash;g.advance();check(g.inventory("own:M")==20&&money-g.cash==1200L)}
    test("exact component compatibility"){val g=motor();g.buyBody(0);val cash=g.cash;check(runCatching{g.create("Bad","Автомобиль",listOf(0,0,0,0),8000,5,null,mapOf("Платформа" to "Motor"))}.isFailure&&g.cash==cash)}
    test("own body no purchased rights and physical inputs"){val g=ready();g.developComponent("B","Кузов",0,1600,10);repeat(4){g.advance()};g.configureComponent("B",3000,10);val selected=mapOf("Кузов" to "B");check(g.ownedBodies.isEmpty());g.create("Car","Автомобиль",listOf(0,0,0,0),8000,5,null,selected);repeat(2){g.advance()};g.progress("Car");g.progress("Car");g.advance();check(g.projects.single().sold>0&&g.inventory("part:Кузов:0")==0&&g.componentSelection("Car")==selected)}
    test("save replay with line and assignment"){val g=motor();g.buyBody(0);g.create("Car","Автомобиль",listOf(0,0,0,0),8000,5,null,mapOf("Двигатель" to "Motor"));val h=Game.decode(g.edition,g.encode());repeat(2){g.advance();h.advance()};for(x in listOf(g,h)){x.progress("Car");x.progress("Car")};repeat(8){g.advance();h.advance();check(g.cash==h.cash&&g.projects==h.projects&&g.componentLines==h.componentLines&&g.news==h.news&&g.inventory("own:Motor")==h.inventory("own:Motor"))}}
    test("old save stays unchanged"){val g=ready();val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","7");remove("lines")};val h=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(h.componentLines.isEmpty()&&g.cash==h.cash&&g.ownedBodies==h.ownedBodies)}
    println("$passed/7 Component PASS")
}
