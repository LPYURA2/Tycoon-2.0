package org.tycoon2.nativegame

fun enginePresetTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS engine preset: $name")}
    fun game()=Game(Edition.automotive,"Preset",1980,true,Country.DE,true,true,true,true).apply{setBasicManufacturing(true)}
    test("no presets bypass research"){
        val g=game()
        check(EnginePresets.choices(g,0).isEmpty())
        g.study("Двигатель",0)
        check(EnginePresets.choices(g,0).isEmpty())
        repeat(2){g.advance()}
        val before=g.cash;val choices=EnginePresets.choices(g,0)
        check(choices.size==3&&choices.map{it.design.power}.zipWithNext().all{(a,b)->a<b})
        choices.forEach{g.validateEngine(0,it.design)}
        check(g.cash==before&&g.componentLines.isEmpty())
    }
    test("presets produce normal own components and survive save"){
        val g=game();g.study("Двигатель",0);repeat(2){g.advance()}
        val p=EnginePresets.choices(g,0).first{it.title=="Мощный"}.design
        val before=g.cash
        g.developEngine("OwnPreset",0,p,1500,5)
        check(g.cash==before-p.investment&&g.componentChoices("Двигатель").isEmpty())
        repeat(p.months){g.advance()}
        val copy=Game.decode(g.edition,g.encode())
        check(copy.componentChoices("Двигатель").single().engine==p)
    }
    test("larger families require actual technology"){
        val g=game();g.study("Двигатель",0);repeat(36){g.advance()}
        g.study("Двигатель",2);repeat(6){g.advance()}
        check(EnginePresets.choices(g,2).isEmpty())
        g.studyTechnique(EngineTechnique.TURBO);repeat(EngineTechnique.TURBO.months){g.advance()}
        val choices=EnginePresets.choices(g,2)
        check(choices.size==3&&choices.all{it.design.turbo})
        choices.forEach{g.validateEngine(2,it.design)}
    }
    println("$passed/3 Engine presets PASS")
}
