package org.tycoon2.nativegame
import kotlin.math.abs
fun engineVisualTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS engine visual: $name")}
    test("dimensions follow design"){val a=EngineVisual(EngineDesign());val b=EngineVisual(EngineDesign(bore=85,stroke=85));check(b.blockLength>a.blockLength&&b.blockWidth>a.blockWidth&&b.blockHeight>a.blockHeight&&b.radius>a.radius)}
    test("four distinct bores"){val a=EngineVisual(EngineDesign());val c=a.cylinders(0.0);check(c.size==4&&c.zipWithNext().all{(x,y)->y.center-x.center==a.pitch})}
    test("inline four crank phase"){val a=EngineVisual(EngineDesign());val c=a.cylinders(0.0);check(abs(c[0].piston-a.design.stroke)<1e-8&&abs(c[1].piston)<1e-8&&c[0].piston==c[3].piston&&c[1].piston==c[2].piston);check(a.cylinders(180.0)[0].piston<1e-8)}
    test("period and finite piston motion"){val a=EngineVisual(EngineDesign());for(p in 0..360){val v=a.cylinders(p.toDouble());check(v.all{it.piston.isFinite()&&it.piston>=-1e-8&&it.piston<=a.design.stroke+1e-8});check(v.zip(a.cylinders(p+360.0)).all{(x,y)->abs(x.piston-y.piston)<1e-8});check(v.all{val rodY=it.piston+a.rod-a.radius-it.crankY;abs(kotlin.math.sqrt(it.crankX*it.crankX+rodY*rodY)-a.rod)<1e-8})}}
    test("valves and fuel reflect design"){val a=EngineVisual(EngineDesign());val b=EngineVisual(EngineDesign(valves=4,injection=true));check(a.valveLabel=="8V"&&b.valveLabel=="16V"&&a.cylinders(0.0).sumOf{it.valves}==8&&b.cylinders(0.0).sumOf{it.valves}==16&&b.fuelLabel.contains("EFI"))}
    test("saved engine yields same geometry"){val d=EngineDesign(bore=79,stroke=79,valves=4,injection=true);val a=EngineVisual(d);val b=EngineVisual(EngineDesign.decode(d.encode()));check(a.cylinders(53.0)==b.cylinders(53.0)&&a.blockLength==b.blockLength&&a.fuelLabel==b.fuelLabel)}
    println("$passed/6 Engine visual PASS")
}
