package org.tycoon2.nativegame

fun marketTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS market: $name")}
    fun game(e:Edition=Edition.automotive)=Game(e,"Player")
    fun launch(g:Game,k:String=g.edition.kinds.first(),price:Int=220){g.research();repeat(2){g.advance()};g.create("Model",k,List(g.roles(k).size){0},price,10);repeat(2){g.advance()};g.progress("Model");g.progress("Model")}
    test("research and adoption separate"){val g=game();launch(g);check(g.milestones.any{it.company==g.owner&&it.stage=="research"}&&g.firstIn("Автомобиль","commercial")==null);g.advance();check(g.firstIn("Автомобиль","commercial")?.company==g.owner)}
    test("independent product scopes"){val g=game(Edition.technology);launch(g,"Консоль");repeat(12){g.advance()};check(g.firstIn("Консоль","commercial")?.company==g.owner&&g.firstIn("Смартфон","commercial")?.company==Game.RIVAL)}
    test("reviews only after actual retail"){val g=game();launch(g,price=1000000);g.advance();check(g.reviews.none{it.product=="model:Model"});g.offerSale("b","Model",2,200);g.advance();check(g.milestones.any{it.product=="model:Model"}&&g.reviews.none{it.product=="model:Model"})}
    test("price and competitors change ratings"){val g=game();launch(g);g.advance();val old=g.reviews.last{it.product=="model:Model"};g.configure("Model",440,10);repeat(3){g.advance()};val r=g.reviews.last{it.product=="model:Model"};check(r.value<old.value&&r.benchmark>=old.benchmark&&g.reviews.count{it.product=="model:Model"}==2)}
    test("no repetitive unchanged reviews"){val m=MarketMemory();m.sold(1,"P","x","car",1,1);check(m.evaluate(1,"x",220,80,80,220)!=null);repeat(12){check(m.evaluate(2+it,"x",220,80,80,220)==null)}}
    test("next generation retains history and retires output"){val g=game();launch(g,price=150);repeat(28){g.advance()};val r=g.rivalProjects;check(r.size>=2&&r.first().sold>0&&r.first().plan==0&&r.last().models.all{it==0});check(g.milestones.count{it.company==Game.RIVAL&&it.stage=="commercial"}>=2)}
    test("market history save resumes"){val g=game();launch(g);repeat(18){g.advance()};val h=Game.decode(g.edition,g.encode());repeat(12){g.advance();h.advance()};check(g.milestones==h.milestones&&g.reviews==h.reviews&&g.rivalProjects==h.rivalProjects&&g.news==h.news&&g.cash==h.cash)}
    test("old saves do not invent historical firsts"){val g=game();launch(g);g.advance();val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","3");remove("memory")};val h=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(!h.verifiedHistory&&h.first==g.first&&h.news==g.news);repeat(10){h.advance()};check(h.firstIn("Автомобиль","commercial")==null)}
    println("$passed/8 Market PASS")
}
