package org.tycoon2.nativegame
fun designerGuideTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS designer guide: $name")}
    fun game()=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true,true,true).apply{setBasicManufacturing(true)}
    test("licence is purchased once and independently designed cars share the right"){
        val g=game();val l=DesignerGuide.licence(g,0);check(!l.owned&&l.price>0)
        val cash=g.cash;g.buyBody(0);check(g.cash==cash-l.price&&DesignerGuide.licence(g,0).owned&&DesignerGuide.licence(g,0).price==0L)
        val after=g.cash;val m=DesignerGuide.defaults(g,0)
        g.create("Sedan A","Автомобиль",m,6500,5,gear=RunningGear())
        g.create("Sedan B","Автомобиль",m,7000,3,gear=RunningGear(1,1,1))
        check(g.cash==after-2*g.prototypeCost&&g.projects.size==2&&g.basicLicenceCost(0)==0L)
        val restored=Game.decode(g.edition,g.encode());check(DesignerGuide.licence(restored,0).owned&&restored.projects==g.projects)
    }
    test("available body defaults are compatible and do not spend money"){
        val g=game();repeat(36){g.advance()};val cash=g.cash
        for(id in g.availableModels("Кузов")){val m=DesignerGuide.defaults(g,id);check(m[0]==id&&HistoricalCatalog.compatible(m));g.designCost("Автомобиль",m,gear=RunningGear())}
        check(g.cash==cash&&g.ownedBodies.isEmpty())
    }
    println("$passed/2 Designer guide PASS")
}
