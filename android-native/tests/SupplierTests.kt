package org.tycoon2.nativegame

fun supplierTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS suppliers: $name")}
    fun game()=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true)
    val engine="part:Двигатель:0"
    test("independent producers spend capital and make stock"){
        val g=game();g.enableIndependentSuppliers();check(g.supplierFirms().size==3);val before=g.companyBalance("Helix Powertrain");check(g.supplierQuotes(engine).size==3);check(g.supplierQuotes(engine).filter{it.seller!=Game.SUPPLIER}.all{it.stock==0});g.advance();check(g.companyBalance("Helix Powertrain")<before);check(g.supplierQuotes(engine).any{it.seller=="Helix Powertrain"&&it.stock>0});check(g.supplierQuotes("part:Кузов:0").none{it.seller=="Helix Powertrain"})
    }
    test("manual purchase transfers cash and compatible units once"){
        val g=game();g.enableIndependentSuppliers();g.advance();val q=g.supplierQuotes(engine).first{it.seller=="Helix Powertrain"};val cash=g.cash;val seller=g.companyBalance(q.seller);check(g.buyFrom(q.seller,engine,3,q.price-1)==0);check(g.buyFrom(q.seller,engine,3,q.price)==3);check(g.cash==cash-3L*q.price&&g.companyBalance(q.seller)==seller+3L*q.price&&g.inventory(engine)==3&&g.supplierQuotes(engine).first{it.seller==q.seller}.stock==q.stock-3);check(g.buyFrom(q.seller,engine,3,q.price)==0)
    }
    test("cheapest available supplier and price response"){
        val g=game();g.enableIndependentSuppliers();g.advance();val q=g.supplierQuotes(engine).first{it.stock>0};val money=g.cash;check(g.buy(engine,2,q.price)==2);check(g.cash==money-2L*q.price);val h=Game.decode(g.edition,g.encode());check(h.supplierQuotes(engine)==g.supplierQuotes(engine));repeat(3){g.advance();h.advance();check(g.cash==h.cash&&g.supplierQuotes(engine)==h.supplierQuotes(engine)&&g.companyBalance("Pacific Motion")==h.companyBalance("Pacific Motion"))}
    }
    test("auto replenishment with physical transit and no duplicate orders"){
        val g=game();g.enableRegionalLogistics();g.enableIndependentSuppliers();g.buyBody(0);g.create("Car","Автомобиль",listOf(0,0,0,0),9000,0);repeat(2){g.advance()};g.progress("Car");g.progress("Car");g.buildFacility("US",FacilityKind.ASSEMBLY,Country.US);repeat(4){g.advance()};g.assignSite("Car","US");g.configure("Car",9000,1);g.setAutoLogistics(true);g.advance();check(g.siteOutput("US")==0&&g.inTransit.size==4&&g.inTransit.all{it.quantity==2});val h=Game.decode(g.edition,g.encode());g.advance();h.advance();check(g.inTransit.size==4&&g.inTransit==h.inTransit);g.advance();h.advance();check(g.siteOutput("US")==1&&g.siteInventory("US","model:Car")==1&&g.cash==h.cash&&g.inTransit==h.inTransit);g.setAutoLogistics(false);check(!g.autoLogistics)
    }
    test("old campaign unchanged, explicit enable idempotent"){
        val g=game();g.advance();val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","25")};val h=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(!h.independentSuppliers&&!h.autoLogistics&&g.cash==h.cash&&h.supplierQuotes(engine).size==1);h.enableIndependentSuppliers();val cash=h.cash;h.enableIndependentSuppliers();check(h.cash==cash&&h.supplierFirms().size==3);check(runCatching{h.setAutoLogistics(true)}.isFailure)
    }
    println("$passed/5 Suppliers PASS")
}
