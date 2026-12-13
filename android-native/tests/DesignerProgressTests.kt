package org.tycoon2.nativegame
fun designerProgressTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS designer progress: $name")}
    fun game()=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true,true,true).apply{setBasicManufacturing(true)}
    test("research unlocks design and components appear only when ready"){
        val g=game()
        check(!DesignerProgress.read(g,"Двигатель",0).canDesign)
        g.study("Двигатель",0);check(!DesignerProgress.read(g,"Двигатель",0).canDesign)
        repeat(2){g.advance()};check(DesignerProgress.read(g,"Двигатель",0).canDesign)
        g.developEngine("Own I4",0,EngineDesign(),1300,0)
        val p=DesignerProgress.read(g,"Двигатель",0);check(p.ready.isEmpty()&&p.pending.single().first=="Own I4")
        check(g.componentChoices("Двигатель").isEmpty())
        val h=Game.decode(g.edition,g.encode());check(DesignerProgress.read(h,"Двигатель",0)==p)
        repeat(p.pending.single().second-g.month){g.advance()}
        check(DesignerProgress.read(g,"Двигатель",0).ready==listOf("Own I4"))
    }
    test("draft holds partial numeric inputs and exact selections without spending"){
        val g=game();val before=g.cash
        val d=VehicleDraft("Next",DesignerGuide.defaults(g,0),null,emptyMap(),RunningGear(1,1,1),"","5","30",true,false,2,null)
        check(d.copy(advanced=true).let{it.name==d.name&&it.price==""&&it.gear==d.gear&&it.models==d.models&&it.tab==2})
        check(g.cash==before&&g.projects.isEmpty())
    }
    println("$passed/2 Designer progress PASS")
}
