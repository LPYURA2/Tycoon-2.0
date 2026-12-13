package org.tycoon2.nativegame
fun platformDesignTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS platform design: $name")}
    fun game()=Game(Edition.automotive,"Platform",1980,true,Country.DE,true,true,true,true).apply{setBasicManufacturing(true)}
    test("research gates development, investment and readiness survive save"){
        val g=game();val d=PlatformDesign(2500,2,2)
        val before=g.cash;check(runCatching{g.developPlatform("P",0,d,1000,0)}.isFailure&&g.cash==before)
        g.study("Платформа",0);repeat(2){g.advance()}
        val cash=g.cash;g.developPlatform("P",0,d,1000,0);check(g.cash==cash-d.investment&&g.componentChoices("Платформа").isEmpty())
        val h=Game.decode(g.edition,g.encode());check(h.componentLines.single().platform==d)
        repeat(4){g.advance();h.advance()}
        check(g.componentChoices("Платформа").single().platform==d&&h.componentChoices("Платформа")==g.componentChoices("Платформа"))
    }
    test("actual cost, dynamics and fit of own platform affect assembled vehicle"){
        val g=game();g.study("Платформа",0);repeat(2){g.advance()}
        val m=DesignerGuide.defaults(g,0);val shape=VehicleVisual.stock(m[0],m[1]);val d=PlatformDesign(shape.wheelbase,2,2)
        g.developPlatform("P",0,d,1000,10);repeat(4){g.advance()}
        val selected=mapOf("Платформа" to "P");val standard=g.estimateVehicle(m,null,RunningGear());val custom=g.estimateVehicle(m,null,RunningGear(),selected)
        check(custom.mass==standard.mass+d.massDelta&&custom.ride>standard.ride)
        check(g.designCost("Автомобиль",m,selected=selected,gear=RunningGear())==g.designCost("Автомобиль",m,gear=RunningGear())+d.unitCost-600)
        g.create("Car","Автомобиль",m,7000,2,selected=selected,gear=RunningGear());repeat(2){g.advance()};g.launchBasic("Car");g.advance()
        check(Game.decode(g.edition,g.encode()).vehicleEstimate("Car")==g.vehicleEstimate("Car"))
        check(!PlatformDesign(2350).fitsBody(shape))
    }
    test("v43 migration and family constraints"){
        val g=game();val p=java.util.Properties().apply{load(java.io.StringReader(g.encode()));setProperty("version","43")}
        check(Game.decode(g.edition,java.io.StringWriter().also{p.store(it,null)}.toString()).componentLines.isEmpty())
        check(!PlatformDesign(2500,lightweight=true).fitsFamily(0)&&!PlatformDesign(2900,0).fitsFamily(2))
    }
    println("$passed/3 Platform design PASS")
}
