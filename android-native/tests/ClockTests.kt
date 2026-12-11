package org.tycoon2.nativegame

fun clockTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS clock: $name")}
    fun steps(c:GameClock,start:Long,count:Int,running:Boolean=true):Int=(1..count).count{c.sample(start+it*250,running)}
    test("fixed natural month"){val c=GameClock();c.rebase(0);check(steps(c,0,119)==0);check(c.sample(30000,true)&&c.elapsed==0L)}
    test("pause preserves fraction"){val c=GameClock();c.rebase(0);steps(c,0,60);check(c.elapsed==15000L);steps(c,15000,400,false);check(c.elapsed==15000L);c.rebase(115000);check(steps(c,115000,60)==1)}
    test("background no catchup"){val c=GameClock();c.rebase(0);steps(c,0,20);c.rebase(9000000);check(!c.sample(9000250,true)&&c.elapsed==5250L)}
    test("restore partial month"){val c=GameClock();c.restore(29000);c.rebase(1000);check(steps(c,1000,4)==1&&c.elapsed==0L)}
    test("no burst after stall"){val c=GameClock();c.rebase(0);check(!c.sample(100000,true)&&c.elapsed==2000L)}
    test("calendar days leap and regular"){val c=GameClock();c.restore(29999);check(c.day(0)==31&&c.day(1)==29&&c.day(13)==28&&c.day(3)==30)}
    test("full year and engine"){val c=GameClock();val g=Game(Edition.automotive,"Player");c.rebase(0);for(i in 1..1440)if(c.sample(i*250L,true))g.advance();check(g.month==12&&g.date=="01.2001")}
    println("$passed/7 Clock PASS")
}
