package org.tycoon2.nativegame

fun auditTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS audit: $name")}
    fun launch(price:Int=6900):Game=Game(Edition.automotive,"Probe",1980).apply{buyBody(0);create("Car","Автомобиль",listOf(0,0,0,0),price,10,gear=RunningGear());repeat(2){advance()};progress("Car");progress("Car")}
    test("affordability curve"){val a=DemandModel.quota(60,65,100,6900,6900,true);check(a>0&&DemandModel.quota(60,65,100,6900,40000,true)==0);check(DemandModel.quota(60,85,100,6900,12000,true)>DemandModel.quota(60,65,100,6900,12000,true))}
    test("expensive basic car no windfall"){val a=launch();val b=launch(40000);repeat(120){a.advance();b.advance()};check(a.cash>b.cash&&a.projects.single().sold>b.projects.single().sold)}
    test("price alone is not premium"){val a=VehicleEngineering.estimate(listOf(0,0,0,0),null,RunningGear());check(a.segment(100000,6900)!="Премиальный")}
    test("no invented world first"){val g=launch();g.advance();check(g.firstIn("Автомобиль","commercial")==null&&g.milestones.any{it.company==g.owner&&it.technology=="product"}&&g.news.none{it.text.contains("первое коммерческое внедрение")})}
    test("physical dealer inventory and no revenue on shipment"){val c=Commerce();c.addCompany("A",10000);c.register("A","car");c.restoreOpening("A","car",10);check(c.shipToDealer("A","car",6,100)==6&&c.balance("A")==9400L&&c.stock("A","car")==4&&c.dealerStock("A","car")==6);check(c.retailDealer("A","car",3,1000)==3&&c.balance("A")==12400L&&c.dealerStock("A","car")==3);val h=Commerce.decode(c.encode());check(h.stock("A","car")==4&&h.dealerStock("A","car")==3&&h.balance("A")==12400L)}
    test("dealer dispatch disabled and then enabled"){val g=launch();g.configureDealer(0);g.advance();check(g.projects.single().stock==10&&g.showroom("Car")==0&&g.projects.single().sold==0L);g.configureDealer(10);g.advance();check(g.projects.single().lastSold<=10&&g.projects.single().sold>0)}
    test("unsold dealer units persist and replay"){val g=launch(40000);g.advance();check(g.showroom("Car")==10&&g.projects.single().sold==0L);val h=Game.decode(g.edition,g.encode());check(h.showroom("Car")==10&&h.dealerTarget==10);repeat(4){g.advance();h.advance();check(g.cash==h.cash&&g.projects==h.projects&&g.showroom("Car")==h.showroom("Car"))}}
    test("old saves default domestic channel"){val g=launch();val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","9");remove("dealerTarget")};val h=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(h.dealerTarget==10&&h.showroom("Car")==0&&h.cash==g.cash)}
    println("$passed/8 Audit PASS")
}
