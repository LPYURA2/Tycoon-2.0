package org.tycoon2.nativegame

fun enginePresetTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS editable engine: $name")}
    fun game()=Game(Edition.automotive,"Geometry",1980,true,Country.DE,true,true,true,true).apply{setBasicManufacturing(true)}
    test("starting geometry requires actual research"){
        val g=game()
        check(EngineStartingPoint.design(g,0)==null)
        g.study("Двигатель",0);check(EngineStartingPoint.design(g,0)==null)
        repeat(2){g.advance()}
        val before=g.cash;val d=EngineStartingPoint.design(g,0)!!
        g.validateEngine(0,d);check(g.cash==before&&g.componentLines.isEmpty())
    }
    test("player parameter choices determine power cost and actual component"){
        val g=game();g.study("Двигатель",0);repeat(2){g.advance()}
        val d=EngineStartingPoint.design(g,0)!!;val changed=d.copy(bore=79,stroke=80,rpm=6000)
        g.validateEngine(0,changed);check(changed.power>d.power&&changed.unitCost>d.unitCost)
        val before=g.cash;g.developEngine("OwnGeometry",0,changed,1500,5)
        check(g.cash==before-changed.investment&&g.componentChoices("Двигатель").isEmpty())
        repeat(changed.months){g.advance()}
        check(Game.decode(g.edition,g.encode()).componentChoices("Двигатель").single().engine==changed)
    }
    test("turbo starting geometry cannot bypass technology"){
        val g=game();g.study("Двигатель",0);repeat(36){g.advance()};g.study("Двигатель",2);repeat(6){g.advance()}
        check(EngineStartingPoint.design(g,2)==null)
        g.studyTechnique(EngineTechnique.TURBO);repeat(EngineTechnique.TURBO.months){g.advance()}
        val d=EngineStartingPoint.design(g,2)!!;check(d.turbo);g.validateEngine(2,d)
    }
    println("$passed/3 Editable engine PASS")
}
