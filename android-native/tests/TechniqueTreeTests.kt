package org.tycoon2.nativegame

fun techniqueTreeTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS technique tree: $name")}
    fun game()=Game(Edition.automotive,"Player",1980,true,Country.DE,true,true,true,true)
    fun node(g:Game,t:EngineTechnique)=TechniqueTree.nodes(g,t.role).single{it.technique==t}
    test("all technologies appear exactly once in their actual dependency branches"){
        val g=game()
        val all=listOf("Двигатель","Трансмиссия").flatMap{TechniqueTree.branches(g,it)}.flatMap{listOf(it.root)+it.children}
        check(all.size==EngineTechnique.entries.size&&all.map{it.technique}.toSet()==EngineTechnique.entries.toSet())
        check(all.single{it.technique==EngineTechnique.VVT}.prerequisite==EngineTechnique.DOHC)
        check(all.single{it.technique==EngineTechnique.BOOST_CONTROL}.prerequisite==EngineTechnique.TURBO)
        check(all.single{it.technique==EngineTechnique.COMMON_RAIL}.prerequisite==EngineTechnique.DIESEL)
    }
    test("era, base, prerequisite and progress are distinct"){
        val g=game()
        check(node(g,EngineTechnique.DOHC).state==TechniqueState.NEED_BASE)
        check(node(g,EngineTechnique.VVT).state==TechniqueState.NEED_ERA)
        g.study("Двигатель",0);repeat(2){g.advance()}
        check(node(g,EngineTechnique.DOHC).state==TechniqueState.AVAILABLE)
        g.studyTechnique(EngineTechnique.DOHC)
        check(node(g,EngineTechnique.DOHC).let{it.state==TechniqueState.IN_PROGRESS&&it.remaining==5})
        repeat(5){g.advance()}
        check(node(g,EngineTechnique.DOHC).state==TechniqueState.MASTERED)
        repeat(96-g.month){g.advance()}
        check(node(g,EngineTechnique.VVT).state==TechniqueState.AVAILABLE)
        check(node(g,EngineTechnique.BOOST_CONTROL).state==TechniqueState.NEED_TECHNIQUE)
    }
    test("tree does not change game and survives save restoration"){
        val g=game();g.study("Трансмиссия",0);repeat(2){g.advance()};g.studyTechnique(EngineTechnique.AUTO_GEAR)
        val before=g.cash;val tree=TechniqueTree.branches(g,"Трансмиссия")
        check(g.cash==before&&node(g,EngineTechnique.AUTO_GEAR).remaining==5)
        val h=Game.decode(g.edition,g.encode())
        check(TechniqueTree.branches(h,"Трансмиссия")==tree)
        repeat(5){g.advance();h.advance()}
        check(node(g,EngineTechnique.AUTO_GEAR).state==TechniqueState.MASTERED&&TechniqueTree.branches(g,"Трансмиссия")==TechniqueTree.branches(h,"Трансмиссия"))
    }
    println("$passed/3 Technique tree PASS")
}
