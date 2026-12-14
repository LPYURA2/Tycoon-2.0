package org.tycoon2.nativegame

fun commerceTests() {
    var passed=0
    fun test(name:String,block:()->Unit) { block();passed++;println("PASS commerce: $name") }
    fun world():Commerce=Commerce().apply { addCompany("A",10000);addCompany("B",20000);register("A","P1");register("B","Device");plant("A",100,200);plant("B",100);advance();check(produce("A","P1",100,20)==100) }
    test("reference demo: 80 of 100 processors") { val w=world();w.offer("o","A","B","P1",80,40);w.respond("o","B",true);check(w.balance("A")==11000L && w.balance("B")==16800L && w.stock("A","P1")==20 && w.stock("B","P1")==80) }
    test("no double sale") { val w=world();w.offer("o","A","B","P1",80,40);w.respond("o","B",true);check(runCatching{w.respond("o","B",true)}.isFailure);check(w.stock("B","P1")==80) }
    test("atomic failure stock and funds") { val w=world();for((id,q,p) in listOf(Triple("x",101,40),Triple("y",80,1000))){w.offer(id,"A","B","P1",q,p);check(runCatching{w.respond(id,"B",true)}.isFailure);check(w.offerState(id).state=="open")};check(w.balance("A")==7800L&&w.balance("B")==20000L&&w.stock("A","P1")==100) }
    test("seller ownership and consent") { val w=world();check(runCatching{w.offer("x","B","A","P1",1,1)}.isFailure);w.offer("o","A","B","P1",1,1);check(runCatching{w.respond("o","A",true)}.isFailure);w.respond("o","B",false);check(w.stock("A","P1")==100) }
    test("actual components and shared capacity") { val w=world();w.offer("o","A","B","P1",13,8);w.respond("o","B",true);check(w.produce("B","Device",10,5,mapOf("P1" to 2))==6);check(w.stock("B","P1")==1&&w.stock("B","Device")==6);check(w.produce("B","Device",10,5,mapOf("P1" to 2))==0);check(w.retail("B","Device",4,100)==4&&w.stock("B","Device")==2) }
    test("exact model not substituted") { val w=world();w.register("A","P2");w.advance();w.produce("A","P2",20,2);w.list("A","P2",1);check(w.source("B","P1",20,10)==0);check(w.produce("B","Device",10,5,mapOf("P1" to 2))==0) }
    test("voluntary sourcing and price ceiling") { val w=world();check(w.source("B","P1",20,10)==0);w.list("A","P1",11);check(w.source("B","P1",20,10)==0);w.list("A","P1",10);check(w.source("B","P1",20,10)==20);check(w.source("B","P1",20,10)==0) }
    test("contract consent and recurrence") { val w=world();w.propose("c","A","B","P1",20,8,2,"B");check(runCatching{w.respondContract("c","B",true)}.isFailure);w.advance();check(w.contractState("c").delivered==0);w.respondContract("c","A",true);repeat(2){w.advance()};check(w.contractState("c").state=="fulfilled"&&w.stock("B","P1")==40) }
    test("seller miss and priority") { val w=world();w.propose("c","A","B","P1",60,8,2,"A");w.respondContract("c","B",true);w.advance();check(w.stock("B","P1")==60);w.advance();val c=w.contractState("c");check(c.state=="ended_with_misses"&&c.delivered==1&&c.sellerMisses==1&&w.reliability("A")==66) }
    test("buyer miss not seller fault") { val w=world();w.propose("c","A","B","P1",30,1000,1,"A");w.respondContract("c","B",true);w.advance();check(w.contractState("c").buyerMisses==1&&w.stock("A","P1")==100&&w.reliability("A")==100) }
    test("capacity and overhead") { val w=world();check(w.produce("A","P1",1,20)==0);w.plant("A",100,100000);w.advance();check(w.produce("A","P1",10,20)==0);check(w.balance("A")==7800L) }
    test("invalid quantities") { val w=world();check(runCatching{w.offer("o","A","B","P1",0,1)}.isFailure);check(runCatching{w.produce("A","P1",1,1,mapOf("P1" to 1))}.isFailure);check(w.stock("A","P1")==100) }
    test("licensed manufacturing pays rights holder only for missing parts actually manufactured"){
        val c=Commerce();c.addCompany("Maker",0);c.addCompany("Buyer",1000);c.register("Maker","Engine");c.register("Buyer","Car");c.plant("Buyer",5);c.advance()
        c.deposit("Buyer","Engine",1)
        c.beginCashObservation("Maker")
        val n=c.produceIntegrated("Buyer","Car",5,100,mapOf("Engine" to 1),mapOf("Engine" to 200),mapOf("Engine" to 50))
        check(n==4&&c.stock("Buyer","Car")==4&&c.stock("Buyer","Engine")==0&&c.balance("Buyer")==0L&&c.balance("Maker")==150L)
        check(c.endCashObservation()==(150L to 0L))
        check(c.produceIntegrated("Buyer","Car",5,100,mapOf("Engine" to 1),mapOf("Engine" to 200),mapOf("Engine" to 50))==0&&c.balance("Maker")==150L)
    }
    println("$passed/13 Commerce PASS")
}
