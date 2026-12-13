package org.tycoon2.nativegame
fun vehicleDraftSaveTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS vehicle draft save: $name")}
    fun game()=Game(Edition.automotive,"Draft",1980,true,Country.DE,true,true,true,true).apply{setBasicManufacturing(true)}
    fun draft(g:Game)=VehicleDraft("Моя машина = 1",DesignerGuide.defaults(g,0),null,emptyMap(),RunningGear(1,2,1,1,2),"","7","30",true,true,4,null)
    test("draft survives campaign and portable save with unfinished numeric input"){
        val g=game();val d=draft(g);val cash=g.cash;g.setVehicleDraft(d)
        val restored=Game.decode(g.edition,g.encode())
        check(restored.vehicleDraft==d&&restored.cash==cash&&restored.projects.isEmpty())
        val exported=SaveTransfer.encode(g.edition,g.encode(),0,false)
        check(SaveTransfer.decode(g.edition,exported).game.vehicleDraft==d)
        repeat(12){restored.advance()}
        check(Game.decode(g.edition,restored.encode()).vehicleDraft==d)
    }
    test("draft retains completed components and generation links"){
        val g=game();g.create("Original","Автомобиль",DesignerGuide.defaults(g,0),6000,0,gear=RunningGear());repeat(2){g.advance()};g.launchBasic("Original")
        g.study("Двигатель",0);repeat(2){g.advance()};g.developEngine("I4 test",0,EngineDesign(),1300,0)
        val due=g.componentLines.single().due;repeat(due-g.month){g.advance()}
        val d=draft(g).copy(predecessor="Original",components=mapOf("Двигатель" to "I4 test"))
        g.setVehicleDraft(d);check(Game.decode(g.edition,g.encode()).vehicleDraft==d)
        check(runCatching{g.setVehicleDraft(d.copy(components=mapOf("Двигатель" to "Missing")))}.isFailure&&g.vehicleDraft==d)
        g.setVehicleDraft(null);check(Game.decode(g.edition,g.encode()).vehicleDraft==null)
    }
    test("v42 migrates without a draft and new campaigns stay independent"){
        val g=game();g.setVehicleDraft(draft(g));val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","42");remove("vehicleDraft")}
        val old=Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString())
        check(old.vehicleDraft==null&&old.cash==g.cash&&game().vehicleDraft==null)
    }
    println("$passed/3 Vehicle draft save PASS")
}
