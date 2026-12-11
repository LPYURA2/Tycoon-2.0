package org.tycoon2.nativegame

fun rivalTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS rival: $name")}
    fun game(e:Edition=Edition.automotive)=Game(e,"Player")
    test("no sales before real release"){val g=game();repeat(5){g.advance();check(g.rivalSold==0L&&g.first==null)};check(g.rivalProjects.single().stage==2);g.advance();check(g.rivalSold>0&&g.first==Game.RIVAL)}
    test("rival spends money on development"){val g=game();val start=g.companyBalance(Game.RIVAL);g.advance();check(g.companyBalance(Game.RIVAL)<start&&g.rivalResearchDue==3);repeat(2){g.advance()};check(g.rivalProjects.single().stage==0)}
    test("real supply and retail"){val g=game();repeat(6){g.advance()};val p=g.rivalProjects.single();check(p.sold>0&&p.stock>=0&&g.rivalSold==p.sold);check(g.companyBalance(Game.SUPPLIER)>900000)}
    test("rival develops both device kinds"){val g=game(Edition.technology);repeat(12){g.advance()};check(g.rivalProjects.map{it.kind}.toSet()==g.edition.kinds.toSet()&&g.rivalProjects.all{it.sold>0})}
    test("market finite"){val g=game();g.research();repeat(2){g.advance()};g.create("Car","Автомобиль",listOf(0,0,0),1,40);repeat(2){g.advance()};g.progress("Car");g.progress("Car");repeat(8){g.advance();check(g.projects.sumOf{it.lastSold}+g.rivalProjects.sumOf{it.lastSold}<=60)}}
    test("rival save resume"){val g=game();repeat(4){g.advance()};val h=Game.decode(g.edition,g.encode());repeat(12){g.advance();h.advance();check(g.rivalProjects==h.rivalProjects&&g.rivalSold==h.rivalSold&&g.news==h.news&&g.companyBalance(Game.RIVAL)==h.companyBalance(Game.RIVAL))}}
    test("legacy history not rewritten"){val g=game();repeat(5){g.advance()};val props=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","2")};val h=Game.decode(g.edition,java.io.StringWriter().also{props.store(it,null)}.toString());check(h.first==g.first&&h.news==g.news);repeat(2){h.advance()};check(h.news.take(g.news.size)==g.news)}
    println("$passed/7 Rival PASS")
}
