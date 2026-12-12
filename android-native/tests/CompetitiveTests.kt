package org.tycoon2.nativegame

fun competitiveTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS competitive: $name")}
    fun bid(id:String,company:String,ceiling:Int=60,weight:Int=30)=MarketBid(id,company,ceiling,weight)
    fun launch(names:List<String>):Game=Game(Edition.automotive,"Player",1980).apply{buyBody(0);names.forEach{create(it,"Автомобиль",listOf(0,0,0,0),6900,10)};repeat(2){advance()};names.forEach{progress(it);progress(it)}}
    test("order independent"){val b=listOf(bid("a","A"),bid("b","B"),bid("c","A"));val caps=mapOf("A" to 30,"B" to 30);check(CompetitiveMarket.allocate(35,b,caps,1)==CompetitiveMarket.allocate(35,b.reversed(),caps,1))}
    test("equal offers rotate ties"){val b=listOf(bid("a","A"),bid("b","B"));val caps=mapOf("A" to 60,"B" to 60);val a=CompetitiveMarket.allocate(31,b,caps,0);val c=CompetitiveMarket.allocate(31,b,caps,1);check(a.values.sum()==31&&a["a"]!!+c["a"]!! ==31)}
    test("duplicated model no extra company weight"){val caps=mapOf("A" to 60,"B" to 60);val a=CompetitiveMarket.allocate(40,listOf(bid("a","A"),bid("b","B")),caps,0);val b=CompetitiveMarket.allocate(40,listOf(bid("a","A"),bid("b","B"),bid("c","A")),caps,0);check(a["b"]==b["b"]&&b["a"]==10&&b["c"]==10)}
    test("capacity and physical stock redistribute"){val b=listOf(bid("a","A",3,100),bid("b","B",100,20),bid("c","A",100,10),bid("d","C",100,0));val a=CompetitiveMarket.allocate(25,b,mapOf("A" to 5,"B" to 60,"C" to 60),0);check(a["a"]==3&&a["c"]==2&&a["b"]==20&&a["d"]==0)}
    test("sold-out model cannot lend its weight"){val b=listOf(bid("a","A",1,100),bid("c","A",60,1),bid("b","B",60,30));val a=CompetitiveMarket.allocate(30,b,mapOf("A" to 60,"B" to 60),0);check(a["a"]==1&&a["c"]==0&&a["b"]==29)}
    test("unmet demand remains unsold"){check(CompetitiveMarket.allocate(60,listOf(bid("a","A",2,1)),mapOf("A" to 10),0).values.sum()==2);check(CompetitiveMarket.allocate(60,emptyList(),emptyMap(),0).isEmpty())}
    test("higher attractiveness wins under competition"){val a=CompetitiveMarket.allocate(40,listOf(bid("a","A",60,40),bid("b","B",60,20)),mapOf("A" to 60,"B" to 60),0);check(a["a"]!!>a["b"]!!&&a.values.sum()==40)}
    test("campaign finite retail and shared dealer cap"){val g=launch(listOf("A","B"));repeat(24){g.advance();check(g.retailTotal<=g.demandAt());check(g.projects.sumOf{g.retailLast(it.name)}<=10);check(g.rivalProjects.sumOf{g.retailLast(it.name,true)}<=40);check(g.projects.all{g.retailLast(it.name)<=it.lastSold})}}
    test("report and market replay"){val g=launch(listOf("A","B"));repeat(9){g.advance()};val h=Game.decode(g.edition,g.encode());check(g.retailTotal==h.retailTotal&&g.retailLast("A")==h.retailLast("A"));repeat(24){g.advance();h.advance();check(g.cash==h.cash&&g.projects==h.projects&&g.rivalProjects==h.rivalProjects&&g.retailTotal==h.retailTotal&&g.news==h.news)}}
    test("legacy report not invented"){val g=launch(listOf("A"));g.advance();val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","10")};val h=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(!h.retailReportAvailable&&h.cash==g.cash&&h.showroom("A")==g.showroom("A"));h.advance();check(h.retailReportAvailable)}
    println("$passed/10 Competitive PASS")
}
