package org.tycoon2.nativegame

/** Physical inventory and integer-money transactions. No Android dependencies. */
class Commerce {
    data class Offer(val seller:String,val buyer:String,val product:String,val quantity:Int,val price:Int,val state:String="open")
    data class Contract(val offer:Offer,val proposer:String,val periods:Int,val state:String="proposed",val due:Int=0,val delivered:Int=0,val sellerMisses:Int=0,val buyerMisses:Int=0)
    data class Plant(val capacity:Int,val overhead:Int,val remaining:Int=0)
    private val wallets=linkedMapOf<String,Long>()
    private var observedCompany:String?=null
    private var observedIn=0L
    private var observedOut=0L
    internal fun beginCashObservation(company:String){require(company in wallets && observedCompany==null);observedCompany=company;observedIn=0;observedOut=0}
    internal fun endCashObservation():Pair<Long,Long>{require(observedCompany!=null);observedCompany=null;return observedIn to observedOut}
    private fun setBalance(company:String,next:Long){
        if(company==observedCompany){val change=next-balance(company);if(change>=0)observedIn=Math.addExact(observedIn,change)else observedOut=Math.addExact(observedOut,-change)}
        wallets[company]=next
    }

    private val stocks=linkedMapOf<Pair<String,String>,Int>()
    private val dealerStocks=linkedMapOf<Pair<String,String>,Int>()
    fun dealerStock(company:String,product:String)=dealerStocks[company to product]?:0
    private val exportStocks=linkedMapOf<Triple<String,String,Country>,Int>()
    fun exportStock(company:String,product:String,country:Country)=exportStocks[Triple(company,product,country)]?:0
    fun shipExport(company:String,product:String,country:Country,quantity:Int,freight:Int):Int {
        require(country!=Country.LOCAL && makers[product]==company && quantity>=0 && freight>0)
        val n=minOf(quantity,stock(company,product),(balance(company)/freight).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        val key=Triple(company,product,country);val next=Math.addExact(exportStock(company,product,country),n)
        debit(company,n.toLong()*freight);stocks[company to product]=stock(company,product)-n;exportStocks[key]=next;return n
    }
    fun retailExport(company:String,product:String,country:Country,demand:Int,price:Int):Int {
        require(country!=Country.LOCAL && makers[product]==company && demand>=0 && price>0)
        val n=minOf(exportStock(company,product,country),demand);val cash=Math.addExact(balance(company),n.toLong()*price)
        exportStocks[Triple(company,product,country)]=exportStock(company,product,country)-n;setBalance(company,cash);return n
    }
    private val makers=linkedMapOf<String,String>()
    private val plants=linkedMapOf<String,Plant>()
    private val offers=linkedMapOf<String,Offer>()
    private val contracts=linkedMapOf<String,Contract>()
    private val listings=linkedMapOf<String,Int>()
    var month=0; private set
    fun pay(from:String,to:String,amount:Long){require(from!=to && amount>0 && balance(from)>=amount);val next=Math.addExact(balance(to),amount);setBalance(from,balance(from)-amount);setBalance(to,next)}
    internal fun hasCompany(company:String)=company in wallets
    internal fun makerOf(product:String)=makers[product]
    /** Purchase an explicitly interchangeable supplier SKU into the standard parts ledger. */
    internal fun sourceEquivalent(buyer:String,sku:String,standard:String,target:Int,maxPrice:Int):Int {
        require(buyer in wallets && sku!=standard && standard in makers && sku in makers && target>=0 && maxPrice>0)
        val seller=makers.getValue(sku);val price=listings[sku]?:return 0
        if(seller==buyer||price>maxPrice)return 0
        val n=minOf((target-stock(buyer,standard)).coerceAtLeast(0),stock(seller,sku),(balance(buyer)/price).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        if(n==0)return 0
        val proceeds=n.toLong()*price;val nextCash=Math.addExact(balance(seller),proceeds);val nextStock=Math.addExact(stock(buyer,standard),n)
        stocks[seller to sku]=stock(seller,sku)-n;stocks[buyer to standard]=nextStock;setBalance(buyer,balance(buyer)-proceeds);setBalance(seller,nextCash);return n
    }
    fun balance(company:String)=wallets.getValue(company)
    fun stock(company:String,product:String)=stocks[company to product] ?: 0
    fun offerState(id:String)=offers.getValue(id)
    fun contractState(id:String)=contracts.getValue(id)
    fun addCompany(id:String,cash:Long) { require(id.isNotBlank() && id !in wallets && cash>=0); wallets[id]=cash }
    fun register(seller:String,product:String) { require(seller in wallets && product.isNotBlank() && product !in makers);makers[product]=seller }
    fun plantInfo(company:String)=plants.getValue(company)
    fun plant(company:String,capacity:Int,overhead:Int=0) { require(company in wallets && capacity>=0 && overhead>=0); plants[company]=Plant(capacity,overhead) }
    internal fun setPlantOverhead(company:String,overhead:Int){require(overhead>=0);plants[company]=plants.getValue(company).copy(overhead=overhead)}
    fun list(seller:String,product:String,price:Int?) { require(makers[product]==seller && (price==null || price>0));if(price==null)listings.remove(product)else listings[product]=price }
    private fun validate(o:Offer) { require(o.seller!=o.buyer && o.buyer in wallets && makers[o.product]==o.seller && o.quantity>0 && o.price>0) }
    private fun transfer(o:Offer) {
        validate(o);val total=o.quantity.toLong()*o.price;val s=stock(o.seller,o.product)
        require(s>=o.quantity && balance(o.buyer)>=total)
        val nextCash=Math.addExact(balance(o.seller),total);val nextStock=Math.addExact(stock(o.buyer,o.product),o.quantity)
        stocks[o.seller to o.product]=s-o.quantity;stocks[o.buyer to o.product]=nextStock
        setBalance(o.buyer,balance(o.buyer)-total);setBalance(o.seller,nextCash)
    }
    fun offer(id:String,seller:String,buyer:String,product:String,quantity:Int,price:Int) { require(id.isNotBlank() && id !in offers);val o=Offer(seller,buyer,product,quantity,price);validate(o);offers[id]=o }
    fun respond(id:String,buyer:String,accept:Boolean) { val o=offerState(id);require(o.state=="open" && o.buyer==buyer);if(accept)transfer(o);offers[id]=o.copy(state=if(accept)"accepted" else "rejected") }
    fun propose(id:String,seller:String,buyer:String,product:String,quantity:Int,price:Int,periods:Int,proposer:String) {
        require(id.isNotBlank() && id !in contracts && periods>0 && proposer in listOf(seller,buyer));val o=Offer(seller,buyer,product,quantity,price);validate(o);contracts[id]=Contract(o,proposer,periods)
    }
    fun respondContract(id:String,party:String,accept:Boolean) { val c=contractState(id);require(c.state=="proposed" && party!=c.proposer && party in listOf(c.offer.seller,c.offer.buyer));contracts[id]=c.copy(state=if(accept)"active" else "rejected",due=if(accept)month+1 else 0) }
    fun reliability(seller:String):Int { val c=contracts.values.filter{it.offer.seller==seller};val ok=c.sumOf{it.delivered.toLong()};val missed=c.sumOf{it.sellerMisses.toLong()};return ((ok+1)*100/(ok+missed+1)).toInt() }
    fun advance() {
        month=Math.addExact(month,1)
        // Contract priority: previously accumulated stock, before spot purchases or new production.
        for((id,c) in contracts.toSortedMap()) {
            if(c.state!="active" || c.due>month)continue
            val o=c.offer
            val next=when { stock(o.seller,o.product)<o.quantity -> c.copy(sellerMisses=c.sellerMisses+1);balance(o.buyer)<o.quantity.toLong()*o.price -> c.copy(buyerMisses=c.buyerMisses+1);else -> { transfer(o);c.copy(delivered=c.delivered+1) } }
            contracts[id]=next.copy(due=month+1,state=if(next.delivered+next.sellerMisses+next.buyerMisses==next.periods) { if(next.delivered==next.periods)"fulfilled" else "ended_with_misses" } else "active")
        }
        for((id,p) in plants.toSortedMap()) { val paid=balance(id)>=p.overhead;if(paid)setBalance(id,balance(id)-p.overhead);plants[id]=p.copy(remaining=if(paid)p.capacity else 0) }
    }
    /** Exact-model replenishment. No purchase without a voluntary listing. */
    fun source(buyer:String,product:String,target:Int,maxPrice:Int):Int {
        require(buyer in wallets && product in makers && target>=0 && maxPrice>0)
        val seller=makers.getValue(product);val price=listings[product] ?: return 0
        if(seller==buyer || price>maxPrice)return 0
        val n=minOf((target-stock(buyer,product)).coerceAtLeast(0),stock(seller,product),(balance(buyer)/price).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        if(n>0)transfer(Offer(seller,buyer,product,n,price));return n
    }
    /** Manufacture as many units as resources permit. Exact inputs consumed once. */
    fun produce(company:String,product:String,plan:Int,cost:Int,inputs:Map<String,Int> = emptyMap()):Int {
        require(makers[product]==company && plan>=0 && cost>0 && inputs.all{(p,n)->p in makers && p!=product && n>0})
        val plant=plants.getValue(company);var n=minOf(plan,plant.remaining,(balance(company)/cost).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        for((p,q) in inputs)n=minOf(n,stock(company,p)/q)
        val nextStock=Math.addExact(stock(company,product),n)
        for((p,q) in inputs)stocks[company to p]=stock(company,p)-n*q
        setBalance(company,balance(company)-n.toLong()*cost);stocks[company to product]=nextStock;plants[company]=plant.copy(remaining=plant.remaining-n);return n
    }
    /** Integrated workshop: use paid stock first, make missing licensed parts within this batch.
     * Manufacturing costs are paid only for missing parts; nothing is added to a supplier's wallet.
     * No separate parts inventory is created: intermediate parts are consumed in the same batch. */
    internal fun produceIntegrated(company:String,product:String,plan:Int,cost:Int,inputs:Map<String,Int>,licensed:Map<String,Int>,royalties:Map<String,Int> = emptyMap()):Int {
        require(makers[product]==company && plan>=0 && cost>0 && inputs.all{(p,n)->p in makers && p!=product && n>0})
        require(licensed.all{(p,c)->p in inputs && c>0})
        require(royalties.all{(p,r)->p in licensed&&r in 1..licensed.getValue(p)&&makers.getValue(p)!=company})
        val plant=plants.getValue(company)
        var upper=minOf(plan,plant.remaining,Int.MAX_VALUE-stock(company,product))
        for((p,q) in inputs)if(p !in licensed)upper=minOf(upper,stock(company,p)/q)
        fun bill(n:Int):Long=n.toLong()*cost+licensed.entries.sumOf{(p,c)->(n.toLong()*inputs.getValue(p)-stock(company,p)).coerceAtLeast(0)*c}
        var low=0;var high=upper
        while(low<high){val mid=low+((high.toLong()-low+1)/2).toInt();if(bill(mid)<=balance(company))low=mid else high=mid-1}
        val n=low;val charge=bill(n);val nextStock=Math.addExact(stock(company,product),n)
        val payments=linkedMapOf<String,Long>()
        for((p,r) in royalties){val recipient=makers.getValue(p);val made=(n.toLong()*inputs.getValue(p)-stock(company,p)).coerceAtLeast(0);payments[recipient]=Math.addExact(payments[recipient]?:0,Math.multiplyExact(made,r.toLong()))}
        val balances=payments.mapValues{(recipient,amount)->Math.addExact(balance(recipient),amount)}
        for((p,q) in inputs){val consumed=minOf(stock(company,p).toLong(),n.toLong()*q).toInt();stocks[company to p]=stock(company,p)-consumed}
        debit(company,charge);for((recipient,next) in balances)setBalance(recipient,next)
        stocks[company to product]=nextStock;plants[company]=plant.copy(remaining=plant.remaining-n);return n
    }
    /** Regional warehouse transfers use the same physical ledger, never a copy. */
    internal fun withdraw(company:String,product:String,n:Int){require(product in makers && n>0 && stock(company,product)>=n);stocks[company to product]=stock(company,product)-n}
    internal fun deposit(company:String,product:String,n:Int){require(company in wallets && product in makers && n>0);stocks[company to product]=Math.addExact(stock(company,product),n)}
    internal fun assembleRegional(company:String,product:String,plan:Int,cost:Int):Int {
        require(makers[product]==company && plan>=0 && cost>0)
        val p=plants.getValue(company);val n=minOf(plan,p.remaining,(balance(company)/cost).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        debit(company,n.toLong()*cost);plants[company]=p.copy(remaining=p.remaining-n);return n
    }
    /** Dedicated line capacity is allocated once by the campaign each month. */
    internal fun produceComponent(company:String,product:String,plan:Int,cost:Int,capacity:Int,overhead:Long):Int {
        require(makers[product]==company && plan>=0 && cost>0 && capacity>=0 && overhead>=0)
        if(balance(company)<overhead)return 0
        val n=minOf(plan,capacity,((balance(company)-overhead)/cost).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        val next=Math.addExact(stock(company,product),n)
        debit(company,overhead+n.toLong()*cost);stocks[company to product]=next;return n
    }
    /** Domestic shipment in the same game month; stock is moved, not copied. */
    fun shipToDealer(company:String,product:String,quantity:Int,freight:Int):Int {
        require(makers[product]==company && quantity>=0 && freight>0)
        val n=minOf(quantity,stock(company,product),(balance(company)/freight).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        val next=Math.addExact(dealerStock(company,product),n)
        debit(company,n.toLong()*freight);stocks[company to product]=stock(company,product)-n;dealerStocks[company to product]=next;return n
    }
    // Arrival from a regional inventory; Game owns the corresponding withdrawal and freight debit.
    internal fun receiveLocalDealer(company:String,product:String,country:Country?,quantity:Int){
        require(makers[product]==company && quantity>0 && country!=Country.LOCAL)
        if(country==null){val key=company to product;dealerStocks[key]=Math.addExact(dealerStock(company,product),quantity)}
        else{val key=Triple(company,product,country);exportStocks[key]=Math.addExact(exportStock(company,product,country),quantity)}
    }
    fun retailDealer(company:String,product:String,demand:Int,price:Int):Int {
        require(makers[product]==company && demand>=0 && price>0)
        val n=minOf(dealerStock(company,product),demand);val cash=Math.addExact(balance(company),n.toLong()*price)
        dealerStocks[company to product]=dealerStock(company,product)-n;setBalance(company,cash);return n
    }
    /** Retail of purchased goods: the reseller owns the stock, not the manufacturing registration. */
    internal fun retailPurchased(company:String,product:String,demand:Int,price:Int):Int{
        require(product in makers&&makers[product]!=company&&company in wallets&&demand>=0&&price>0)
        val n=minOf(stock(company,product),demand)
        val cash=Math.addExact(balance(company),n.toLong()*price)
        stocks[company to product]=stock(company,product)-n;setBalance(company,cash);return n
    }
    fun retail(company:String,product:String,demand:Int,price:Int):Int {
        require(makers[product]==company && demand>=0 && price>0);val n=minOf(stock(company,product),demand);val cash=Math.addExact(balance(company),n.toLong()*price);stocks[company to product]=stock(company,product)-n;setBalance(company,cash);return n
    }
    fun debit(company:String,amount:Long) { require(amount>=0 && balance(company)>=amount); setBalance(company,balance(company)-amount) }
    fun restoreOpening(company:String,product:String,quantity:Int) { require(month==0 && company in wallets && product in makers && quantity>=0); stocks[company to product]=quantity }
    fun restoreMonth(value:Int) { require(month==0 && value>=0);month=value }
    fun listingPrices()=listings.toMap()
    fun allContracts()=contracts.toMap()
    fun allOffers()=offers.toMap()
    fun encode():String {
        val p=java.util.Properties()
        fun rows(key:String,items:List<List<Any>>) { p.setProperty(key,items.size.toString());items.forEachIndexed { i,row -> row.forEachIndexed { j,v -> p.setProperty("$key.$i.$j",v.toString()) } } }
        p.setProperty("month",month.toString())
        rows("wallet",wallets.map{listOf(it.key,it.value)});rows("maker",makers.map{listOf(it.key,it.value)})
        rows("stock",stocks.map{listOf(it.key.first,it.key.second,it.value)});rows("dealer",dealerStocks.map{listOf(it.key.first,it.key.second,it.value)});rows("export",exportStocks.map{listOf(it.key.first,it.key.second,it.key.third.name,it.value)});rows("plant",plants.map{listOf(it.key,it.value.capacity,it.value.overhead,it.value.remaining)})
        rows("listing",listings.map{listOf(it.key,it.value)})
        fun fields(o:Offer)=listOf(o.seller,o.buyer,o.product,o.quantity,o.price,o.state)
        rows("offer",offers.map{listOf(it.key)+fields(it.value)})
        rows("contract",contracts.map{(id,c)->listOf(id)+fields(c.offer)+listOf(c.proposer,c.periods,c.state,c.due,c.delivered,c.sellerMisses,c.buyerMisses)})
        return java.io.StringWriter().also{p.store(it,null)}.toString()
    }
    companion object {
        fun decode(text:String):Commerce {
            val p=java.util.Properties().apply{load(java.io.StringReader(text))};val c=Commerce()
            fun get(k:String)=requireNotNull(p.getProperty(k))
            fun rows(k:String,n:Int,fn:(List<String>)->Unit){repeat(get(k).toInt().also{require(it>=0)}){i->fn(List(n){j->get("$k.$i.$j")})}}
            rows("wallet",2){c.addCompany(it[0],it[1].toLong())};rows("maker",2){c.register(it[1],it[0])}
            rows("stock",3){c.restoreOpening(it[0],it[1],it[2].toInt())}
            if(p.containsKey("dealer"))rows("dealer",3){val key=it[0] to it[1];val n=it[2].toInt();require(c.makers[it[1]]==it[0] && n>=0 && key !in c.dealerStocks);c.dealerStocks[key]=n}
            if(p.containsKey("export"))rows("export",4){val key=Triple(it[0],it[1],Country.valueOf(it[2]));val n=it[3].toInt();require(c.makers[it[1]]==it[0] && key.third!=Country.LOCAL && n>=0 && key !in c.exportStocks);c.exportStocks[key]=n}
            rows("plant",4){c.plant(it[0],it[1].toInt(),it[2].toInt());val left=it[3].toInt();require(left in 0..it[1].toInt());c.plants[it[0]]=c.plants.getValue(it[0]).copy(remaining=left)}
            rows("listing",2){c.list(c.makers.getValue(it[0]),it[0],it[1].toInt())}
            fun offer(a:List<String>)=Offer(a[1],a[2],a[3],a[4].toInt(),a[5].toInt(),a[6]).also{c.validate(it);require(it.state in listOf("open","accepted","rejected"))}
            rows("offer",7){require(it[0] !in c.offers);c.offers[it[0]]=offer(it)}
            rows("contract",14){a->val x=Contract(offer(a),a[7],a[8].toInt(),a[9],a[10].toInt(),a[11].toInt(),a[12].toInt(),a[13].toInt());require(a[0] !in c.contracts && x.proposer in listOf(x.offer.seller,x.offer.buyer) && x.periods>0 && x.state in listOf("proposed","active","rejected","fulfilled","ended_with_misses") && listOf(x.due,x.delivered,x.sellerMisses,x.buyerMisses).all{it>=0} && x.delivered.toLong()+x.sellerMisses+x.buyerMisses<=x.periods);c.contracts[a[0]]=x}
            c.restoreMonth(get("month").toInt());return c
        }
    }
}
