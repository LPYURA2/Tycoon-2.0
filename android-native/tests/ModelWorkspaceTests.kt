package org.tycoon2.nativegame

fun modelWorkspaceTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS model workspace: $name")}
    fun game()=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true,true,true).apply{setBasicManufacturing(true)}
    fun project(g:Game){g.create("Car","Автомобиль",g.blueprintModels(1),6000,10,gear=RunningGear())}
    test("prototype and release expose the same model without modifying it"){
        val g=game();project(g);val before=g.cash;val s=ModelWorkspaceReader.read(g,"Car")
        check(s.model.stage==0&&s.stock==0L&&s.nextPlan==0&&g.cash==before)
        repeat(2){g.advance()};g.launchBasic("Car");g.configureSeries("Car",6000,10,20,0);g.advance()
        val r=ModelWorkspaceReader.read(g,"Car")
        check(r.model.stage==3&&r.stock==g.finishedStock("Car")&&r.made==g.modelProduced("Car")&&r.batch==g.batchFor("Car"))
        check(ModelWorkspaceReader.read(Game.decode(g.edition,g.encode()),"Car")==r)
    }
    test("plant cargo and central stock are counted once"){
        val g=game();project(g);repeat(2){g.advance()};g.launchBasic("Car");g.configureSeries("Car",6000,10,null,0);g.advance()
        g.configureSeries("Car",6000,0,null,0);g.buildFacility("Plant",FacilityKind.ASSEMBLY);repeat(4){g.advance()};g.enableRegionalLogistics()
        val before=ModelWorkspaceReader.read(g,"Car").stock;g.dispatch("Мастерская","Plant","model:Car",3)
        val moving=ModelWorkspaceReader.read(g,"Car");check(moving.plantCargo==3L&&moving.stock==before&&moving.stock==g.finishedStock("Car"))
        g.advance();val arrived=ModelWorkspaceReader.read(g,"Car");check(arrived.plantCargo==0L&&arrived.warehouses.single{it.name=="Plant"}.quantity==3&&arrived.stock==before)
    }
    test("generation links retain original product"){
        val g=game();project(g);repeat(2){g.advance()};g.launchBasic("Car");val before=g.projects.single()
        g.derive("Car II","Car",6500,0)
        check(ModelWorkspaceReader.read(g,"Car").successors==listOf("Car II"))
        check(ModelWorkspaceReader.read(g,"Car II").predecessor=="Car"&&g.projects.first()==before)
    }
    println("$passed/3 Model workspace PASS")
}
