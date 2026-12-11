package org.tycoon2.nativegame

fun integrationTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS integration: $name")}
    fun game()=Game(Edition.automotive,"Player")
    fun model(g:Game){g.research();repeat(2){g.advance()};g.create("Car","Автомобиль",listOf(0,0,0),2000,10);repeat(2){g.advance()};g.progress("Car");g.progress("Car");g.advance()}
    test("physical purchases"){val g=game();val id=g.catalog().first().first;val price=g.catalog().first().second;val before=g.cash;val seller=g.companyBalance(Game.SUPPLIER);check(g.buy(id,10,price)==10);check(g.inventory(id)==10&&g.cash==before-10*price&&g.companyBalance(Game.SUPPLIER)==seller+10*price)}
    test("assembly consumes stock"){val g=game();model(g);check(g.projects.single().stock>0);check(g.catalog().filter{it.first.endsWith(":0")}.all{g.inventory(it.first)==0})}
    test("contract persisted and delivered"){val g=game();val (id,price)=g.catalog().first();g.proposeSupply("c",id,5,price,2);val h=Game.decode(g.edition,g.encode());repeat(3){g.advance();h.advance()};check(g.contracts()==h.contracts()&&g.contracts().getValue("c").state=="fulfilled"&&g.inventory(id)==10&&g.cash==h.cash)}
    test("outgoing sale transfers real stock"){val g=game();model(g);val p=g.projects.single();check(p.stock>=2);val before=g.boughtProduct(Game.RIVAL,"Car");g.offerSale("s","Car",2,200);g.advance();check(g.offers().getValue("s").state=="accepted"&&g.boughtProduct(Game.RIVAL,"Car")==before+2&&g.projects.single().lastSold>=2)}
    test("invalid offer leaves ledger unchanged"){val g=game();val before=g.cash;check(runCatching{g.offerSale("s","absent",1,1)}.isFailure);check(g.cash==before&&g.offers().isEmpty())}
    test("legacy opening balances"){val g=game();model(g);val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","1");remove("commerce")};val text=java.io.StringWriter().also{p.store(it,null)}.toString();val h=Game.decode(g.edition,text);check(h.cash==g.cash&&h.month==g.month&&h.projects==g.projects);h.advance();check(h.month==g.month+1)}
    println("$passed/6 Integration PASS")
}
