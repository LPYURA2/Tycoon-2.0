package org.tycoon2.nativegame

fun starterManufacturingTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS starter: $name")}
    fun game()=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true)
    fun ready(body:Int=0):Game=game().apply{enableRegionalLogistics();setBasicManufacturing(true);create("Car","Автомобиль",listOf(body,0,0,0),6000,10);repeat(2){advance()};launchBasic("Car")}
    test("one licence and first model with no compulsory research"){
        val g=game();g.setBasicManufacturing(true);check(g.basicLicenceCost(0)==12000L);val cash=g.cash
        check(runCatching{g.create("","Автомобиль",listOf(0,0,0,0),6000,10)}.isFailure&&g.cash==cash&&g.ownedBodies.isEmpty())
        g.create("First","Автомобиль",listOf(0,0,0,0),6000,10);check(g.cash==cash-17000&&g.ownedBodies==setOf(0)&&g.basicLicenceCost(0)==0L)
        check(g.roles("Автомобиль").all{g.isBasicLicensed(it,0)}&&!g.canDevelop("Двигатель",0))
        g.create("Second","Автомобиль",listOf(0,0,0,0),6000,0);check(g.cash==cash-22000)
        check(!g.isBasicLicensed("Двигатель",1)&&!g.isBasicLicensed("Кузов",1));check(runCatching{g.launchBasic("First")}.isFailure)
    }
    test("repeat manufacture and sales without manual purchases"){
        val g=ready(1);check(g.ownedBodies==setOf(1)&&g.basicLicenceCost(1)==0L)
        var output=0;repeat(5){g.advance();output+=g.lastAssemblyOutput?:0;check(g.lastAssemblyOutput==10&&g.cash>=0);check(g.roles("Автомобиль").zip(listOf(1,0,0,0)).all{(r,m)->g.inventory("part:$r:$m")==0})}
        val p=g.projects.single();check(p.sold>10&&p.sold+p.stock+g.showroom(p.name)==output.toLong())
    }
    test("paid inventory consumed before making missing components"){
        val c=Commerce();c.addCompany("Workshop",1000);c.addCompany("Supplier",0);c.plant("Workshop",10);c.register("Supplier","a");c.register("Supplier","b");c.register("Workshop","car");c.restoreOpening("Workshop","a",2);c.advance()
        val made=c.produceIntegrated("Workshop","car",10,100,mapOf("a" to 1,"b" to 1),mapOf("a" to 100,"b" to 100));check(made==4&&c.balance("Workshop")==0L&&c.balance("Supplier")==0L&&c.stock("Workshop","a")==0&&c.stock("Workshop","b")==0&&c.stock("Workshop","car")==4)
        check(c.plantInfo("Workshop").remaining==6)
    }
    test("nonlicensed inputs and capacity constrain batches"){
        val c=Commerce();c.addCompany("Workshop",10000);c.addCompany("Supplier",0);c.plant("Workshop",3);c.register("Supplier","a");c.register("Supplier","b");c.register("Workshop","car");c.restoreOpening("Workshop","b",2);c.advance()
        val inputs=mapOf("a" to 1,"b" to 1);val licence=mapOf("a" to 100);check(c.produceIntegrated("Workshop","car",10,100,inputs,licence)==2&&c.stock("Workshop","b")==0&&c.balance("Workshop")==9600L);check(c.produceIntegrated("Workshop","car",10,100,inputs,licence)==0);check(c.plantInfo("Workshop").remaining==1)
    }
    test("legacy v27 migration and selectable mode"){
        val g=ready();g.advance();val h=Game.decode(g.edition,g.encode());check(h.basicManufacturing&&h.cash==g.cash&&h.projects==g.projects);repeat(3){g.advance();h.advance();check(h.cash==g.cash&&h.projects==g.projects)}
        val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","27");remove("basicManufacturing")};val old=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString());check(!old.basicManufacturing&&old.cash==g.cash&&old.projects==g.projects);old.setBasicManufacturing(true);check(old.basicLicenceCost(0)==0L);old.setBasicManufacturing(false);check(old.ownedBodies==g.ownedBodies)
    }
    test("regional factory still requires physical deliveries"){
        val g=ready();g.configure("Car",6000,0);g.buildFacility("US",FacilityKind.ASSEMBLY,Country.US);repeat(4){g.advance()};g.assignSite("Car","US");g.configure("Car",6000,10);g.advance();check(g.siteOutput("US")==0&&g.siteOutput("Мастерская")==0)
    }
    println("$passed/6 Starter PASS")
}
