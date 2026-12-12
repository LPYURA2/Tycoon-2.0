package org.tycoon2.nativegame

data class MarketBid(val id:String,val company:String,val ceiling:Int,val weight:Int) {
    init { require(ceiling>=0 && weight>=0) }
}
object CompetitiveMarket {
    fun allocate(total:Int,bids:List<MarketBid>,limits:Map<String,Int>,tick:Int):Map<String,Int> {
        require(total>=0 && tick>=0 && bids.map{it.id}.distinct().size==bids.size && limits.values.all{it>=0})
        val sorted=bids.sortedBy{it.id};val groups=sorted.groupBy{it.company}.toSortedMap()
        require(groups.keys.all{it in limits})
        val result=sorted.associate{it.id to 0}.toMutableMap()
        val used=groups.keys.associateWith{0}.toMutableMap();val names=groups.keys.toList()
        fun rank(i:Int,n:Int)=Math.floorMod(i-tick%n,n)
        fun eligible(b:MarketBid)=b.weight>0 && result.getValue(b.id)<b.ceiling
        fun weight(company:String)=groups.getValue(company).filter(::eligible).maxOfOrNull{it.weight}?:0
        fun compare(a:Int,x:Int,b:Int,y:Int)=(a.toLong()*(y.toLong()+1)).compareTo(b.toLong()*(x.toLong()+1))
        repeat(total){
            val company=names.filter{used.getValue(it)<limits.getValue(it) && groups.getValue(it).any(::eligible)}.maxWithOrNull{a,b->
                val c=compare(weight(a),used.getValue(a),weight(b),used.getValue(b));if(c!=0)c else rank(names.indexOf(b),names.size).compareTo(rank(names.indexOf(a),names.size))
            }?:return result
            val bid=groups.getValue(company).filter(::eligible).maxWithOrNull{a,b->
                val c=compare(a.weight,result.getValue(a.id),b.weight,result.getValue(b.id));if(c!=0)c else rank(sorted.indexOf(b),sorted.size).compareTo(rank(sorted.indexOf(a),sorted.size))
            }!!
            result[bid.id]=result.getValue(bid.id)+1;used[company]=used.getValue(company)+1
        };return result
    }
}
