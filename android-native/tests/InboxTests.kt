package org.tycoon2.nativegame

fun inboxTests(){
    var passed=0
    fun test(name:String,block:()->Unit){block();passed++;println("PASS inbox: $name")}
    fun world():Game=Game(Edition.automotive,"Player").apply{research();repeat(2){advance()};create("Car","Автомобиль",listOf(0,0,0),2000,10);repeat(2){advance()};progress("Car");progress("Car");advance()}
    test("no invented demand without production"){val g=Game(Edition.automotive,"Player");repeat(8){g.advance()};check(g.inbox().isEmpty())}
    test("incoming supply needs and consent"){val g=world();val entry=g.inbox().entries.first{it.value.proposer==Game.SUPPLIER};check(entry.value.offer.quantity==10&&entry.value.periods==3);val cash=g.cash;g.answerIncoming(entry.key,true);check(g.cash==cash&&g.contracts().getValue(entry.key).state=="active");g.advance();check(g.contracts().getValue(entry.key).delivered==1)}
    test("incoming buyer stock and refusal"){val g=world();val entry=g.inbox().entries.first{it.value.proposer==Game.RIVAL};check(entry.value.offer.quantity<=g.projects.single().stock);val cash=g.cash;g.answerIncoming(entry.key,false);check(g.cash==cash&&g.contracts().getValue(entry.key).state=="rejected");repeat(2){g.advance();check(g.inbox().values.none{it.proposer==Game.RIVAL})}}
    test("inbox persists and duplicate acceptance rejected"){val g=world();val h=Game.decode(g.edition,g.encode());check(g.inbox()==h.inbox());val id=h.inbox().keys.first();h.answerIncoming(id,true);check(runCatching{h.answerIncoming(id,true)}.isFailure)}
    test("buyer contract actual delivery"){val g=world();val e=g.inbox().entries.first{it.value.proposer==Game.RIVAL};g.answerIncoming(e.key,true);g.advance();check(g.contracts().getValue(e.key).delivered==1&&g.boughtProduct(Game.RIVAL,"Car")==e.value.offer.quantity)}
    println("$passed/5 Inbox PASS")
}
