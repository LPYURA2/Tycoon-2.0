package org.tycoon2.nativegame

/** Fictional independent firms; country and costs are gameplay settings. */
data class SupplierFirm(val name:String,val country:Country,val roles:Set<String>,val capacity:Int,val openingCash:Long)
data class SupplierQuote(val seller:String,val country:Country,val part:String,val price:Int,val stock:Int)
internal object SupplierMarket {
    val firms=listOf(
        SupplierFirm("Helix Powertrain",Country.DE,setOf("Двигатель","Трансмиссия"),100,500000),
        SupplierFirm("Pacific Motion",Country.JP,setOf("Двигатель","Трансмиссия"),100,500000),
        SupplierFirm("Meridian Structures",Country.US,setOf("Кузов","Платформа"),100,500000))
    fun identity(f:SupplierFirm,owner:String)=if(f.name==owner)f.name+" · Supplier" else f.name
    fun sku(f:SupplierFirm,part:String)="supplier:${firms.indexOf(f)}:$part"
    fun cost(base:Int,f:SupplierFirm)=base*(if(f==firms[1])60 else 65)/100
    fun price(base:Int,stock:Int)=maxOf(1,base*(if(stock<10)105 else if(stock>30)85 else 95)/100)
}
