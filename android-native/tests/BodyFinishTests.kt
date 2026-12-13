package org.tycoon2.nativegame

fun bodyFinishTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS body finish: $name")}
    fun game()=Game(Edition.automotive,"Finish",1980,true,Country.DE,true,true,true,true).apply{setBasicManufacturing(true);buyBody(0)}
    test("stock finish has real cost and physical effects without mastery"){
        val g=game();val m=DesignerGuide.defaults(g,0);val base=RunningGear()
        val finish=BodyFinish(paint=2,lights=1,material=1,cabin=1)
        val gear=base.copy(finish=finish);val a=g.estimateVehicle(m,null,base);val z=g.estimateVehicle(m,null,gear)
        check(!g.canDevelop("Кузов",0));check(z.mass==a.mass+finish.massDelta&&z.ride>=a.ride)
        check(g.designCost("Автомобиль",m,gear=gear)==g.designCost("Автомобиль",m,gear=base)+finish.extraCost)
        check(RunningGear.decode(gear.encode())==gear)
        check(RunningGear.decode("0,0,1")==base)
    }
    test("draft and released model preserve finish, existing model unchanged"){
        val g=game();val m=DesignerGuide.defaults(g,0);val gear=RunningGear(finish=BodyFinish(lights=2,material=2,cabin=2))
        val d=VehicleDraft("Styled",m,null,emptyMap(),gear,"5500","10","30",true,false,0,null)
        g.setVehicleDraft(d);val restored=Game.decode(g.edition,g.encode());check(restored.vehicleDraft==d)
        g.create("Styled","Автомобиль",m,5500,10,gear=gear);g.setVehicleDraft(null)
        repeat(2){g.advance()};g.launchBasic("Styled");g.advance()
        val copy=Game.decode(g.edition,g.encode());check(copy.gearFor("Styled")==gear&&copy.vehicleEstimate("Styled")==g.vehicleEstimate("Styled"))
        check(copy.projects.single().sold>0)
    }
    test("independent body engineering remains gated and cannot double count styling"){
        val g=game();val m=DesignerGuide.defaults(g,0);val shape=BodyShape(0,4200,1690,1410,2520,0,4,0)
        check(runCatching{g.developBody("Own",shape)}.isFailure)
        g.study("Кузов",0);repeat(2){g.advance()};g.developBody("Own",shape);repeat(3){g.advance()}
        check(runCatching{g.designCost("Автомобиль",m,"Own",gear=RunningGear(finish=BodyFinish(cabin=1)))}.isFailure)
    }
    println("$passed/3 Body finish PASS")
}
