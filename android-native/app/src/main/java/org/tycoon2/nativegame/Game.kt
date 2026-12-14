package org.tycoon2.nativegame

import java.util.Properties
import java.io.StringReader
import java.io.StringWriter

enum class Edition(val kinds: List<String>) { automotive(listOf("Автомобиль")), technology(listOf("Смартфон", "Консоль")) }
data class Part(val role: String, val model: String, val cost: Int, val quality: Int)
data class Product(val name: String, val kind: String, val models: List<Int>, var price: Int, var plan: Int, val due: Int, var stage: Int = 0, var stock: Int = 0, var sold: Long = 0, var lastSold: Int = 0)
data class News(val month: Int, val text: String, val important: Boolean = false)

// Native slice, not yet a full port of the reference simulation.
class Game(val edition: Edition, val owner: String, val startYear:Int=2000, val progressive:Boolean=startYear==1980, val home:Country=Country.LOCAL, val starterChoice:Boolean=false, val extendedCatalog:Boolean=false,val licensedStart:Boolean=false,val historicalWorld:Boolean=false) {
    val historical get()=edition==Edition.automotive && startYear==1980
    private val studies=linkedMapOf<Pair<String,Int>,Int>()
    private val techniques=linkedMapOf<EngineTechnique,Int>()
    fun techniqueDue(t:EngineTechnique)=techniques[t]
    fun techniqueReady(t:EngineTechnique)=techniques[t]?.let{it<=month}==true
    fun techniqueAvailable(t:EngineTechnique)=extendedCatalog && month>=t.earliest && canDevelop(t.role,0) && (t.prerequisite?.let{techniqueReady(it)}?:true)
    fun studyTechnique(t:EngineTechnique){
        require(techniqueAvailable(t)&&t !in techniques&&cash>=t.cost){"Технология недоступна или недостаточно средств"}
        val due=Math.addExact(month,t.months);commerce.debit(owner,t.cost);techniques[t]=due
    }
    private fun engineAllowed(model:Int,d:EngineDesign,at:Int=month):Boolean {
        fun ready(t:EngineTechnique)=techniques[t]?.let{it<=at}==true
        val knowledge=studyDue("Двигатель",model)?.let{it<=at}==true
        return extendedCatalog && model in engineDesignModels && knowledge && (when(model){0->d.displacement in 1000..1600;1->d.displacement in 1601..2300;2->d.displacement in 1400..2400;3->d.displacement in 1600..2400;4->d.displacement in 2301..7000;else->d.displacement in 2401..7000}) && (d.diesel==(model==3)) && (d.turbo==(model in listOf(2,3,5))) && (!d.rotary||model==0) && (!d.diesel||ready(EngineTechnique.DIESEL)) && (d.layout.cylinders<=6||model>=4) && (!d.turbo||ready(EngineTechnique.TURBO)) && (d.layout.technique?.let{ready(it)}?:true) && (d.cam.technique?.let{ready(it)}?:true) && (!d.vvt||ready(EngineTechnique.VVT)) && (d.boostKpa==60||ready(EngineTechnique.BOOST_CONTROL)) &&
            (d.valves==2||ready(EngineTechnique.MULTIVALVE)) && (d.diesel||d.rotary||d.rpm<=6000&&d.compression<=100||ready(EngineTechnique.PRECISION)) && (!d.injection||ready(if(d.diesel)EngineTechnique.COMMON_RAIL else EngineTechnique.INJECTION))
    }
    val engineDesignModels get()=listOf(0,1,2,3,4,5)
    fun validateEngine(model:Int,d:EngineDesign){require(engineAllowed(model,d)){"Объём не соответствует семейству или не освоена технология"}}
    fun developEngine(name:String,model:Int,d:EngineDesign,price:Int,plan:Int){
        validateEngine(model,d);require(name.isNotBlank()&&name.length<=40&&name !in lines&&price in 1..1000000&&plan in 0..ComponentLine.CAPACITY&&cash>=d.investment)
        val due=Math.addExact(month,d.months);commerce.debit(owner,d.investment);lines[name]=ComponentLine(name,"Двигатель",model,due,d.unitCost,price,plan,engine=d)
    }
    private fun transmissionAllowed(model:Int,d:TransmissionDesign,at:Int=month):Boolean=extendedCatalog && d.fits(model) && (studyDue("Трансмиссия",model)?.let{it<=at}==true) && (d.type.technique?.let{techniques[it]?.let{due->due<=at}==true}?:true)
    fun validateTransmission(model:Int,d:TransmissionDesign){require(transmissionAllowed(model,d)){"Трансмиссия несовместима или технология не освоена"}}
    fun developTransmission(name:String,model:Int,d:TransmissionDesign,price:Int,plan:Int){
        validateTransmission(model,d);require(name.isNotBlank()&&name.length<=40&&name !in lines&&price in 1..1000000&&plan in 0..ComponentLine.CAPACITY&&cash>=d.investment)
        val due=Math.addExact(month,d.months);commerce.debit(owner,d.investment);lines[name]=ComponentLine(name,"Трансмиссия",model,due,d.unitCost,price,plan,transmission=d)
    }
    fun studyDue(role:String,model:Int):Int?=studies[role to model]
    fun canDevelop(role:String,model:Int):Boolean=if(starterChoice)studyDue(role,model)?.let{it<=month}==true else researched
    fun canDevelopAny(role:String?=null)=roles("Автомобиль").filter{role==null||it==role}.any{r->availableModels(r).any{canDevelop(r,it)}}
    private fun modelIds(role:String):IntRange {
        require(role in edition.kinds.flatMap{roles(it)})
        val count=if(extendedCatalog)HistoricalCatalog.families(role).size else 0
        return 0..(maxOf(2,count)-1)
    }
    fun family(role:String,model:Int):HistoricalFamily?=if(extendedCatalog)HistoricalCatalog.get(role,model) else null
    fun partLabel(role:String,model:Int):String {
        require(model in modelIds(role))
        return family(role,model)?.name ?: if(role=="Кузов") { if(model==0)"Седан" else "Хэтчбек" } else if(model==0)"Standard" else "Pro"
    }
    fun catalogLabel(id:String):String {
        val fields=id.split(':');if(fields.size!=3 || fields[0]!="part")return id
        val model=fields[2].toIntOrNull()?:return id
        return runCatching { fields[1]+" · "+partLabel(fields[1],model) }.getOrDefault(id)
    }
    fun studyCost(role:String,model:Int):Long {require(role in roles("Автомобиль") && model in modelIds(role));return when(model){0->2000;1->5000;else->7500}}
    fun studyMonths(model:Int):Int {require(model in 0..(if(extendedCatalog)7 else 1));return when(model){0->2;1->4;else->6}}
    fun study(role:String,model:Int){
        require(starterChoice && model in availableModels(role) && studyDue(role,model)==null && (role!="Кузов" || model in bodyRights)) {"Нужна доступная технология или право на кузов"}
        require(model==0 || role=="Кузов" || canDevelop(role,0)){"Сначала освойте базовое семейство"}
        val cost=studyCost(role,model);require(cash>=cost){"Недостаточно средств"};val due=Math.addExact(month,studyMonths(model));commerce.debit(owner,cost);studies[role to model]=due
    }
    fun bodyRightCost(model:Int):Long {require(model in modelIds("Кузов"));return when(model){0->12000;1->if(starterChoice)10000 else 16000;else->12000L+model*2000L}}
    /** Optional integrated production, separate from advanced engineering research. */
    var basicManufacturing=false;private set
    fun setBasicManufacturing(enabled:Boolean){require(!enabled||extendedCatalog);basicManufacturing=enabled}
    val starterBlueprints get()=if(licensedStart)listOf(0,1,2) else listOf(0,1)
    fun blueprintModels(body:Int):List<Int>{require(body in starterBlueprints);return listOf(body,if(body==2)1 else 0,0,0)}
    fun basicLicenceCost(body:Int):Long=if(basicManufacturing && body in starterBlueprints && body !in bodyRights)bodyRightCost(body) else 0L
    fun licenceCovers(role:String,model:Int):Boolean=bodyRights.filter{it in starterBlueprints}.any{b->roles("Автомобиль").zip(blueprintModels(b)).any{it.first==role&&it.second==model}}
    fun isBasicLicensed(role:String,model:Int):Boolean=basicManufacturing && licenceCovers(role,model)
    fun researchPath():List<ResearchStep> = roles("Автомобиль").flatMap{role->availableModels(role).map{m->
        val due=studyDue(role,m);val covered=licenceCovers(role,m);val ready=due==null&&(role!="Кузов"||m in bodyRights)&&(m==0||role=="Кузов"||canDevelop(role,0))
        ResearchStep(role,m,covered,due,canDevelop(role,m),ready)
    }}
    fun derive(name:String,source:String,price:Int,plan:Int){
        val original=products.first{it.name==source};require(original.stage==3);create(name,original.kind,original.models,price,plan,bodyAssignments[source],componentSelection(source),runningGear[source],if(extendedCatalog)source else null)
    }
    private val bodyRights=linkedSetOf<Int>()
    val ownedBodies get()=bodyRights.toSet()
    private val bodies=linkedMapOf<String,BodyProject>()
    private val bodyAssignments=linkedMapOf<String,String>()
    val bodyProjects get()=bodies.values.toList()
    fun bodyFor(name:String)=bodyAssignments[name]?.let{bodies.getValue(it)}
    fun developBody(name:String,shape:BodyShape){
        require((extendedCatalog||!shape.advancedStyle) && historical && canDevelop("Кузов",shape.base) && shape.base in bodyRights && name.isNotBlank() && name.length<=40 && name !in bodies)
        require(cash>=shape.developmentCost){"Недостаточно средств для разработки кузова"}
        commerce.debit(owner,shape.developmentCost);bodies[name]=BodyProject(name,shape,month+3)
    }
    fun designCost(kind:String,models:List<Int>,body:String?=null,selected:Map<String,String> = emptyMap(),gear:RunningGear?=null):Int {
        if(extendedCatalog && kind=="Автомобиль")require(HistoricalCatalog.compatible(models)){"Крупный двигатель требует усиленной платформы и трансмиссии; проверьте класс кузова и платформы"}
        if(gear!=null){require((extendedCatalog||!gear.advancedWheels&&gear.finish.isStandard) && historical && kind=="Автомобиль");estimateVehicle(models,body,gear,selected)}
        validateComponents(kind,models,selected)
        validatePlatformBody(models,body,selected)
        require(body==null || "Кузов" !in selected){"Модификация покупного кузова не применяется к собственной основе"}
        val base=cost(kind,models)+roles(kind).zip(models).sumOf{(r,m)->selected[r]?.let{lines.getValue(it).unitCost-partCost(r,m)}?:0}+(gear?.extraCost?:0);if(body==null)return base
        val b=bodies.getValue(body);require(historical && kind=="Автомобиль" && b.due<=month && models[0]==b.shape.base && b.shape.fits(models[1])){"Кузов не готов или несовместим с платформой"}
        return base+b.shape.extraCost
    }
    private fun productCost(p:Product,company:String)=if(company==owner)designCost(p.kind,p.models,bodyAssignments[p.name],componentSelection(p.name),runningGear[p.name]) else cost(p.kind,p.models)+(licensedEngine(p,company)?.let{it.unitCost+technologyLicensing.contract(company,p.name)!!.royalty-partCost("Двигатель",it.model)}?:0)
    private fun productQuality(p:Product,company:String,selected:Map<String,String> = if(company==owner)componentSelection(p.name)else licensedEngine(p,company)?.let{mapOf("Двигатель" to it.name)}?:emptyMap())=((parts(p.kind,p.models).sumOf{it.quality}+(selected["Двигатель"]?.let{lines.getValue(it).engine?.let{d->d.reliability-parts(p.kind,p.models).first{it.role=="Двигатель"}.quality}}?:0)+(if(company==owner)selected["Трансмиссия"]?.let{lines.getValue(it).transmission?.let{d->d.reliability-parts(p.kind,p.models).first{it.role=="Трансмиссия"}.quality}}?:0 else 0))/p.models.size+(if(company==owner)(bodyFor(p.name)?.shape?.qualityDelta?:0)+(runningGear[p.name]?.finish?.qualityDelta?:0) else 0)).coerceIn(1,100)
    private val lines=linkedMapOf<String,ComponentLine>()
    private val componentAssignments=linkedMapOf<String,Map<String,String>>()
    val componentLines get()=lines.values.toList()
    private var technologyLicensing=TechnologyLicensing()
    fun technologyRoyalty(name:String)=technologyLicensing.offer(name)
    fun technologyLicenses()=technologyLicensing.contracts()
    fun setTechnologyRoyalty(name:String,royalty:Int?){
        val l=lines.getValue(name)
        require(extendedCatalog&&historical&&edition==Edition.automotive&&l.engine!=null&&l.due<=month)
        technologyLicensing.setOffer(name,royalty)
    }
    private fun licensedEngine(p:Product,company:String)=technologyLicensing.contract(company,p.name)?.let{lines.getValue(it.component)}
    private fun considerTechnologyLicense(f:AutomakerState,p:Product){
        val family=p.models[2]
        val choice=technologyLicensing.proposals().entries.mapNotNull{(name,royalty)->
            val l=lines.getValue(name)
            if(l.engine!=null&&l.due<=month&&l.model==family&&l.unitCost.toLong()+royalty<=partCost("Двигатель",family))l to royalty else null
        }.minWithOrNull(compareBy<Pair<ComponentLine,Int>>{it.first.unitCost.toLong()+it.second}.thenByDescending{it.first.engine!!.reliability}.thenBy{it.first.name})?:return
        technologyLicensing.accept(f.name,p.name,choice.first.name)
        history+=News(month,"${f.name}: лицензия на двигатель ${choice.first.name} для ${p.name}")
    }
    fun componentChoices(role:String)=componentLines.filter{it.role==role && it.due<=month}
    fun componentSelection(name:String)=componentAssignments[name]?.toMap()?:emptyMap()
    private fun platformAllowed(model:Int,d:PlatformDesign,at:Int=month)=extendedCatalog&&d.fitsFamily(model)&&studyDue("Платформа",model)?.let{it<=at}==true
    fun validatePlatform(model:Int,d:PlatformDesign){require(platformAllowed(model,d)){"Платформа не соответствует семейству или технология не освоена"}}
    fun developPlatform(name:String,model:Int,d:PlatformDesign,price:Int,plan:Int){
        validatePlatform(model,d)
        require(name.isNotBlank()&&name.length<=40&&name !in lines&&price in 1..1000000&&plan in 0..ComponentLine.CAPACITY&&cash>=d.investment)
        val due=Math.addExact(month,d.months);commerce.debit(owner,d.investment)
        lines[name]=ComponentLine(name,"Платформа",model,due,d.unitCost,price,plan,platform=d)
    }
    private fun validatePlatformBody(models:List<Int>,body:String?,selected:Map<String,String>){
        selected["Платформа"]?.let{lines.getValue(it).platform}?.let{p->
            val shape=body?.let{bodies.getValue(it).shape}?:VehicleVisual.stock(models[0],models[1])
            require(p.fitsBody(shape)){"Колёсная база платформы и кузова несовместима"}
        }
    }
    fun developComponent(name:String,role:String,model:Int,price:Int,plan:Int){
        require(historical && canDevelop(role,model) && name.isNotBlank() && name.length<=40 && name !in lines && model in availableModels(role) && price in 1..1000000 && plan in 0..ComponentLine.CAPACITY)
        require(cash>=ComponentLine.INVESTMENT)
        commerce.debit(owner,ComponentLine.INVESTMENT)
        lines[name]=ComponentLine(name,role,model,month+4,partCost(role,model)*3/4,price,plan)
    }
    fun configureComponent(name:String,price:Int,plan:Int){require(price in 1..1000000 && plan in 0..ComponentLine.CAPACITY);val l=lines.getValue(name);lines[name]=l.copy(price=price,plan=plan);if(l.due<=month)commerce.list(owner,l.id,price)}
    private fun validateComponents(kind:String,models:List<Int>,selected:Map<String,String>){
        if(selected.isEmpty())return
        require(historical && kind=="Автомобиль")
        val spec=roles(kind).zip(models).toMap()
        for((role,name) in selected){val l=lines.getValue(name);require(l.role==role && l.model==spec[role] && l.due<=month){"Компонент не готов или несовместим"}}
        selected["Трансмиссия"]?.let{lines.getValue(it).transmission}?.let{d->val torque=selected["Двигатель"]?.let{lines.getValue(it).engine?.torque}?:listOf(120,190,250,280,400,600)[models[2]];require(torque<=d.torqueLimit){"Крутящий момент превышает предел трансмиссии"}}
    }
    private fun componentStep(){
        for(l in lines.values.toList())if(l.due<=month){
            if(l.due==month){commerce.register(owner,l.id);commerce.list(owner,l.id,l.price);history+=News(month,"$owner: линия ${l.name} введена в эксплуатацию")}
            commerce.produceComponent(owner,l.id,l.plan,l.unitCost,ComponentLine.CAPACITY,ComponentLine.OVERHEAD)
        }
    }
    private val runningGear=linkedMapOf<String,RunningGear>()
    fun gearFor(name:String)=runningGear[name]
    fun estimateVehicle(models:List<Int>,body:String?,gear:RunningGear,selected:Map<String,String> = emptyMap()):VehicleEstimate {
        validateComponents("Автомобиль",models,selected)
        validatePlatformBody(models,body,selected)
        return VehicleEngineering.estimate(models,body?.let{bodies.getValue(it).shape},gear,extendedCatalog,selected["Двигатель"]?.let{lines.getValue(it).engine},selected["Трансмиссия"]?.let{lines.getValue(it).transmission},selected["Платформа"]?.let{lines.getValue(it).platform})
    }
    fun vehicleEstimate(name:String):VehicleEstimate?=runningGear[name]?.let{gear->val p=products.first{it.name==name};estimateVehicle(p.models,bodyAssignments[name],gear,componentSelection(name))}
    // Initial domestic dealer channel. Distinct factory and dealership inventory.
    private val facilities=linkedMapOf<String,Facility>()
    private val plantAssignments=linkedMapOf<String,String>()
    private val plantOutput=linkedMapOf<String,Int>()
    val assemblySites get()=listOf(Facility("Мастерская",FacilityKind.ASSEMBLY,0,home))+readyFacilities(FacilityKind.ASSEMBLY)
    fun siteCapacity(name:String)=if(name=="Мастерская")10 else assemblySites.first{it.name==name}.units
    fun staffedSiteCapacity(name:String)=if(name=="Мастерская")10 else assemblySites.first{it.name==name}.staffedUnits
    val staffedAssemblyCapacity get()=if(historical)assemblySites.sumOf{staffedSiteCapacity(it.name)}else capacity
    val staffedDealerCapacity get()=10+readyFacilities(FacilityKind.DEALER).sumOf{it.staffedUnits}
    fun configureStaff(name:String,target:Int?){
        require(extendedCatalog&&historical)
        val f=facilities.getValue(name)
        require(f.due<=month&&(target==null||target in 0..f.units))
        facilities[name]=f.copy(staffTarget=target)
        if(f.kind==FacilityKind.ASSEMBLY)commerce.setPlantOverhead(owner,assemblyOverhead())
    }
    fun assignedSite(model:String)=plantAssignments[model]
    fun siteOutput(name:String)=plantOutput[name]
    fun assignSite(model:String,site:String?){
        require(extendedCatalog && products.any{it.name==model} && (site==null||assemblySites.any{it.name==site}))
        if(site==null)plantAssignments.remove(model) else plantAssignments[model]=site
    }
    var regionalLogistics=false;private set
    private val regionalStock=linkedMapOf<Pair<String,String>,Int>()
    private val shipments=mutableListOf<PlantShipment>()
    val inTransit get()=shipments.toList()
    fun enableRegionalLogistics(){require(extendedCatalog && historical);regionalLogistics=true}
    fun logisticsGoods()=(catalog().map{it.first}+componentLines.filter{it.due<=month}.map{it.id}+products.filter{it.stage==3}.map{productId(it.name)}).distinct()
    fun siteInventory(site:String,id:String):Int {
        require(assemblySites.any{it.name==site});return if(site=="Мастерская")inventory(id) else regionalStock[site to id]?:0
    }
    fun route(from:String,to:String):Pair<Int,Int>{
        val a=assemblySites.first{it.name==from};val b=assemblySites.first{it.name==to};require(from!=to)
        return tradeDuration(a.country,b.country) to tradeFreight(a.country,b.country)
    }
    private fun syncStock(id:String){products.firstOrNull{productId(it.name)==id}?.let{it.stock=inventory(id)}}
    fun dispatch(from:String,to:String,id:String,n:Int){
        require(regionalLogistics && id in logisticsGoods() && n>0 && siteInventory(from,id)>=n)
        val (duration,cost)=route(from,to);val due=Math.addExact(month,duration);val total=n.toLong()*cost
        require(cash>=total && siteInventory(to,id).toLong()+shipments.filter{it.to==to&&it.id==id}.sumOf{it.quantity.toLong()}+n<=Int.MAX_VALUE)
        if(from=="Мастерская")commerce.withdraw(owner,id,n) else regionalStock[from to id]=siteInventory(from,id)-n
        commerce.debit(owner,total);shipments+=PlantShipment(from,to,id,n,due);syncStock(id)
    }
    // Optional return route: finished cars use the same physical cargo and cash ledger.
    var automaticFinishedFreight=false;private set
    fun setAutomaticFinishedFreight(enabled:Boolean){
        require(!enabled || (extendedCatalog && regionalLogistics))
        automaticFinishedFreight=enabled
    }
    // Local factory-to-dealer deliveries share the ordinary monthly dealer freight capacity.
    var directDealerSupply=false;private set
    fun setDirectDealerSupply(enabled:Boolean){
        require(!enabled || (extendedCatalog && regionalLogistics))
        directDealerSupply=enabled
    }
    private val directDelivered=linkedMapOf<Country,Int>()
    private fun directDeliveryRoom(country:Country,capacity:Int)=(capacity-(directDelivered[country]?:0)).coerceAtLeast(0)
    var internationalDealerSupply=false;private set
    fun setInternationalDealerSupply(enabled:Boolean){
        require(!enabled || (extendedCatalog && regionalLogistics && home!=Country.LOCAL))
        internationalDealerSupply=enabled
    }
    private val dealerShipments=mutableListOf<DealerShipment>()
    val dealerInTransit get()=dealerShipments.toList()
    private fun dealerPending(name:String,country:Country)=dealerShipments.filter{it.model==name&&it.country==country}.sumOf{it.quantity.toLong()}
    private fun dealerGap(name:String,country:Country,target:Int)=
        (target.toLong()-marketStock(name,country)-dealerPending(name,country)).coerceAtLeast(0).toInt()
    private fun activeDealerCapacity(country:Country)=if(country==home)dealerOperating else foreignOperating[country]?:0
    private fun receiveDealerShipments(){
        directDelivered.clear()
        for(s in dealerShipments.toList()){
            if(s.due>month)continue
            val n=minOf(s.quantity,directDeliveryRoom(s.country,activeDealerCapacity(s.country)),Int.MAX_VALUE-marketStock(s.model,s.country))
            if(n<=0)continue
            commerce.receiveLocalDealer(owner,productId(s.model),if(s.country==home)null else s.country,n)
            val index=dealerShipments.indexOf(s)
            if(n==s.quantity)dealerShipments.removeAt(index) else dealerShipments[index]=s.copy(quantity=s.quantity-n)
            directDelivered[s.country]=(directDelivered[s.country]?:0)+n
        }
    }
    private fun supplyInternationalDealers(){
        if(!internationalDealerSupply)return
        val countries=marketCountries().filter{activeDealerCapacity(it)>0}
        val models=products.filter{it.stage==3}
        val sites=assemblySites.filter{it.name!="Мастерская"}
        for(i in countries.indices){
            val country=countries[(i+month%countries.size)%countries.size]
            val cap=activeDealerCapacity(country)
            val target=minOf(cap,dealerTargetFor(cap),addressableDemand(country))
            var room=cap
            for(j in models.indices){
                val p=models[(j+month%models.size)%models.size];if(!retailMarketEnabled(p.name,country))continue;val id=productId(p.name)
                for(site in sites.filter{it.country!=country}.sortedWith(compareBy<Facility>{tradeFreight(it.country,country)}.thenBy{tradeDuration(it.country,country)})){
                    val freight=tradeFreight(site.country,country)
                    val n=minOf(room,siteInventory(site.name,id),dealerGap(p.name,country,target),saleRoom(p.name),(cash/freight).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
                    if(n<=0)continue
                    val due=Math.addExact(month,tradeDuration(site.country,country))
                    regionalStock[site.name to id]=siteInventory(site.name,id)-n
                    commerce.debit(owner,n.toLong()*freight)
                    dealerShipments+=DealerShipment(site.name,country,p.name,n,due)
                    room-=n
                }
            }
        }
    }
    private fun supplyLocalDealers(){
        if(!directDealerSupply)return
        val sites=assemblySites.filter{it.name!="Мастерская"}
        val countries=sites.map{it.country}.distinct()
        val active=products.filter{it.stage==3}
        for(country in countries){
            val cap=if(country==home)dealerOperating else foreignOperating[country]?:0
            val target=minOf(dealerTargetFor(cap),addressableDemand(country))
            if(cap<=0 || target<=0 || active.isEmpty())continue
            val freight=tradeFreight(country,country)
            val rotated=active.indices.map{active[(it+month%active.size)%active.size]}
            for(p in rotated){
                if(!retailMarketEnabled(p.name,country))continue
                val id=productId(p.name)
                for(site in sites.filter{it.country==country}){
                    val n=minOf(siteInventory(site.name,id),directDeliveryRoom(country,cap),
                        dealerGap(p.name,country,target),saleRoom(p.name),
                        (cash/freight).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
                    if(n<=0)continue
                    commerce.receiveLocalDealer(owner,id,if(country==home)null else country,n)
                    regionalStock[site.name to id]=siteInventory(site.name,id)-n
                    commerce.debit(owner,n.toLong()*freight)
                    directDelivered[country]=(directDelivered[country]?:0)+n
                }
            }
        }
    }
    private fun collectFinishedCars(){
        if(!automaticFinishedFreight)return
        for(site in assemblySites.filter{it.name!="Мастерская"}){
            val (_,freight)=route(site.name,"Мастерская")
            for(p in products.filter{it.stage==3}){
                val id=productId(p.name)
                val pending=shipments.filter{it.to=="Мастерская"&&it.id==id}.sumOf{it.quantity.toLong()}
                val room=(Int.MAX_VALUE.toLong()-inventory(id)-pending).coerceAtLeast(0)
                val n=minOf(siteInventory(site.name,id).toLong(),cash/freight,room).toInt()
                if(n>0)dispatch(site.name,"Мастерская",id,n)
            }
        }
    }
    private fun receiveShipments(){
        for(s in shipments.filter{it.due<=month}){
            if(siteInventory(s.to,s.id).toLong()+s.quantity>Int.MAX_VALUE)continue
            if(s.to=="Мастерская")commerce.deposit(owner,s.id,s.quantity) else regionalStock[s.to to s.id]=siteInventory(s.to,s.id)+s.quantity
            shipments.remove(s);syncStock(s.id)
        }
    }
    private fun assembleAtRegionalSite(p:Product,site:Facility,target:Int):Int {
        val id=productId(p.name);val inputs=roles(p.kind).zip(p.models).map{(r,m)->componentSelection(p.name)[r]?.let{lines.getValue(it).id}?:partId(r,m)}
        val n=minOf(target,inputs.minOf{siteInventory(site.name,it)},Int.MAX_VALUE-siteInventory(site.name,id))
        val made=commerce.assembleRegional(owner,id,n,assemblyCost-site.assemblySaving+(bodyFor(p.name)?.shape?.extraCost?:0)+(runningGear[p.name]?.extraCost?:0))
        for(part in inputs)regionalStock[site.name to part]=siteInventory(site.name,part)-made
        regionalStock[site.name to id]=siteInventory(site.name,id)+made;return made
    }
    private fun siteExtraCost(site:Facility)=if(site.country==home)0 else tradeFreight(home,site.country)-100
    private val batches=linkedMapOf<String,ProductionBatch>()
    private val retailLimits=linkedMapOf<String,Int>()
    private val modelOutput=linkedMapOf<String,Int>()
    fun batchFor(name:String)=batches[name]
    fun retailLimit(name:String)=retailLimits[name]
    fun modelProduced(name:String)=modelOutput[name]
    private fun effectivePlan(p:Product)=minOf(p.plan,batches[p.name]?.remaining?:Int.MAX_VALUE)
    private val stockTargets=linkedMapOf<String,Int>()
    private val monthlyReports=mutableListOf<OperatingMonth>()
    val operationsHistory get()=monthlyReports.toList()
    fun stockTarget(name:String)=stockTargets[name]
    fun setStockTarget(name:String,target:Int?){require(extendedCatalog&&products.any{it.name==name}&&(target==null||target in 0..1000000));if(target==null)stockTargets.remove(name)else stockTargets[name]=target}
    fun finishedStock(name:String):Long {
        val id=productId(name);return inventory(id).toLong()+showroom(name)+marketCountries().filter{it!=home}.sumOf{marketStock(name,it).toLong()}+regionalStock.filterKeys{it.second==id}.values.sumOf{it.toLong()}+shipments.filter{it.id==id}.sumOf{it.quantity.toLong()}+dealerShipments.filter{it.model==name}.sumOf{it.quantity.toLong()}
    }
    private fun supplyPlan(p:Product)=minOf(effectivePlan(p),stockTargets[p.name]?.let{(it.toLong()-finishedStock(p.name)).coerceAtLeast(0).toInt()}?:Int.MAX_VALUE)
    fun operatingPlan(name:String)=products.first{it.name==name}.let{if(it.stage==3)supplyPlan(it)else 0}

    private fun saleRoom(name:String,already:Int=0)=(retailLimits[name]?.minus(already)?:Int.MAX_VALUE).coerceAtLeast(0)
    fun configureSeries(name:String,price:Int,monthly:Int,quantity:Int?=null,retail:Int?=null){
        require(extendedCatalog && price in 1..1000000 && monthly in 0..10000 && (quantity==null||quantity in 0..1000000) && (retail==null||retail in 0..10000))
        val p=products.first{it.name==name};p.price=price;p.plan=monthly
        if(quantity==null)batches.remove(name) else batches[name]=ProductionBatch(quantity,0)
        if(retail==null)retailLimits.remove(name) else retailLimits[name]=retail
    }
    fun updateSeries(name:String,price:Int,monthly:Int,retail:Int?){
        require(extendedCatalog && price in 1..1000000 && monthly in 0..10000 && (retail==null||retail in 0..10000))
        configure(name,price,monthly);if(retail==null)retailLimits.remove(name)else retailLimits[name]=retail
    }
    fun salesEstimate(name:String,price:Int,monthly:Int,remaining:Int?=null):SeriesEstimate{
        require(price in 1..1000000&&monthly in 0..10000&&(remaining==null||remaining>=0));val p=products.first{it.name==name}
        val cap=assignedSite(name)?.let{staffedSiteCapacity(it)}?:staffedAssemblyCapacity
        val site=assignedSite(name)?.let{n->assemblySites.first{it.name==n}};val unit=productCost(p,owner)+(site?.let{(if(regionalLogistics)0 else siteExtraCost(it))-it.assemblySaving}?:0);val count=minOf(monthly,cap,remaining?:Int.MAX_VALUE)
        return SeriesEstimate(count,unit,price,100,if(count==0||remaining==null)null else ((remaining.toLong()+count-1)/count).toInt())
    }
    private fun manufactureAtSites(p:Product):Int {
        var total=0;val plan=supplyPlan(p)
        for(site in assemblySites){
            if(assignedSite(p.name)?.let{it!=site.name}==true)continue
            val room=staffedSiteCapacity(site.name)-plantOutput.getValue(site.name)
            val target=minOf(room,plan-total);if(target<=0)continue
            val n=if(regionalLogistics && site.name!="Мастерская")assembleAtRegionalSite(p,site,target) else manufacture(p,owner,productId(p.name),target,siteExtraCost(site)-site.assemblySaving,site.name=="Мастерская")
            plantOutput[site.name]=plantOutput.getValue(site.name)+n;total+=n
        }
        return total
    }
    val facilityProjects get()=facilities.values.toList()
    private fun readyFacilities(kind:FacilityKind)=facilities.values.filter{it.kind==kind && it.due<=month}
    private fun extraCapacity(kind:FacilityKind)=readyFacilities(kind).sumOf{it.units}
    private fun assemblyOverhead()=800+readyFacilities(FacilityKind.ASSEMBLY).sumOf{it.runningCost}
    var lastAssemblyOutput:Int?=null;private set
    private var dealerOperating=10
    private val foreignOperating=linkedMapOf<Country,Int>()
    private val countrySales=linkedMapOf<Country,Int>()
    fun marketSales(country:Country)=countrySales[country]?:0
    data class MarketingCampaign(val model:String,val country:Country,val audience:CustomerGroup,val budget:Long,val months:Int,val start:Int,val observedMonths:Int=0,val audienceSales:Long=0,val audienceRevenue:Long=0){
        val end:Int get()=start+months-1
    }
    private val marketing=mutableListOf<MarketingCampaign>()
    fun campaigns(name:String)=marketing.filter{it.model==name&&it.end>=month}
    fun campaignHistory(name:String)=marketing.filter{it.model==name}.asReversed()
    fun marketingCountries(name:String)= (listOf(home)+marketCountries()).distinct().filter{territoryAvailable(it)&&marketCapacity(it)>0&&retailMarketEnabled(name,it)}
    fun startMarketing(name:String,country:Country,audience:CustomerGroup,budget:Long,months:Int){
        require(extendedCatalog&&historical&&customerMarkets&&products.any{it.name==name&&it.kind=="Автомобиль"&&it.stage==3})
        require(country in marketingCountries(name)){"Нет доступной розницы в выбранной стране"}
        require(budget in 1..1_000_000_000L&&months in 1..12&&month<=Int.MAX_VALUE-months)
        require(marketing.none{it.model==name&&it.country==country&&it.audience==audience&&it.end>month}){"Кампания ещё действует"}
        require(cash>=budget){"Недостаточно средств"}
        commerce.debit(owner,budget)
        marketing+=MarketingCampaign(name,country,audience,budget,months,month+1)
    }
    // Advertising changes competitive visibility, not engineering quality or purchase ceilings.
    fun marketingLift(name:String,country:Country,audience:CustomerGroup):Int{
        if(!retailMarketEnabled(name,country)||!territoryAvailable(country)||marketCapacity(country)<=0)return 0
        val campaign=marketing.firstOrNull{it.model==name&&it.country==country&&it.audience==audience&&month in it.start..it.end}?:return 0
        val audienceSize=CustomerMarket.demand(addressableDemand(country),country,month).getValue(audience)
        if(audienceSize==0)return 0
        val scale=maxOf(1L,marketReference(country).toLong()/100)*maxOf(1,audienceSize/10)
        return (campaign.budget/campaign.months/scale).coerceIn(0L,40L).toInt()
    }
    private val retailMarkets=linkedMapOf<String,Set<Country>>()
    /** null = existing automatic network policy; empty = no retail, B2B remains independent. */
    fun retailMarketsFor(name:String):Set<Country>?=retailMarkets[name]?.toSet()
    fun retailMarketEnabled(name:String,country:Country)=retailMarkets[name]?.contains(country)?:true
    fun setRetailMarkets(name:String,countries:Set<Country>?){
        require(extendedCatalog&&historical&&products.any{it.name==name&&it.kind=="Автомобиль"})
        require(countries==null||countries.all{it!=Country.LOCAL||it==home})
        if(countries==null)retailMarkets.remove(name)else retailMarkets[name]=countries.toSet()
    }
    fun marketCapacity(country:Country)=(if(country==home)10 else 0)+readyFacilities(FacilityKind.DEALER).filter{it.country==country}.sumOf{it.units}
    fun marketStock(name:String,country:Country)=if(country==home)commerce.dealerStock(owner,productId(name)) else commerce.exportStock(owner,productId(name),country)
    fun territoryAvailable(country:Country,tick:Int=month)=if(historicalWorld)HistoricalWorld.available(country,tick)else country.available(tick)
    fun marketCountries()=Country.entries.filter{it!=Country.LOCAL&&territoryAvailable(it)}
    fun territoryName(country:Country)=if(historicalWorld)HistoricalWorld.name(country,month)else country.nameAt(month)
    fun jurisdiction(country:Country)=if(historicalWorld)HistoricalWorld.jurisdiction(country,month)else country.nameAt(month)
    fun tradeFreight(from:Country,to:Country)=if(historicalWorld)HistoricalWorld.freight(from,to,month)else to.freightFrom(from)
    fun tradeDuration(from:Country,to:Country)=if(historicalWorld)HistoricalWorld.duration(from,to,month)else if(from.continent==to.continent)1 else 2
    fun worldEvents()=if(historicalWorld)HistoricalWorld.events.filter{it.month<=month}else emptyList()
    fun marketDemand(country:Country,tick:Int=month):Int {require(tick>=0);val base=baseDemand((tick.toLong()+country.offset).coerceAtMost(Int.MAX_VALUE.toLong()).toInt());return if(historicalWorld)HistoricalWorld.demand(country,base,tick)else country.demand(base,tick)}
    fun marketReference(country:Country)=if(historicalWorld)HistoricalWorld.reference(country,month)else country.reference(month)
    var lifecycleMarkets=false;private set
    private val predecessors=linkedMapOf<String,String>()
    fun predecessor(name:String)=predecessors[name]
    fun enableLifecycleMarkets(){require(extendedCatalog);enableCustomerMarkets();lifecycleMarkets=true}
    var competitivePricing=false;private set
    fun enableCompetitivePricing(){require(extendedCatalog);enableLifecycleMarkets();competitivePricing=true}
    private fun marketAppeal(group:CustomerGroup,v:VehicleEstimate,body:Int,quality:Int,price:Int,reference:Int):Int{
        val raw=CustomerMarket.appeal(group,body,v,quality,price,reference)
        return if(competitivePricing)CustomerMarket.priceAdjustedAppeal(group,raw,price,reference)else raw
    }
    fun modelFit(name:String,group:CustomerGroup):ModelFit {val p=products.first{it.name==name};return ModelLifecycle.fit(group,customerVehicle(p,owner),productQuality(p,owner),month)}
    fun alternativeFit(name:String,group:CustomerGroup,role:String,model:Int):ModelFit{
        val p=products.first{it.name==name};val i=roles(p.kind).indexOf(role)
        require(extendedCatalog&&i>0&&model in availableModels(role))
        val models=p.models.toMutableList().apply{set(i,model)}.toList()
        require(HistoricalCatalog.compatible(models))
        val selected=componentSelection(name)-role
        val v=estimateVehicle(models,bodyFor(name)?.name,gearFor(name)?:RunningGear(),selected)
        return ModelLifecycle.fit(group,v,productQuality(p.copy(models=models),owner,selected),month)
    }
    var customerMarkets=false;private set
    fun enableCustomerMarkets(){require(extendedCatalog);customerMarkets=true}
    var internationalMarkets=false;private set
    private val worldSales=linkedMapOf<Pair<Country,String>,Int>()
    fun enableInternationalMarkets(){require(extendedCatalog&&home!=Country.LOCAL);internationalMarkets=true;enableCustomerMarkets()}
    fun addressableDemand(country:Country)=if(internationalMarkets||country==home)marketDemand(country) else marketDemand(country)/3
    fun customerDemand(country:Country)=CustomerMarket.demand(addressableDemand(country),country,month)
    fun marketParticipants(country:Country):Map<String,Int> = worldSales.filterKeys{it.first==country}.mapKeys{it.key.second}
    fun worldRetail(country:Country)=marketParticipants(country).values.sum()
    fun automakerNetwork(company:String):Pair<Country,Int>?=automakers.first{it.name==company}.let{f->f.exportCountry?.let{it to f.exportDue}}
    fun automakerMarketStock(company:String,name:String,country:Country):Int {val f=automakers.first{it.name==company};val id=aiId(f,name);return if(country==home)commerce.dealerStock(company,id)else commerce.exportStock(company,id,country)}
    private fun headquarters(company:String)=automakers.firstOrNull{it.name==company}?.spec?.country?:home
    private fun aiMarketStep(){for(f in automakers){
        if(f.exportCountry==null&&f.models.sumOf{it.sold}>=30&&commerce.balance(f.name)>=70000){
            val country=marketCountries().filter{it!=f.spec.country}.maxByOrNull{marketDemand(it).toLong()*marketReference(it)/(tradeFreight(f.spec.country,it)+500)}?:continue
            commerce.debit(f.name,20000);f.exportCountry=country;f.exportDue=Math.addExact(month,2);history+=News(month,"${f.name}: открытие сети в ${territoryName(country)} через 2 мес.")
        }
    }}
    private fun clearWorldMarket(demand:MutableMap<String,Int>,wholesale:Map<String,Int>){
        aiMarketStep();val rows=marketRows();lastRetail.clear();countrySales.clear();worldSales.clear()
        val countries=marketCountries();val totals=linkedMapOf<String,Int>()
        for(i in countries.indices){val country=countries[(i+month%countries.size)%countries.size];val limits=linkedMapOf<String,Int>()
            val playerCap=if(country==home)dealerOperating else foreignOperating[country]?:0;if(playerCap>0)limits[owner]=playerCap
            if(country==home)limits[RIVAL]=40
            for(f in automakers){if(country==f.spec.country)limits[f.name]=f.spec.capacity else if(f.exportCountry==country&&f.exportDue<=month){if(commerce.balance(f.name)>=300){commerce.debit(f.name,300);limits[f.name]=20}}
                // Old showroom stock remains where it was; no new deliveries without an active network.
                else if(country==home&&f.models.any{commerce.dealerStock(f.name,aiId(f,it.name))>0})limits[f.name]=f.spec.capacity
            }
            if(limits.isEmpty())continue
            fun stock(company:String,id:String)=if(country==home)commerce.dealerStock(company,id)else commerce.exportStock(company,id,country)
            val candidates=rows.filter{it.first in limits&&(it.first!=owner||retailMarketEnabled(it.third.name,country))}
            for((company,cap) in limits){val f=automakers.firstOrNull{it.name==company};if(f!=null&&country!=f.spec.country&&!(f.exportCountry==country&&f.exportDue<=month))continue
                val freight=tradeFreight(headquarters(company),country);val target=if(company==owner)dealerTargetFor(cap) else cap;val budget=minOf((if(company==owner)directDeliveryRoom(country,cap)else cap).toLong(),commerce.balance(company)/freight).toInt()
                val bids=candidates.filter{it.first==company}.map{(_,id,p)->MarketBid(id,company,minOf(commerce.stock(company,id),if(company==owner)dealerGap(p.name,country,target)else (target-stock(company,id)).coerceAtLeast(0),if(company==owner)saleRoom(p.name,totals[id]?:0)else Int.MAX_VALUE),1)}
                for((id,n) in CompetitiveMarket.allocate(budget,bids,mapOf(company to budget),month))if(n>0)check((if(country==home)commerce.shipToDealer(company,id,n,freight)else commerce.shipExport(company,id,country,n,freight))==n)
            }
            val resale=if(country==home)resaleRows().filter{commerce.stock(RIVAL,productId(it.third.name))>0}else emptyList()
            val retailCandidates=candidates+resale
            val total=marketDemand(country);val allocation=allocateCustomers(retailCandidates,country,total,limits){company,id,p->
                if(id.startsWith("resale:"))commerce.stock(company,productId(p.name)) else minOf(stock(company,id),if(company==owner)saleRoom(p.name,totals[id]?:0)else Int.MAX_VALUE)}
            for((company,id,p) in retailCandidates){
                val n=allocation.getValue(id)
                val sold=if(id.startsWith("resale:"))commerce.retailPurchased(company,productId(p.name),n,p.price)else if(country==home)commerce.retailDealer(company,id,n,p.price)else commerce.retailExport(company,id,country,n,p.price)
                check(sold==n);totals[id]=(totals[id]?:0)+n;val key=country to company;worldSales[key]=(worldSales[key]?:0)+n;if(company==owner)countrySales[country]=(countrySales[country]?:0)+n
            }
            if(country==home)demand["Автомобиль"]=total-allocation.values.sum()
        }
        for((company,id,p) in rows){val n=totals[id]?:0;lastRetail[id]=n;recordSale(p,company,id,n,if(company==owner)wholesale[id]?:0 else 0)}
        for((id,n) in totals)if(id.startsWith("resale:")&&n>0)lastRetail[id]=n
    }
    private fun customerVehicle(p:Product,company:String)=if(company==owner)estimateVehicle(p.models,bodyAssignments[p.name],runningGear[p.name]?:RunningGear(),componentSelection(p.name)) else VehicleEngineering.estimate(p.models,null,RunningGear(),true,licensedEngine(p,company)?.engine)
    fun customerAppeal(name:String,country:Country,price:Int=products.first{it.name==name}.price):Map<CustomerGroup,Int>{require(price>0);val p=products.first{it.name==name};val v=customerVehicle(p,owner);return CustomerGroup.entries.associateWith{val score=serviceAdjusted(marketAppeal(it,v,p.models[0],productQuality(p,owner),price,marketReference(country)),p,owner);if(lifecycleMarkets)maxOf(1,score*modelFit(name,it).percent/100)else score}}
    /** Upper bound before rival allocation, stock, other models and delivery. Never a sales promise. */
    fun retailPotential(name:String,country:Country,price:Int):Int{
        require(extendedCatalog&&historical&&customerMarkets&&price in 1..1000000)
        val p=products.first{it.name==name};require(p.kind=="Автомобиль")
        if(!territoryAvailable(country)||marketCapacity(country)<=0)return 0
        val v=customerVehicle(p,owner);val quality=productQuality(p,owner);val reference=marketReference(country)
        val groups=CustomerMarket.demand(addressableDemand(country),country,month)
        val ceiling=CustomerGroup.entries.sumOf{group->
            val raw=serviceAdjusted(marketAppeal(group,v,p.models[0],quality,price,reference),p,owner)
            val base=DemandModel.quota(groups.getValue(group),raw,memory.weight(productId(name)),CustomerMarket.willingness(group,reference),price,true)
            if(lifecycleMarkets)ModelLifecycle.fit(group,v,quality,month).quota(base)else base
        }
        return minOf(ceiling,marketCapacity(country))
    }
    private fun allocateCustomers(rows:List<Triple<String,String,Product>>,country:Country,total:Int,limits:Map<String,Int>,stock:(String,String,Product)->Int):Map<String,Int>{
        val groups=CustomerMarket.demand(total,country,month);val reference=marketReference(country)
        val offers=rows.map{(company,id,p)->val maker=if(id.startsWith("resale:"))owner else company;val v=customerVehicle(p,maker);val quality=productQuality(p,maker);val raw=CustomerGroup.entries.associateWith{serviceAdjusted(marketAppeal(it,v,p.models[0],quality,p.price,reference),p,maker)};val fit=CustomerGroup.entries.associateWith{ModelLifecycle.fit(it,v,quality,month)};val scores=raw.mapValues{(group,score)->if(lifecycleMarkets)maxOf(1,score*fit.getValue(group).percent/100)else score};val ceilings=CustomerGroup.entries.associateWith{g->val base=DemandModel.quota(groups.getValue(g),raw.getValue(g),memory.weight(id.removePrefix("resale:")),CustomerMarket.willingness(g,reference),p.price,true);if(lifecycleMarkets)fit.getValue(g).quota(base)else base};val visibility=if(company==owner)scores.mapValues{(group,score)->score*(100+marketingLift(p.name,country,group))/100}else scores;CustomerOffer(id,company,stock(company,id,p),visibility,ceilings)}
        return CustomerMarket.allocate(groups,offers,limits,month){group,sales->
            for((company,id,p) in rows)if(company==owner){
                val i=marketing.indexOfFirst{it.model==p.name&&it.country==country&&it.audience==group&&month in it.start..it.end}
                if(i>=0){val campaign=marketing[i];val sold=sales.getValue(id).toLong()
                    marketing[i]=campaign.copy(audienceSales=campaign.audienceSales+sold,audienceRevenue=campaign.audienceRevenue+sold*p.price)
                }
            }
        }
    }
    private fun exportMarkets(rows:List<Triple<String,String,Product>>):Map<String,Int>{
        val totals=linkedMapOf<String,Int>();val markets=foreignOperating.keys.sortedBy{it.name};if(markets.isEmpty())return totals
        for(i in markets.indices){val country=markets[(i+month%markets.size)%markets.size];val cap=foreignOperating.getValue(country);val models=rows.filter{it.first==owner&&retailMarketEnabled(it.third.name,country)}
            val freight=tradeFreight(home,country);val budget=minOf(directDeliveryRoom(country,cap).toLong(),cash/freight).toInt()
            val dispatch=models.map{(_,id,p)->MarketBid(id,owner,minOf(commerce.stock(owner,id),dealerGap(p.name,country,dealerTargetFor(cap)),saleRoom(p.name,totals[id]?:0)),1)}
            for((id,n) in CompetitiveMarket.allocate(budget,dispatch,mapOf(owner to budget),month))if(n>0)check(commerce.shipExport(owner,id,country,n,freight)==n)
            // Addressable export demand is only a portion of the illustrative local market.
            val total=marketDemand(country)/3
            val bids=models.map{(_,id,p)->val q=DemandModel.quota(total,productQuality(p,owner),memory.weight(id),marketReference(country),p.price,true);MarketBid(id,owner,minOf(q,commerce.exportStock(owner,id,country),saleRoom(p.name,totals[id]?:0)),q)}
            val allocation=if(customerMarkets)allocateCustomers(models,country,total,mapOf(owner to cap)){_,id,p->minOf(commerce.exportStock(owner,id,country),saleRoom(p.name,totals[id]?:0))}else CompetitiveMarket.allocate(total,bids,mapOf(owner to cap),month)
            for((_,id,p) in models){val n=allocation.getValue(id);check(commerce.retailExport(owner,id,country,n,p.price)==n);totals[id]=(totals[id]?:0)+n}
            countrySales[country]=allocation.values.sum()
        };return totals
    }
    fun buildFacility(name:String,kind:FacilityKind,country:Country=home){
        require(territoryAvailable(country) && (country==home || home!=Country.LOCAL && country!=Country.LOCAL && (kind==FacilityKind.DEALER||extendedCatalog)))
        require(historical && name.isNotBlank() && name.length<=40 && name !in facilities && name !in listOf("Мастерская", "Первый автосалон"))
        require(facilities.size < (Int.MAX_VALUE-1000)/1200 && facilities.values.sumOf{it.reservedOverhead}+kind.overhead<=Int.MAX_VALUE-1000L && cash>=kind.investment)
        val due=Math.addExact(month,kind.months);commerce.debit(owner,kind.investment);facilities[name]=Facility(name,kind,due,country)
    }
    fun expandFacility(name:String){
        require(extendedCatalog && historical)
        val f=facilities.getValue(name)
        require(f.due<=month && f.expansionDue==null && cash>=f.expansionCost)
        require(facilities.values.sumOf{it.reservedOverhead}+f.expansionOverhead<=Int.MAX_VALUE-1000L)
        val due=Math.addExact(month,f.expansionMonths)
        commerce.debit(owner,f.expansionCost)
        facilities[name]=f.copy(expansionDue=due)
    }
    fun trainFacility(name:String){
        require(extendedCatalog&&historical)
        val f=facilities.getValue(name)
        require(f.due<=month && !f.trained && f.trainingDue==null && f.staff>0 && cash>=f.trainingCost)
        val due=Math.addExact(month,f.trainingMonths)
        commerce.debit(owner,f.trainingCost)
        facilities[name]=f.copy(trainingDue=due)
    }
    fun modernizeFacility(name:String){
        require(extendedCatalog&&historical)
        val f=facilities.getValue(name)
        require(f.kind==FacilityKind.ASSEMBLY && f.due<=month && !f.modernized && f.modernizationDue==null && cash>=f.modernizationCost)
        val due=Math.addExact(month,f.modernizationMonths)
        commerce.debit(owner,f.modernizationCost)
        facilities[name]=f.copy(modernizationDue=due)
    }
    private fun finishFacilities(){
        val finished=facilities.values.filter{it.due==month}
        val expanded=facilities.values.filter{it.expansionDue==month}
        for(f in expanded){
            facilities[f.name]=f.copy(expansions=Math.addExact(f.expansions,1),expansionDue=null)
            history+=News(month,"$owner: ${f.name} — новые мощности введены (+10 машин/мес.)")
        }
        for(f in facilities.values.toList()){
            if(f.trainingDue==month){facilities[f.name]=facilities.getValue(f.name).copy(trained=true,trainingDue=null);history+=News(month,"$owner: ${f.name} — обучение завершено")}
            if(f.modernizationDue==month){facilities[f.name]=facilities.getValue(f.name).copy(modernized=true,modernizationDue=null);history+=News(month,"$owner: ${f.name} — модернизация завершена")}
        }
        if((finished+expanded).any{it.kind==FacilityKind.ASSEMBLY})commerce.plant(owner,capacity,assemblyOverhead())
        for(f in finished)history+=News(month,"$owner: ${f.name} введён в эксплуатацию")
    }
    private fun operateDealers(){
        dealerOperating=10;foreignOperating.clear()
        for(f in readyFacilities(FacilityKind.DEALER))if(cash>=f.runningCost){commerce.debit(owner,f.runningCost.toLong());if(f.country==home)dealerOperating+=f.staffedUnits else foreignOperating[f.country]=(foreignOperating[f.country]?:0)+f.staffedUnits}
    }
    private var dealerPlan=10
    var automaticDealerSupply=false;private set
    fun setAutomaticDealerSupply(enabled:Boolean){require(extendedCatalog);automaticDealerSupply=enabled}
    private fun dealerTargetFor(cap:Int)=if(automaticDealerSupply)cap else dealerPlan

    val dealerTarget get()=dealerPlan
    val dealerCapacity get()=10+extraCapacity(FacilityKind.DEALER)
    fun configureDealer(target:Int){require(historical && target in 0..dealerCapacity);dealerPlan=target}
    fun showroom(name:String)=commerce.dealerStock(owner,productId(name))
    private val lastRetail=linkedMapOf<String,Int>()
    val retailReportAvailable get()=historical && lastRetail.isNotEmpty()
    fun retailLast(name:String,rival:Boolean=false)=lastRetail[if(rival)rivalId(name) else productId(name)]?:0
    val retailTotal get()=lastRetail.values.sum()
    /** Public catalogue comparison, not a forecast and not proof of local availability. */
    fun marketComparison(country:Country,group:CustomerGroup):List<MarketComparisonRow>{
        require(extendedCatalog&&historical&&territoryAvailable(country))
        val reference=marketReference(country)
        val resale=if(country==home)resaleRows().filter{commerce.stock(RIVAL,productId(it.third.name))>0||wholesaleResoldLast(it.third.name)>0}else emptyList()
        return (marketRows()+resale).map{(company,id,p)->
            val maker=if(id.startsWith("resale:"))owner else company
            val v=customerVehicle(p,maker);val quality=productQuality(p,maker)
            val fit=ModelLifecycle.fit(group,v,quality,month)
            val raw=serviceAdjusted(marketAppeal(group,v,p.models[0],quality,p.price,reference),p,maker)
            val appeal=if(lifecycleMarkets)maxOf(1,raw*fit.percent/100)else raw
            MarketComparisonRow(company,p.name+(if(id.startsWith("resale:"))" · перепродажа"else ""),p.price,appeal,fit.percent,lastRetail[id]?:0,company==owner)
        }.sortedWith(compareByDescending<MarketComparisonRow>{it.appeal}.thenBy{it.price}.thenBy{it.company}.thenBy{it.model})
    }
    fun marketShare(country:Country):List<MarketShareRow>{
        require(internationalMarkets&&territoryAvailable(country))
        val total=worldRetail(country)
        return marketParticipants(country).map{(company,n)->MarketShareRow(company,n,total,company==owner)}
            .sortedWith(compareByDescending<MarketShareRow>{it.units}.thenBy{it.company})
    }
    private fun marketRows()=products.filter{it.stage==3}.map{Triple(owner,productId(it.name),it)}+rivalProducts.filter{it.stage==3}.map{Triple(RIVAL,rivalId(it.name),it)}+automakers.flatMap{f->f.models.filter{it.stage==3}.map{Triple(f.name,aiId(f,it.name),it)}}
    private fun clearMarket(demand:MutableMap<String,Int>,wholesale:Map<String,Int>){
        if(internationalMarkets){clearWorldMarket(demand,wholesale);return}
        val rows=marketRows();lastRetail.clear();countrySales.clear();val limits=mapOf(owner to dealerOperating,RIVAL to 40)+automakers.associate{it.name to it.spec.capacity}
        for((company,cap) in limits){
            val target=if(company==owner)dealerTargetFor(cap) else cap
            val bids=rows.filter{it.first==company&&(company!=owner||retailMarketEnabled(it.third.name,home))}.map{(_,id,p)->MarketBid(id,company,minOf(commerce.stock(company,id),if(company==owner)dealerGap(p.name,home,target)else (target-commerce.dealerStock(company,id)).coerceAtLeast(0),if(company==owner)saleRoom(p.name)else Int.MAX_VALUE),1)}
            val budget=minOf((if(company==owner)directDeliveryRoom(home,cap)else cap).toLong(),commerce.balance(company)/100).toInt()
            for((id,n) in CompetitiveMarket.allocate(budget,bids,mapOf(company to budget),month))if(n>0)check(commerce.shipToDealer(company,id,n,100)==n)
        }
        val exports=exportMarkets(rows)
        for(kind in edition.kinds){
            val candidates=rows.filter{it.third.kind==kind};val total=demand.getValue(kind)
            val bids=candidates.map{(company,id,p)->val q=DemandModel.quota(total,productQuality(p,company),memory.weight(id),referencePrice,p.price,true);MarketBid(id,company,minOf(q,commerce.dealerStock(company,id),if(company==owner){if(retailMarketEnabled(p.name,home))saleRoom(p.name,exports[id]?:0)else 0}else Int.MAX_VALUE),q)}
            val allocation=if(customerMarkets)allocateCustomers(candidates,home,total,limits){company,id,p->minOf(commerce.dealerStock(company,id),if(company==owner){if(retailMarketEnabled(p.name,home))saleRoom(p.name,exports[id]?:0)else 0}else Int.MAX_VALUE)}else CompetitiveMarket.allocate(total,bids,limits,month)
            for((company,id,p) in candidates.sortedBy{it.second}){val n=allocation.getValue(id);check(commerce.retailDealer(company,id,n,p.price)==n);val exported=exports[id]?:0;lastRetail[id]=n+exported;if(company==owner)countrySales[home]=(countrySales[home]?:0)+n;recordSale(p,company,id,n+exported,if(company==owner)wholesale[id]?:0 else 0)}
            demand[kind]=total-allocation.values.sum()
        }
    }
    private val monthlySales=mutableListOf<Int>()
    val salesHistory get()=monthlySales.toList()
    val year get()=startYear+month/12
    val referencePrice get()=if(historical)marketReference(home) else 220
    val capacity get()=if(historical)10+extraCapacity(FacilityKind.ASSEMBLY) else 40
    val assemblyCost get()=if(historical)500 else 15
    val prototypeCost get()=if(historical)5000 else 500
    // Supplier rollout, not the historical invention date of a technology.
    fun availableFrom(role:String,model:Int):Int {
        require(model in modelIds(role))
        if(licensedStart && ((role=="Кузов"&&model==2)||(role=="Платформа"&&model==1)))return 0
        family(role,model)?.let{return it.release}
        return if(!progressive || !historical || model==0 || starterChoice && role=="Кузов")0 else when(role){"Кузов"->6;"Платформа"->12;"Двигатель"->18;else->24}
    }
    fun availableModels(role:String)= modelIds(role).filter{month>=availableFrom(role,it)}
    private fun availablePart(id:String)=edition.kinds.flatMap{roles(it)}.distinct().any{r->availableModels(r).any{m->partId(r,m)==id}}
    fun buyBody(model:Int) { require(historical && model in availableModels("Кузов") && model !in bodyRights);commerce.pay(owner,SUPPLIER,bodyRightCost(model));bodyRights.add(model) }
    fun demandAt(tick:Int=month):Int=if(historical)marketDemand(home,tick) else baseDemand(tick)
    private fun baseDemand(tick:Int):Int { require(tick>=0);if(!historical)return 60;val period=tick/36;fun anchor(n:Int):Int { val x=(n.toLong()*1103515245L+12345L) xor (n.toLong()*2654435761L);return 30+((x and 0x7fffffffL)%61).toInt() };return (anchor(period)*(36-tick%36)+anchor(period+1)*(tick%36))/36 }
    init { require(startYear==2000 || startYear==1980 && edition==Edition.automotive);require(home==Country.LOCAL || historical && home.available(0));require(!starterChoice || historical);require(!extendedCatalog || historical && progressive && starterChoice);require(!licensedStart||extendedCatalog);require(!historicalWorld||extendedCatalog&&home!=Country.LOCAL);require(owner.isNotBlank() && owner.length <= 32 && owner !in listOf(SUPPLIER,RIVAL)) }
    var month = 0; private set
    private var commerce = opening(if(historical)150000 else 40000)
    val cash get()=commerce.balance(owner)
    private fun opening(balance:Long)=Commerce().apply {
        addCompany(owner,balance);addCompany(SUPPLIER,1000000);addCompany(RIVAL,if(historical)400000 else 40000)
        plant(owner,capacity,if(historical)800 else 50);plant(SUPPLIER,2000,30);plant(RIVAL,40,if(historical)1600 else 50)
        for(role in edition.kinds.flatMap{roles(it)}.distinct())for(m in modelIds(role)){val id=partId(role,m);register(SUPPLIER,id);list(SUPPLIER,id,partCost(role,m));if(m in availableModels(role))restoreOpening(SUPPLIER,id,100)}
    }
    private fun partId(role:String,m:Int)="part:$role:$m"
    private fun productId(name:String)="model:$name"
    fun catalog()=commerce.listingPrices().filterKeys{availablePart(it)}.map{Triple(it.key,it.value,commerce.stock(SUPPLIER,it.key))}
    fun inventory(id:String)=commerce.stock(owner,id)
    fun companyBalance(id:String)=commerce.balance(id)
    fun boughtProduct(company:String,name:String)=commerce.stock(company,productId(name))
    fun contracts()=commerce.allContracts()
    fun offers()=commerce.allOffers()
    var independentSuppliers=false;private set
    var autoLogistics=false;private set
    private fun supplierParts(f:SupplierFirm)=f.roles.flatMap{r->modelIds(r).map{m->partId(r,m)}}
    private fun standardPrice(id:String)=commerce.listingPrices().getValue(id)
    fun supplierFirms()=if(independentSuppliers)SupplierMarket.firms.map{it.copy(name=SupplierMarket.identity(it,owner))}else emptyList()
    fun enableIndependentSuppliers(){
        require(extendedCatalog);if(independentSuppliers)return
        for(f in SupplierMarket.firms){val seller=SupplierMarket.identity(f,owner);commerce.addCompany(seller,f.openingCash);commerce.plant(seller,f.capacity,300)
            for(id in supplierParts(f)){val sku=SupplierMarket.sku(f,id);commerce.register(seller,sku);commerce.list(seller,sku,SupplierMarket.price(standardPrice(id),0))}}
        independentSuppliers=true
    }
    fun supplierQuotes(id:String):List<SupplierQuote>{
        require(availablePart(id));val quotes=mutableListOf(SupplierQuote(SUPPLIER,home,id,standardPrice(id),commerce.stock(SUPPLIER,id)))
        if(independentSuppliers)for(f in SupplierMarket.firms.filter{id in supplierParts(it)}){val seller=SupplierMarket.identity(f,owner);val sku=SupplierMarket.sku(f,id);quotes+=SupplierQuote(seller,f.country,id,commerce.listingPrices().getValue(sku),commerce.stock(seller,sku))}
        return quotes.sortedWith(compareBy<SupplierQuote>{it.price}.thenBy{it.seller})
    }
    private fun sourceFrom(company:String,seller:String,id:String,target:Int,maxPrice:Int):Int{
        require(availablePart(id)&&target>=0&&maxPrice>0)
        if(seller==SUPPLIER)return commerce.source(company,id,target,maxPrice)
        require(independentSuppliers);val firm=SupplierMarket.firms.first{SupplierMarket.identity(it,owner)==seller&&id in supplierParts(it)}
        return commerce.sourceEquivalent(company,SupplierMarket.sku(firm,id),id,target,maxPrice)
    }
    fun buyFrom(seller:String,id:String,target:Int,maxPrice:Int)=sourceFrom(owner,seller,id,target,maxPrice)
    private fun sourceMarket(company:String,id:String,target:Int,maxPrice:Int):Int{
        if(!independentSuppliers||!availablePart(id))return commerce.source(company,id,target,maxPrice)
        var bought=0;for(q in supplierQuotes(id)){if(q.price>maxPrice||commerce.stock(company,id)>=target)break;bought+=sourceFrom(company,q.seller,id,target,maxPrice)};return bought
    }
    private fun supplierStep(){if(!independentSuppliers)return;for(f in SupplierMarket.firms){val seller=SupplierMarket.identity(f,owner);val ids=supplierParts(f).filter{availablePart(it)};if(ids.isEmpty())continue
        // Least-stocked lines first, stable rotation for equal stocks.
        for(id in ids.sortedWith(compareBy<String>{commerce.stock(seller,SupplierMarket.sku(f,it))}.thenBy{(ids.indexOf(it)+month)%ids.size})){val sku=SupplierMarket.sku(f,id);val stock=commerce.stock(seller,sku);val base=standardPrice(id);commerce.produce(seller,sku,(40-stock).coerceAtLeast(0),SupplierMarket.cost(base,f).coerceAtLeast(1));commerce.list(seller,sku,SupplierMarket.price(base,commerce.stock(seller,sku)))}
    }}
    fun setAutoLogistics(enabled:Boolean){require(!enabled||regionalLogistics);autoLogistics=enabled}
    private fun replenishSites(){if(!autoLogistics)return
        for(site in assemblySites.filter{it.name!="Мастерская"}){
            val need=linkedMapOf<String,Int>();var room=staffedSiteCapacity(site.name);val (duration,freight)=route("Мастерская",site.name)
            for(p in products.filter{it.stage==3&&assignedSite(it.name)==site.name}){val n=minOf(room,supplyPlan(p));room-=n;for((r,m) in roles(p.kind).zip(p.models)){val id=componentSelection(p.name)[r]?.let{lines.getValue(it).id}?:partId(r,m);need[id]=(need[id]?:0)+n*duration}}
            for((id,target) in need){val pending=shipments.filter{it.to==site.name&&it.id==id}.sumOf{it.quantity.toLong()};val missing=(target.toLong()-siteInventory(site.name,id)-pending).coerceAtLeast(0).toInt();if(missing==0)continue
                if(availablePart(id)){val price=standardPrice(id);val affordable=(cash/(price+freight)).coerceAtMost(missing.toLong()).toInt();sourceMarket(owner,id,minOf(missing,maxOf(inventory(id),affordable)),price)}
                val n=minOf(missing,inventory(id),(cash/freight).coerceAtMost(Int.MAX_VALUE.toLong()).toInt());if(n>0)dispatch("Мастерская",site.name,id,n)
            }
        }
    }
    fun buy(id:String,target:Int,maxPrice:Int):Int {require(availablePart(id)){"Комплектующая пока недоступна"};return sourceMarket(owner,id,target,maxPrice)}
    fun proposeSupply(id:String,part:String,quantity:Int,price:Int,periods:Int) { require(part in commerce.listingPrices() && availablePart(part));commerce.propose(id,SUPPLIER,owner,part,quantity,price,periods,owner) }
    fun proposeSale(id:String,name:String,quantity:Int,price:Int,periods:Int) { require(products.any{it.name==name && it.stage==3});commerce.propose(id,owner,RIVAL,productId(name),quantity,price,periods,owner) }
    fun offerSale(id:String,name:String,quantity:Int,price:Int) { require(products.any{it.name==name && it.stage==3});commerce.offer(id,owner,RIVAL,productId(name),quantity,price) }
    val wholesaleResaleEnabled get()=competitivePricing&&internationalMarkets&&historical
    private fun resaleId(name:String)="resale:"+productId(name)
    fun wholesaleResoldLast(name:String)=lastRetail[resaleId(name)]?:0
    fun wholesaleResalePrice(name:String):Int{
        require(products.any{it.name==name&&it.stage==3})
        // Market reference is the reseller's posted price, independent of the manufacturer's retail price.
        return referencePrice
    }
    private fun resaleRows()=if(wholesaleResaleEnabled)products.filter{it.stage==3}.map{Triple(RIVAL,resaleId(it.name),it.copy(price=wholesaleResalePrice(it.name)))}else emptyList()
    /** Existing wholesale buyer holds physical inventory; resale releases room. */
    fun wholesaleRoom():Int{
        require(competitivePricing&&historical)
        var room=40L-products.sumOf{commerce.stock(RIVAL,productId(it.name)).toLong()}
        for(c in commerce.allContracts().values)if(c.state=="active"&&c.offer.seller==owner&&c.offer.buyer==RIVAL){
            val remaining=(c.periods.toLong()-c.delivered-c.sellerMisses-c.buyerMisses).coerceAtLeast(0)
            room=(room-remaining*c.offer.quantity).coerceAtLeast(0)
        }
        return room.coerceIn(0,40).toInt()
    }
    fun inbox()=commerce.allContracts().filterValues{it.state=="proposed"&&it.proposer!=owner&&(it.offer.seller==owner||it.offer.buyer==owner)}
    fun answerIncoming(id:String,accept:Boolean){
        require(id in inbox()){ "Предложение уже обработано" }
        val c=inbox().getValue(id)
        if(accept&&competitivePricing&&historical&&c.offer.seller==owner&&c.offer.buyer==RIVAL)
            require(c.offer.quantity.toLong()*c.periods<=wholesaleRoom()){ "Потребность покупателя изменилась. Отклоните устаревшее предложение." }
        commerce.respondContract(id,owner,accept)
    }
    private fun incoming(demand:Map<String,Int>){
        fun available(product:String,proposer:String)=commerce.allContracts().none{(id,c)->c.offer.product==product&&c.proposer==proposer&&(c.state in listOf("proposed","active")||id.substringAfterLast(':').toIntOrNull()?.let{month-it<6}==true)}
        val needs=linkedMapOf<String,Int>();var capacity=this.capacity
        for(p in products.filter{it.stage==3}){val n=minOf(if(extendedCatalog)supplyPlan(p)else p.plan,capacity);capacity-=n;for((r,m) in roles(p.kind).zip(p.models)){if(r in componentSelection(p.name))continue;val id=partId(r,m);needs[id]=(needs[id]?:0)+n}}
        for((id,n) in needs){val q=(n-commerce.stock(owner,id)).coerceAtLeast(0);val price=commerce.listingPrices().getValue(id)
            if(q>0&&available(id,SUPPLIER)&&commerce.stock(SUPPLIER,id)>=q&&cash>=q.toLong()*price){commerce.propose("in:$id:$month",SUPPLIER,owner,id,q,price,3,SUPPLIER);break}}
        for(p in products.filter{it.stage==3&&it.stock>0}){val id=productId(p.name);val q=minOf(p.stock,(demand.getValue(p.kind)-commerce.stock(RIVAL,id)).coerceAtLeast(0),20,if(competitivePricing&&historical)wholesaleRoom()/2 else Int.MAX_VALUE);val price=minOf(p.price,referencePrice)
            if(q>0&&available(id,RIVAL)&&commerce.balance(RIVAL)>=q.toLong()*price){commerce.propose("in:$id:$month",owner,RIVAL,id,q,price,2,RIVAL);break}}
    }
    private fun decideTrade() {
        for((id,c) in commerce.allContracts())if(c.state=="proposed" && c.proposer==owner){val o=c.offer;val other=if(o.seller==owner)o.buyer else o.seller;val acceptable=if(other==SUPPLIER)o.price>=commerce.listingPrices().getValue(o.product) && o.quantity<=100 else o.price<=referencePrice && o.quantity<=20 && commerce.balance(other)>=o.quantity.toLong()*o.price && (!competitivePricing||!historical||o.quantity.toLong()*c.periods<=wholesaleRoom());commerce.respondContract(id,other,acceptable)}
        for((id,o) in commerce.allOffers())if(o.state=="open" && o.seller==owner && o.buyer==RIVAL){if(o.price>referencePrice || o.quantity>20 || (competitivePricing&&historical&&o.quantity>wholesaleRoom()))commerce.respond(id,RIVAL,false) else if(commerce.stock(owner,o.product)>=o.quantity && commerce.balance(RIVAL)>=o.quantity.toLong()*o.price)commerce.respond(id,RIVAL,true)}
    }
    var researchDue = -1; private set
    var first: String? = null; private set
    var rivalSold = 0L; private set
    private val products = mutableListOf<Product>()
    private val rivalProducts = mutableListOf<Product>()
    private var memory = MarketMemory()
    private var afterSales=AfterSales()
    fun serviceStatus(name:String):ServiceStatus{
        require(products.any{it.name==name&&it.stage==3})
        return afterSales.status(name)
    }
    fun serviceTrust(name:String):Int{
        require(products.any{it.name==name})
        return if(competitivePricing&&historical)afterSales.status(name).trustPercent(month) else 100
    }
    private fun serviceAdjusted(score:Int,p:Product,maker:String):Int=
        if(maker==owner&&competitivePricing&&historical)(score*serviceTrust(p.name)/100).coerceIn(1,100)else score
    fun stopProduction(name:String){
        require(extendedCatalog&&products.any{it.name==name&&it.stage==3})
        products.first{it.name==name}.plan=0
    }
    fun serviceUnitCost(name:String):Int{
        val p=products.first{it.name==name&&it.stage==3}
        return (productCost(p,owner)/100).coerceAtLeast(1)
    }
    fun setServiceProgram(name:String,enabled:Boolean){
        require(extendedCatalog&&historical&&edition==Edition.automotive&&products.any{it.name==name&&it.stage==3})
        afterSales.enable(name,enabled)
    }
    private fun operateAfterSales(){
        afterSales.settle(month,{cash},{commerce.debit(owner,it)}){name,n,amount->
            history+=News(month,"$owner: ${name} — выполнено плановое обслуживание $n авто, затраты $amount USD")
        }
        for(p in products.filter{it.stage==3&&afterSales.status(it.name).enabled}){
            val sold=retailLast(p.name)+wholesaleResoldLast(p.name)
            afterSales.enroll(p.name,month,sold,serviceUnitCost(p.name))
        }
    }
    val milestones get()=memory.milestones
    val reviews get()=memory.reviews
    /** Resolve immutable review records through model identity, never through unstructured news text. */
    fun publicReviews(ownOnly:Boolean?=null,model:String?=null):List<PublicModelReview>{
        val catalogue=marketRows().associateBy{it.second}
        return memory.reviews.asReversed().mapNotNull{review->
            val row=catalogue[review.product]?:return@mapNotNull null
            val own=row.first==owner
            if((ownOnly!=null&&own!=ownOnly)||(model!=null&&row.third.name!=model))null
            else PublicModelReview(row.first,row.third.name,own,review)
        }
    }
    /** Public facts only: no private research, contracts, account balances or raw internal news. */
    fun publicPublications(query:String="",kind:PublicationKind?=null):List<PublicPublication>{
        val catalogue=marketRows().associateBy{it.second}
        val facts=memory.milestones.filter{it.stage=="commercial"}.mapNotNull{fact->
            val row=catalogue[fact.product]?:return@mapNotNull null
            PublicPublication("sale:"+fact.product,fact.month,row.first,row.third.name,row.first==owner,PublicationKind.COMMERCIAL)
        }
        val reviews=publicReviews().map{entry->
            val q=entry.assessment
            PublicPublication("review:"+q.product+":"+q.month,q.month,entry.company,entry.model,entry.own,PublicationKind.REVIEW,q)
        }
        val words=query.trim().split(Regex("\\s+")).filter{it.isNotBlank()}
        return (facts+reviews).filter{p->
            (kind==null||p.kind==kind)&&words.all{word->(p.company+" "+p.model+" "+p.kind.title).contains(word,ignoreCase=true)}
        }.sortedWith(compareByDescending<PublicPublication>{it.month}.thenBy{it.id})
    }
    val verifiedHistory get()=memory.completeHistory
    fun firstIn(scope:String,stage:String)=if(historical) null else memory.first(scope,stage)
    var rivalResearchDue = -1; private set
    val rivalProjects get() = rivalProducts.map { it.copy(models=it.models.toList()) }
    private fun rivalId(name:String)="rival:$name"
    private val automakers=mutableListOf<AutomakerState>()
    val autonomousIndustry get()=automakers.isNotEmpty()
    private fun aiId(f:AutomakerState,name:String)="ai:${f.spec.id}:$name"
    fun enableAutonomousIndustry(){
        require(extendedCatalog);if(autonomousIndustry)return
        for(spec in AutomakerSpec.firms){val name=spec.identity(owner);commerce.addCompany(name,spec.capital);commerce.plant(name,spec.capacity,spec.overhead);automakers+=AutomakerState(spec,name)}
    }
    fun automakerReports()=automakers.map{f->AutomakerReport(f.name,f.spec.country,f.spec.strategy,commerce.balance(f.name),f.spec.capacity,f.knowledge.count{it.value<=month},f.knowledge.size,f.models.map{p->p.copy(models=p.models.toList())})}
    fun automakerRetail(company:String,name:String):Int=lastRetail[aiId(automakers.first{it.name==company},name)]?:0
    private fun selectAiDesign(f:AutomakerState,body:Int):List<Int>? {
        val candidates=availableModels("Платформа").flatMap{p->availableModels("Двигатель").flatMap{e->availableModels("Трансмиссия").map{t->listOf(body,p,e,t)}}}.filter{HistoricalCatalog.compatible(it)}
        val ref=if(internationalMarkets)marketReference(f.spec.country)else referencePrice
        val ceiling=if(f.spec.strategy=="Доступные автомобили") ref*70/100 else ref*95/100
        return candidates.filter{cost("Автомобиль",it)<=ceiling}.maxWithOrNull(compareBy<List<Int>>{m->
            val quality=parts("Автомобиль",m).sumOf{it.quality};val price=cost("Автомобиль",m)
            if(lifecycleMarkets){val group=if(f.spec.id==0)CustomerGroup.ECONOMY else CustomerGroup.COMFORT;val v=VehicleEngineering.estimate(m,null,RunningGear(),true);val q=quality/m.size;val fit=ModelLifecycle.fit(group,v,q,month).percent;val retail=maxOf(price+500,price*(if(f.spec.id==0)130 else 155)/100);val appeal=marketAppeal(group,v,body,q,retail,ref);fit*appeal-price/20}else if(f.spec.id==0)quality*15-price/2 else quality*50-price/3
        }.thenBy{it.joinToString(",")})
    }
    private fun automakerStep(){for(f in automakers){
        for((key,due) in f.knowledge)if(due==month)history+=News(month,"${f.name}: освоено ${partLabel(key.first,key.second)}")
        for(p in f.models){if(p.stage==0&&p.due<=month){p.stage=2;history+=News(month,"${f.name}: анонс ${p.name}")}else if(p.stage==2){p.stage=3;commerce.register(f.name,aiId(f,p.name));f.models.filter{it!==p&&it.stage==3&&it.models[0]==p.models[0]}.forEach{it.plan=0};history+=News(month,"${f.name}: выпуск ${p.name}")}}
        val live=f.models.filter{p->p.stage==3&&f.models.last{it.stage==3&&it.models[0]==p.models[0]}===p}
        for(p in if(competitivePricing)f.models.filter{it.stage==3}else live){
            val stock=p.stock+commerce.dealerStock(f.name,aiId(f,p.name))+if(internationalMarkets)marketCountries().filter{it!=home}.sumOf{commerce.exportStock(f.name,aiId(f,p.name),it)}else 0
            val unit=productCost(p,f.name);val target=if(f.spec.id==0)8 else 6
            if(competitivePricing){
                val decision=AutomakerCommercialPolicy.decide(p.price,unit,stock,p.lastSold,target,f.spec.capacity,p !in live)
                p.plan=decision.plan;p.price=decision.price
            }else{
                p.plan=(p.lastSold+target-stock).coerceIn(0,f.spec.capacity)
                p.price=if(stock>target*2)maxOf(unit+200,p.price-p.price/20)else if(p.lastSold>0&&stock<=target)minOf(unit*2,p.price+50)else p.price
            }
        }
        if(competitivePricing)allocateAiProduction(f.name,f.models)
        if(f.models.any{it.stage!=3}||f.knowledge.values.any{it>month})continue
        // New body lines coexist; replacement needs an actual improvement and demonstrated sales.
        val bodies=f.spec.bodies.filter{it in availableModels("Кузов")}
        val candidate=bodies.sortedBy{b->f.models.any{it.models[0]==b}}.mapNotNull{b->val d=selectAiDesign(f,b)?:return@mapNotNull null;val old=f.models.lastOrNull{it.models[0]==b};if(old==null&&(f.models.isEmpty()||f.models.any{it.sold>=5})||old!=null&&old.sold>=5&&month>=old.due+12&&old.models!=d)d else null}.firstOrNull()?:continue
        val missing=roles("Автомобиль").zip(candidate).firstOrNull{it !in f.knowledge}
        val balance=commerce.balance(f.name)
        if(missing!=null){val fee=studyCost(missing.first,missing.second);if(balance>=fee+20000){commerce.debit(f.name,fee);f.knowledge[missing]=Math.addExact(month,studyMonths(missing.second));history+=News(month,"${f.name}: исследование ${partLabel(missing.first,missing.second)}")};continue}
        if(balance<prototypeCost+20000)continue
        commerce.debit(f.name,prototypeCost.toLong());val name=f.spec.modelPrefix+" "+(f.models.size+1)
        val project=Product(name,"Автомобиль",candidate,1,8,Math.addExact(month,2))
        considerTechnologyLicense(f,project)
        val unit=productCost(project,f.name);project.price=maxOf(unit+500,unit*(if(f.spec.id==0)130 else 155)/100)
        f.models+=project;history+=News(month,"${f.name}: разработка $name")
    }}
    private fun rivalStep() {
        if(rivalResearchDue<0 && commerce.balance(RIVAL)>=5500){commerce.debit(RIVAL,500);rivalResearchDue=month+2}
        if(rivalResearchDue==month)memory.research(month,RIVAL)
        for(p in rivalProducts){
            if(p.stage==0 && p.due<=month){p.stage=2;history+=News(month,"$RIVAL: анонс ${p.name}")}
            else if(p.stage==2){p.stage=3;commerce.register(RIVAL,rivalId(p.name));history+=News(month,"$RIVAL: выпуск ${p.name}");rivalProducts.filter{it!==p&&it.kind==p.kind&&it.stage==3}.forEach{it.plan=0}}
        }
        if(rivalResearchDue>=0 && month>=rivalResearchDue && rivalProducts.none{it.stage!=3} && commerce.balance(RIVAL)>=5500){
            val kind=edition.kinds.firstOrNull{k->rivalProducts.none{it.kind==k}} ?: edition.kinds.firstOrNull{k->rivalProducts.last{it.kind==k}.let{it.sold>0&&month>=it.due+12}}
            if(kind!=null){
                val generation=rivalProducts.count{it.kind==kind}+1
                val budget=if(competitivePricing&&historical){
                    val offers=marketRows().filter{it.first!=RIVAL&&it.third.kind==kind&&it.third.sold>0}.map{it.third.price}.sorted()
                    (offers.isNotEmpty()&&offers[offers.size/2]<referencePrice)||commerce.balance(RIVAL)<15000
                }else products.any{it.kind==kind&&it.stage==3&&it.sold>0&&it.price<(if(historical)6000 else 180)} || commerce.balance(RIVAL)<15000
                val models=roles(kind).map{if(budget)0 else availableModels(it).last()}.let{m->if(extendedCatalog && !HistoricalCatalog.compatible(m))listOf(0,m[1],m[2],if(m[2]>=4)4 else m[3]) else m};val price=maxOf(cost(kind,models)+if(historical)500 else 20,if(historical) { if(budget)6000 else 8500 } else if(budget)170 else 240)
                commerce.debit(RIVAL,500);rivalProducts+=Product(if(generation==1)"Northstar $kind" else "Northstar $kind $generation",kind,models,price,20,month+2)
            }
        }
        for(p in rivalProducts.filter{it.stage==3 && rivalProducts.last{q->q.kind==it.kind&&q.stage==3}===it}){
            val unit=cost(p.kind,p.models)
            val inventory=p.stock+(if(historical)commerce.dealerStock(RIVAL,rivalId(p.name)) else 0)
            if(competitivePricing&&historical){
                val decision=AutomakerCommercialPolicy.decide(p.price,unit,inventory,p.lastSold,10,40)
                p.price=decision.price;p.plan=decision.plan
            }else if(inventory>p.lastSold){p.price=maxOf(unit+1,p.price-maxOf(1,p.price/10));p.plan=maxOf(0,20-inventory)}
            else {p.plan=minOf(40,maxOf(5,p.lastSold+5));if(p.lastSold>0)p.price=minOf(if(historical)10000 else 300,p.price+if(historical)50 else 2)}
        }
        if(competitivePricing&&historical)for(p in rivalProducts.filter{it.stage==3&&rivalProducts.last{q->q.kind==it.kind&&q.stage==3}!==it}){
            val stock=p.stock+commerce.dealerStock(RIVAL,rivalId(p.name))
            val d=AutomakerCommercialPolicy.decide(p.price,cost(p.kind,p.models),stock,p.lastSold,10,40,true)
            p.price=d.price;p.plan=0
        }
        if(competitivePricing&&historical)allocateAiProduction(RIVAL,rivalProducts)
    }
    /** One actual paid factory budget, shared by every released model before sourcing parts. */
    private fun allocateAiProduction(company:String,models:List<Product>){
        val released=models.filter{it.stage==3}
        val allocation=AutomakerCommercialPolicy.allocatePlans(released.associate{it.name to it.plan},commerce.plantInfo(company).remaining,month)
        for(p in released)p.plan=allocation.getValue(p.name)
    }
    private fun manufacture(p:Product,company:String,id:String,plan:Int=p.plan,extra:Int=0,workshop:Boolean=false):Int{
        val inputs=roles(p.kind).zip(p.models).associate{(r,m)->
            val own=if(company==owner)componentSelection(p.name)[r]?.let{lines.getValue(it)} else (if(r=="Двигатель")licensedEngine(p,company)else null)?:componentChoices(r).filter{it.model==m && it.price<=partCost(r,m) && commerce.stock(owner,it.id)+commerce.stock(company,it.id)>0}.minByOrNull{it.price}
            (own?.id?:partId(r,m)) to 1
        }
        val limit=if(company==owner)capacity else automakers.firstOrNull{it.name==company}?.spec?.capacity?:40
        val target=minOf(plan,limit,commerce.plantInfo(company).remaining,(commerce.balance(company)/(productCost(p,company)+extra)).coerceAtMost(limit.toLong()).toInt())
        val engine=licensedEngine(p,company)
        val agreement=technologyLicensing.contract(company,p.name)
        val licensed=if(engine!=null&&agreement!=null)mapOf(engine.id to engine.unitCost+agreement.royalty) else if(company==owner && workshop && basicManufacturing)roles(p.kind).zip(p.models).filter{(r,m)->r !in componentSelection(p.name) && isBasicLicensed(r,m)}.associate{(r,m)->partId(r,m) to partCost(r,m)}else emptyMap()
        for(part in inputs.keys.filter{it !in licensed}){val purchased=sourceMarket(company,part,target,commerce.listingPrices().getValue(part));if(company!=owner && purchased>0 && part.startsWith("own:")){val l=lines.getValue(part.removePrefix("own:"));lines[l.name]=l.copy(sold=l.sold+purchased);if(l.sold==0L)history+=News(month,"$company: первая закупка ${l.name}")}}
        val assembly=extra+assemblyCost+(if(company==owner)bodyFor(p.name)?.shape?.extraCost?:0 else 0)+(if(company==owner)runningGear[p.name]?.extraCost?:0 else 0)
        val paidStock=engine?.let{commerce.stock(company,it.id)}?:0
        val royalties=if(engine!=null&&agreement!=null)mapOf(engine.id to agreement.royalty)else emptyMap()
        val made=if(licensed.isNotEmpty())commerce.produceIntegrated(company,id,plan,assembly,inputs,licensed,royalties) else commerce.produce(company,id,plan,assembly,inputs)
        if(agreement!=null)technologyLicensing.record(company,p.name,(made-paidStock).coerceAtLeast(0))
        return made
    }
    private fun sell(p:Product,company:String,id:String,demand:MutableMap<String,Int>,wholesale:Int=0){
        val quality=productQuality(p,company)
        val remaining=demand.getValue(p.kind)
        val quota=DemandModel.quota(remaining,quality,memory.weight(id),referencePrice,p.price,historical)
        val retail=commerce.retail(company,id,quota,p.price)
        demand[p.kind]=remaining-retail;recordSale(p,company,id,retail,wholesale)
    }
    private fun recordSale(p:Product,company:String,id:String,retail:Int,wholesale:Int){
        val sold=retail+wholesale;p.stock=commerce.stock(company,id)
        if(sold>0 && p.sold==0L){history+=News(month,"$company: первая продажа ${p.name}");recordFirst(company)}
        memory.sold(month,company,id,p.kind,sold,retail,if(historical)"product" else "integration")
        p.sold+=sold;p.lastSold=sold
        if(company==RIVAL)rivalSold+=sold
    }
    private val history = mutableListOf<News>()
    val projects get() = products.map { it.copy(models = it.models.toList()) }
    val news get() = history.toList()
    val researched get() = researchDue >= 0 && month >= researchDue
    val date get() = "%02d.%d".format(month % 12 + 1, year)
    fun roles(kind: String): List<String> {
        require(kind in edition.kinds)
        return when(kind) { "Автомобиль" -> (if(historical)listOf("Кузов")else emptyList())+listOf("Платформа", "Двигатель", "Трансмиссия"); "Смартфон" -> listOf("Плата", "Процессор", "Экран", "Батарея"); else -> listOf("Плата", "Процессор", "Память", "Охлаждение") }
    }
    private fun partCost(role:String,m:Int):Int = family(role,m)?.cost ?: if(!historical) { if(m==0)25 else 45 } else when(role){"Кузов"->if(m==0)1600 else if(starterChoice)1300 else 2200;"Платформа"->if(m==0)600 else 900;"Двигатель"->if(m==0)1200 else 1800;else->if(m==0)500 else 800}
    fun parts(kind: String, models: List<Int>): List<Part> {
        val roles = roles(kind); require(models.size == roles.size && roles.zip(models).all{(r,m)->m in modelIds(r)})
        return roles.zip(models).map { (r,m) -> Part(r, partLabel(r,m), partCost(r,m), family(r,m)?.quality ?: if(m==0 || starterChoice && r=="Кузов") 65 else 85) }
    }
    fun cost(kind: String, models: List<Int>) = assemblyCost + parts(kind, models).sumOf { it.cost }
    fun research() { require(!starterChoice && researchDue == -1 && cash >= 500) { "Исследование уже начато или недостаточно средств" }; commerce.debit(owner,500); researchDue = month + 2 }
    fun create(name: String, kind: String, models: List<Int>, price: Int, plan: Int, body:String?=null,selected:Map<String,String> = emptyMap(),gear:RunningGear?=null,predecessor:String?=null) {
        require(predecessor==null||extendedCatalog&&products.any{it.name==predecessor&&it.stage==3&&it.kind==kind})
        designCost(kind,models,body,selected,gear)
        parts(kind, models)
        require(roles(kind).zip(models).all{(r,m)->m in availableModels(r)}) { "Комплектующая пока недоступна" }
        val licence=if(historical && "Кузов" !in selected)basicLicenceCost(models.first())else 0L
        require((if(historical)models.first() in bodyRights || "Кузов" in selected || licence>0 else researched) && cash >= prototypeCost+licence && name.isNotBlank() && name.length <= 40 && products.none { it.name == name } && price in 1..1000000 && plan in 0..10000) { "Проверьте исследование, бюджет и параметры проекта" }
        if(licence>0)buyBody(models.first());commerce.debit(owner,prototypeCost.toLong()); products += Product(name,kind,models.toList(),price,plan,month+2);if(body!=null)bodyAssignments[name]=body;if(selected.isNotEmpty())componentAssignments[name]=selected.toMap();if(gear!=null)runningGear[name]=gear;if(predecessor!=null)predecessors[name]=predecessor
    }
    fun progress(name: String) {
        val p = products.first { it.name == name }; require(p.stage in 1..2) { "Проект не готов" }
        p.stage++; if(p.stage==3)commerce.register(owner,productId(p.name)); history += News(month, if(p.stage==2) "$owner: анонс ${p.name}" else "$owner: выпуск ${p.name}")
    }
    fun launchBasic(name:String){require(basicManufacturing && products.first{it.name==name}.stage==1);progress(name);progress(name)}
    fun configure(name: String, price: Int, plan: Int) { require(price in 1..1000000 && plan in 0..10000); val p = products.first { it.name == name }; p.price=price; p.plan=plan }
    private fun recordFirst(who: String) { if(first==null) { first=who; history += News(month,if(historical)"$who: первая продажа в текущей кампании" else "$who: первое коммерческое внедрение технологии интеграции",true) } }
    fun advance(): List<News> {
        val start = history.size; val openingCash=cash;if(extendedCatalog)commerce.beginCashObservation(owner);month++;for(i in marketing.indices){val c=marketing[i];if(month in c.start..c.end)marketing[i]=c.copy(observedMonths=c.observedMonths+1)}
        if(regionalLogistics)receiveShipments()
        if(historicalWorld){for(e in HistoricalWorld.events.filter{it.month==month})history+=News(month,e.title+" · "+e.date+". "+e.effect,true)}else if(historical && home!=Country.LOCAL){if(month==129)history+=News(month,"ФРГ: переход к объединённой Германии. Имущество сохранено.");if(month==144)history+=News(month,"После распада СССР: российский рынок меняет условия, открыт отдельный рынок Украины.")}
        if(historical && progressive)for(r in roles("Автомобиль"))for(m in modelIds(r))if(availableFrom(r,m)==month)history+=News(month,"$SUPPLIER: новая позиция в каталоге — $r, ${partLabel(r,m)}")
        for(b in bodies.values)if(b.due==month)history+=News(month,"$owner: кузов ${b.name} готов к использованию")
        for((tech,due) in techniques)if(due==month)history+=News(month,"$owner: освоено — ${tech.title}")
        for((key,due) in studies)if(due==month)history+=News(month,"$owner: освоено производство — ${key.first}, ${parts("Автомобиль",roles("Автомобиль").map{if(it==key.first)key.second else 0}).first{it.role==key.first}.model}")
        if(researchDue==month) { history += News(month,"$owner: исследование завершено");memory.research(month,owner) }
        products.filter { it.stage==0 && it.due<=month }.forEach { it.stage=1 }
        val previousContracts=commerce.allContracts();val previousOffers=commerce.allOffers()
        if(historical)finishFacilities()
        decideTrade(); commerce.advance()
        if(historical){operateDealers();receiveDealerShipments()}
        val wholesale=mutableMapOf<String,Int>()
        for((id,c) in commerce.allContracts())if(c.offer.seller==owner){val n=c.delivered-(previousContracts[id]?.delivered?:0);if(n>0)wholesale[c.offer.product]=(wholesale[c.offer.product]?:0)+n*c.offer.quantity}
        for((id,o) in commerce.allOffers())if(o.seller==owner && o.state=="accepted" && previousOffers[id]?.state!="accepted")wholesale[o.product]=(wholesale[o.product]?:0)+o.quantity
        for((id,price,stock) in catalog())commerce.produce(SUPPLIER,id,if(historical && progressive)(100-stock).coerceAtLeast(0) else 100,if(historical)price/2 else if(price==25)10 else 20)
        supplierStep()
        componentStep()
        rivalStep()
        automakerStep()
        val demand=edition.kinds.associateWith { demandAt() }.toMutableMap()
        var produced=0;val ordered=if(extendedCatalog)products.filter{it.stage==3}.sumOf{supplyPlan(it).toLong()}else 0L
        if(extendedCatalog){modelOutput.clear();plantOutput.clear();assemblySites.forEach{plantOutput[it.name]=0}}
        for(p in products){p.lastSold=0;if(p.stage==3){val n=if(extendedCatalog)manufactureAtSites(p) else manufacture(p,owner,productId(p.name));produced+=n
            if(extendedCatalog){modelOutput[p.name]=n;batches[p.name]?.let{b->batches[p.name]=b.copy(produced=b.produced+n)}}}}
        if(historical)lastAssemblyOutput=produced
        replenishSites()
        supplyLocalDealers()
        supplyInternationalDealers()
        collectFinishedCars()
        for(p in rivalProducts.filter{it.stage==3})manufacture(p,RIVAL,rivalId(p.name))
        for(f in automakers)for(p in f.models.filter{it.stage==3})manufacture(p,f.name,aiId(f,p.name))
        // Rotate retail priority monthly; finite demand, no permanent player/rival preference.
        val playerSales={for(p in products.filter{it.stage==3})sell(p,owner,productId(p.name),demand,wholesale[productId(p.name)]?:0)}
        val rivalSales={for(p in rivalProducts.filter{it.stage==3})sell(p,RIVAL,rivalId(p.name),demand)}
        if(historical)clearMarket(demand,wholesale) else if(month%2==0){rivalSales();playerSales()}else{playerSales();rivalSales()}
        val active=marketRows()
        for((company,id,p) in active){
            val quality=productQuality(p,company)
            val benchmark=active.filter{it.third.kind==p.kind&&memory.retailCount(it.second)>0&&(it.third.plan>0||it.third.stock>0||commerce.dealerStock(it.first,it.second)>0 || (it.first==owner && facilities.values.any{f->f.country!=home && commerce.exportStock(owner,it.second,f.country)>0}))}.maxOfOrNull{(who,_,q)->productQuality(q,who)}?:quality
            val estimate=if(company==owner)vehicleEstimate(p.name) else null
            val review=memory.evaluate(month,id,p.price,quality,benchmark,referencePrice,estimate?.scores(p.price,referencePrice))
            if(review!=null)history+=News(month,(estimate?.let{"${it.segment(p.price,referencePrice)} сегмент. "}?:"")+"$company: ${p.name} — экономные ${review.value}/100, энтузиасты ${review.enthusiast}/100. "+(if(p.price>referencePrice)"Цена выше ориентира рынка. " else "Доступная цена. ")+(if(quality<benchmark)"Уступает лидеру по качеству." else "Качество на уровне лидера."))
        }
        if(afterSales.hasHistory)operateAfterSales()
        monthlySales.add(products.sumOf{it.lastSold});if(monthlySales.size>12)monthlySales.removeAt(0)
        incoming(demand)
        if(extendedCatalog){val (received,spent)=commerce.endCashObservation();monthlyReports+=OperatingMonth(month,openingCash,received,spent,cash,ordered,produced,products.sumOf{it.lastSold.toLong()},products.filter{it.stage==3}.sumOf{finishedStock(it.name)},capacity,dealerCapacity);if(monthlyReports.size>12)monthlyReports.removeAt(0)}
        return history.drop(start)
    }
    var vehicleDraft:VehicleDraft?=null
        private set
    fun setVehicleDraft(draft:VehicleDraft?){
        require(draft==null||extendedCatalog)
        if(draft!=null){
            val roles=roles("Автомобиль")
            require(roles.zip(draft.models).all{(r,m)->m in availableModels(r)})
            require(draft.components.all{(r,n)->r in roles&&componentChoices(r).any{it.name==n}})
            require(draft.body==null||bodyProjects.any{it.name==draft.body&&it.due<=month});require(draft.body==null||draft.gear.finish.isStandard)
            require(draft.predecessor==null||products.any{it.name==draft.predecessor&&it.stage==3})
        }
        vehicleDraft=draft?.copy(models=draft.models.toList(),components=draft.components.toMap())
    }
    fun encode(): String {
        val p=Properties(); fun put(k:String,v:Any) { p.setProperty(k,v.toString()) }
        put("version",if(extendedCatalog){if(technologyLicensing.hasHistory)51 else if(afterSales.hasHistory)50 else if(lastRetail.keys.any{it.startsWith("resale:")})49 else if(marketing.isNotEmpty())48 else if(retailMarkets.isNotEmpty())46 else if(runningGear.values.any{!it.finish.isStandard}||vehicleDraft?.gear?.finish?.isStandard==false)45 else 44}else 14);if(extendedCatalog){put("vehicleDraft",vehicleDraft?.encode()?:"");put("competitivePricing",competitivePricing);put("internationalDealerSupply",internationalDealerSupply);put("dealerShipments",dealerShipments.size);dealerShipments.forEachIndexed{i,s->val k="ds.$i.";put(k+"from",s.from);put(k+"country",s.country.name);put(k+"model",s.model);put(k+"quantity",s.quantity);put(k+"due",s.due)};put("directDealerSupply",directDealerSupply);put("automaticFinishedFreight",automaticFinishedFreight);put("automaticDealerSupply",automaticDealerSupply);put("operationsHistory",monthlyReports.joinToString(";"){it.encode()});put("lifecycleMarkets",lifecycleMarkets);put("historicalWorld",historicalWorld);put("internationalMarkets",internationalMarkets);put("worldSales",worldSales.size);worldSales.entries.forEachIndexed{i,e->put("ws.$i.country",e.key.first.name);put("ws.$i.company",e.key.second);put("ws.$i.units",e.value)};put("customerMarkets",customerMarkets);put("licensedStart",licensedStart)};if(extendedCatalog)put("basicManufacturing",basicManufacturing);if(extendedCatalog){put("techniques",techniques.size);techniques.entries.forEachIndexed{i,e->put("tech.$i.id",e.key.name);put("tech.$i.due",e.value)}};if(extendedCatalog){put("plantAssignments",plantAssignments.size);plantAssignments.entries.forEachIndexed{i,e->put("pa.$i.model",e.key);put("pa.$i.site",e.value)};put("plantOutput",plantOutput.size);plantOutput.entries.forEachIndexed{i,e->put("po.$i.site",e.key);put("po.$i.units",e.value)}};if(extendedCatalog){put("regional",regionalLogistics);val stocks=regionalStock.filterValues{it>0};put("regionStocks",stocks.size);stocks.entries.forEachIndexed{i,e->put("rs.$i.site",e.key.first);put("rs.$i.id",e.key.second);put("rs.$i.n",e.value)};put("shipments",shipments.size);shipments.forEachIndexed{i,x->put("sh.$i.from",x.from);put("sh.$i.to",x.to);put("sh.$i.id",x.id);put("sh.$i.n",x.quantity);put("sh.$i.due",x.due)}};if(extendedCatalog){put("independentSuppliers",independentSuppliers);put("autoLogistics",autoLogistics)};put("starterChoice",starterChoice);put("studies",studies.size);studies.entries.forEachIndexed{i,e->put("study.$i.role",e.key.first);put("study.$i.model",e.key.second);put("study.$i.due",e.value)};put("home",home.name);put("countrySales",countrySales.size);countrySales.entries.forEachIndexed{i,e->put("cs.$i.country",e.key.name);put("cs.$i.units",e.value)};put("facilities",facilities.size);facilities.values.forEachIndexed{i,f->val k="facility.$i.";put(k+"name",f.name);put(k+"kind",f.kind.name);put(k+"due",f.due);put(k+"country",f.country.name);if(extendedCatalog){put(k+"expansions",f.expansions);put(k+"expansionDue",f.expansionDue?:-1);put(k+"staffTarget",f.staffTarget?:-1);put(k+"trained",f.trained);put(k+"trainingDue",f.trainingDue?:-1);put(k+"modernized",f.modernized);put(k+"modernizationDue",f.modernizationDue?:-1)}};put("lastAssembly",lastAssemblyOutput?:-1);put("lastRetail",lastRetail.size);lastRetail.entries.forEachIndexed{i,e->put("retail.$i.id",e.key);put("retail.$i.units",e.value)};put("dealerTarget",dealerPlan);put("lines",lines.size);lines.values.forEachIndexed{i,l->val k="l.$i.";put(k+"name",l.name);put(k+"role",l.role);put(k+"model",l.model);put(k+"due",l.due);put(k+"cost",l.unitCost);put(k+"price",l.price);put(k+"plan",l.plan);put(k+"sold",l.sold);if(extendedCatalog){put(k+"engine",l.engine?.encode()?:"");put(k+"transmission",l.transmission?.encode()?:"");put(k+"platform",l.platform?.encode()?:"")}};put("bodies",bodies.size);bodies.values.forEachIndexed{i,b->put("b.$i.name",b.name);put("b.$i.shape",b.shape.encode());put("b.$i.due",b.due)};put("progressive",progressive);put("startYear",startYear);put("rights",bodyRights.joinToString(","));put("salesHistory",monthlySales.joinToString(","));put("memory",memory.encode());put("rivalResearch",rivalResearchDue);put("commerce",commerce.encode());put("edition",edition.name);put("owner",owner);put("month",month);put("cash",cash);put("research",researchDue);put("first",first?:"");put("rival",rivalSold)
        put("products",products.size); products.forEachIndexed { i,x -> val k="p.$i."; put(k+"name",x.name);put(k+"kind",x.kind);put(k+"models",x.models.joinToString(","));put(k+"price",x.price);put(k+"plan",x.plan);put(k+"due",x.due);put(k+"stage",x.stage);put(k+"stock",x.stock);put(k+"sold",x.sold);put(k+"last",x.lastSold);if(extendedCatalog){put(k+"markets",retailMarkets[x.name]?.sortedBy{it.name}?.joinToString(","){it.name}?:"*");put(k+"stockTarget",stockTargets[x.name]?:-1);put(k+"predecessor",predecessors[x.name]?:"");val batch=batches[x.name];put(k+"batch",batch?.quantity?:-1);put(k+"batchMade",batch?.produced?:0);put(k+"retailLimit",retailLimits[x.name]?:-1);put(k+"made",modelOutput[x.name]?:-1)};put(k+"body",bodyAssignments[x.name]?:"");put(k+"gear",runningGear[x.name]?.encode()?:"");roles(x.kind).forEach{r->put(k+"component.$r",componentSelection(x.name)[r]?:"")} }
        if(extendedCatalog){put("automakers",automakers.size);automakers.forEachIndexed{i,f->val k="ai.$i.";put(k+"id",f.spec.id);put(k+"exportCountry",f.exportCountry?.name?:"");put(k+"exportDue",f.exportDue);put(k+"knowledge",f.knowledge.size);f.knowledge.entries.forEachIndexed{j,e->put(k+"k.$j.role",e.key.first);put(k+"k.$j.model",e.key.second);put(k+"k.$j.due",e.value)};put(k+"models",f.models.size);f.models.forEachIndexed{j,x->val q=k+"m.$j.";put(q+"name",x.name);put(q+"models",x.models.joinToString(","));put(q+"price",x.price);put(q+"plan",x.plan);put(q+"due",x.due);put(q+"stage",x.stage);put(q+"stock",x.stock);put(q+"sold",x.sold);put(q+"last",x.lastSold)}}}
        put("rivalProducts",rivalProducts.size); rivalProducts.forEachIndexed { i,x -> val k="r.$i."; put(k+"name",x.name);put(k+"kind",x.kind);put(k+"models",x.models.joinToString(","));put(k+"price",x.price);put(k+"plan",x.plan);put(k+"due",x.due);put(k+"stage",x.stage);put(k+"stock",x.stock);put(k+"sold",x.sold);put(k+"last",x.lastSold) }
        if(afterSales.hasHistory)put("afterSales",afterSales.encode())
        if(technologyLicensing.hasHistory)put("technologyLicensing",technologyLicensing.encode())
        if(technologyLicensing.hasHistory||afterSales.hasHistory||marketing.isNotEmpty()||lastRetail.keys.any{it.startsWith("resale:")}){put("marketing",marketing.size);marketing.forEachIndexed{i,c->val k="ad.$i.";put(k+"model",c.model);put(k+"country",c.country.name);put(k+"audience",c.audience.name);put(k+"budget",c.budget);put(k+"months",c.months);put(k+"start",c.start);put(k+"observed",c.observedMonths);put(k+"sales",c.audienceSales);put(k+"revenue",c.audienceRevenue)}}
        put("news",history.size);history.forEachIndexed { i,n -> put("n.$i.month",n.month);put("n.$i.text",n.text);put("n.$i.important",n.important) }
        return StringWriter().also { p.store(it,null) }.toString()
    }
    companion object {
        const val SUPPLIER="Atlas Components"
        const val RIVAL="Northstar"
        fun decode(edition: Edition, text: String): Game {
            val p=Properties().apply { load(StringReader(text)) }
            fun get(k:String)=requireNotNull(p.getProperty(k))
            fun num(k:String)=get(k).toInt()
            require(num("version") in 1..51 && get("edition")==edition.name)
            val g=Game(edition,get("owner"),if(num("version")>=5)num("startYear") else 2000,if(num("version")>=6)get("progressive").toBooleanStrict() else false,if(num("version")>=13)Country.valueOf(get("home")) else Country.LOCAL,if(num("version")>=14)get("starterChoice").toBooleanStrict() else false,num("version")>=15,num("version")>=30 && get("licensedStart").toBooleanStrict(),num("version")>=33 && get("historicalWorld").toBooleanStrict());g.month=num("month");g.commerce=g.opening(get("cash").toLong());g.researchDue=num("research");g.first=get("first").ifEmpty { null };g.rivalSold=get("rival").toLong()
            require(g.month>=0 && g.cash>=0 && g.researchDue>=-1 && g.rivalSold>=0);if(num("version")>=28)g.basicManufacturing=get("basicManufacturing").toBooleanStrict();if(num("version")>=31){g.customerMarkets=get("customerMarkets").toBooleanStrict();require(!g.customerMarkets||g.extendedCatalog)};if(num("version")>=34){g.lifecycleMarkets=get("lifecycleMarkets").toBooleanStrict();require(!g.lifecycleMarkets||g.customerMarkets)};if(num("version")>=42){g.competitivePricing=get("competitivePricing").toBooleanStrict();require(!g.competitivePricing||g.lifecycleMarkets)}
            repeat(num("products").also { require(it>=0) }) { i -> val k="p.$i."; val x=Product(get(k+"name"),get(k+"kind"),get(k+"models").split(',').map { it.toInt() },num(k+"price"),num(k+"plan"),num(k+"due"),num(k+"stage"),num(k+"stock"),get(k+"sold").toLong(),num(k+"last"));g.parts(x.kind,x.models);require(!g.extendedCatalog||HistoricalCatalog.compatible(x.models));require(!g.extendedCatalog || g.roles(x.kind).zip(x.models).all{(r,m)->m in g.availableModels(r)});require(x.stage in 0..3 && x.price in 1..1000000 && x.plan in 0..10000 && x.stock>=0 && x.sold>=0 && x.lastSold>=0 && g.products.none { it.name==x.name });g.products+=x;if(num("version")>=46){val raw=get(k+"markets");if(raw!="*"){val countries=if(raw.isEmpty())emptySet()else raw.split(",").map{Country.valueOf(it)}.also{require(it.distinct().size==it.size)}.toSet();g.setRetailMarkets(x.name,countries)}};if(num("version")>=35){val target=num(k+"stockTarget");require(target in -1..1000000);if(target>=0)g.stockTargets[x.name]=target};if(num("version")>=34){val parent=get(k+"predecessor");if(parent.isNotEmpty()){require(g.products.dropLast(1).any{it.name==parent&&it.stage==3&&it.kind==x.kind&&it.due<=x.due});g.predecessors[x.name]=parent}};if(num("version")>=29){val batch=num(k+"batch");val made=num(k+"batchMade");val limit=num(k+"retailLimit");val output=num(k+"made");require(batch in -1..1000000 && made>=0 && (if(batch<0)made==0 else made<=batch) && limit in -1..10000 && output in -1..10000 && (x.stage==3||output==-1));if(batch>=0)g.batches[x.name]=ProductionBatch(batch,made);if(limit>=0)g.retailLimits[x.name]=limit;if(output>=0)g.modelOutput[x.name]=output} }
            repeat(num("news").also { require(it>=0) }) { i -> val m=num("n.$i.month"); require(m in 0..g.month);g.history+=News(m,get("n.$i.text"),get("n.$i.important").toBooleanStrict()) }
            if(num("version")>=2) { g.commerce=Commerce.decode(get("commerce"));require(g.commerce.month==g.month && g.cash==get("cash").toLong());if(g.extendedCatalog){for(role in listOf("Кузов","Платформа","Двигатель","Трансмиссия"))for(m in g.modelIds(role)){val id=g.partId(role,m);if(id !in g.commerce.listingPrices()){require(if(role=="Кузов")num("version")<22 && m>=2 else num("version")<19 && m>=(if(role=="Платформа")2 else 4));g.commerce.register(SUPPLIER,id);g.commerce.list(SUPPLIER,id,g.partCost(role,m))}}};for(x in g.products.filter{it.stage==3})require(g.commerce.stock(g.owner,g.productId(x.name))==x.stock) }
            else { for(x in g.products.filter{it.stage==3}){val id=g.productId(x.name);g.commerce.register(g.owner,id);g.commerce.restoreOpening(g.owner,id,x.stock)};g.commerce.restoreMonth(g.month) }
            if(num("version")>=3){
                g.rivalResearchDue=num("rivalResearch");require(g.rivalResearchDue>=-1)
                repeat(num("rivalProducts").also{require(it>=0)}){i->val k="r.$i.";val x=Product(get(k+"name"),get(k+"kind"),get(k+"models").split(',').map{it.toInt()},num(k+"price"),num(k+"plan"),num(k+"due"),num(k+"stage"),num(k+"stock"),get(k+"sold").toLong(),num(k+"last"));g.parts(x.kind,x.models);require(!g.extendedCatalog||HistoricalCatalog.compatible(x.models));require(!g.extendedCatalog || g.roles(x.kind).zip(x.models).all{(r,m)->m in g.availableModels(r)});require(x.stage in listOf(0,2,3)&&x.price>0&&x.plan>=0&&x.stock>=0&&x.sold>=0&&x.lastSold>=0&&g.rivalProducts.none{it.name==x.name});if(x.stage==3)require(g.commerce.stock(RIVAL,g.rivalId(x.name))==x.stock);g.rivalProducts+=x}
            }else{g.commerce.plant(RIVAL,40,50)}
            g.memory=if(num("version")>=4)MarketMemory.decode(get("memory"))else MarketMemory(false)
            if(num("version")>=5){g.bodyRights.addAll(get("rights").split(',').filter{it.isNotEmpty()}.map{it.toInt().also{v->require(g.historical&&v in g.modelIds("Кузов") && (num("version")>=22||v<2))}});g.monthlySales.addAll(get("salesHistory").split(',').filter{it.isNotEmpty()}.map{it.toInt().also{v->require(v>=0)}});require(g.monthlySales.size<=12);if(g.historical && num("version")<8)require(g.products.all{it.models.first() in g.bodyRights})}
            if(num("version")>=14){repeat(num("studies").also{require(it>=0)}){i->val role=get("study.$i.role");val model=num("study.$i.model");val due=num("study.$i.due");val key=role to model;require(g.starterChoice && model in g.availableModels(role) && key !in g.studies && due>=g.availableFrom(role,model)+g.studyMonths(model) && due.toLong()<=g.month.toLong()+g.studyMonths(model) && (role!="Кузов" || model in g.bodyRights));g.studies[key]=due};require(!g.starterChoice || g.researchDue==-1);for((key,due) in g.studies)if(key.second>0 && key.first!="Кузов")require((g.studies[key.first to 0]?:Int.MAX_VALUE)<=due-g.studyMonths(key.second))}
            if(num("version")>=16){repeat(num("techniques").also{require(it in 0..EngineTechnique.entries.size)}){i->val t=EngineTechnique.valueOf(get("tech.$i.id"));val due=num("tech.$i.due");val start=due.toLong()-t.months;require((num("version")>=21||t.ordinal<(when(num("version")){20->18;19->15;18->12;17->6;else->3})) && t !in g.techniques && start>=t.earliest && start<=g.month && (g.studyDue(t.role,0)?.toLong()?:Long.MAX_VALUE)<=start);g.techniques[t]=due};for((t,due) in g.techniques)t.prerequisite?.let{require((g.techniques[it]?:Int.MAX_VALUE)<=due-t.months)}}
            if(num("version")>=7){
                repeat(num("bodies").also{require(it>=0)}){i->val k="b.$i.";val b=BodyProject(get(k+"name"),BodyShape.decode(get(k+"shape")),num(k+"due"));require((num("version")>=23||!b.shape.advancedStyle) && g.historical && b.name.isNotBlank() && b.name.length<=40 && b.shape.base in g.bodyRights && (!g.starterChoice || g.canDevelop("Кузов",b.shape.base)) && b.due>=3 && b.name !in g.bodies);g.bodies[b.name]=b}
                g.products.forEachIndexed{i,x->val b=get("p.$i.body");if(b.isNotEmpty()){g.designCost(x.kind,x.models,b);g.bodyAssignments[x.name]=b}}
            }
            if(num("version")>=8){
                repeat(num("lines").also{require(it>=0)}){i->val k="l.$i.";val l=ComponentLine(get(k+"name"),get(k+"role"),num(k+"model"),num(k+"due"),num(k+"cost"),num(k+"price"),num(k+"plan"),get(k+"sold").toLong(),if(num("version")>=16)get(k+"engine").takeIf{it.isNotEmpty()}?.let{require(it.split(',').size in when(num("version")){16->listOf(6);17->listOf(6,8);18,19->listOf(6,8,11);else->listOf(6,8,11,12)});EngineDesign.decode(it).also{d->require(num("version")>=20||d.layout.ordinal<(when(num("version")){19->8;18->5;else->3}))}}else null,if(num("version")>=21)get(k+"transmission").takeIf{it.isNotEmpty()}?.let{TransmissionDesign.decode(it)}else null,if(num("version")>=44)get(k+"platform").takeIf{it.isNotEmpty()}?.let{PlatformDesign.decode(it)}else null);require(g.historical && l.name.isNotBlank() && l.name.length<=40 && l.name !in g.lines && l.model in g.availableModels(l.role) && (!g.starterChoice || g.canDevelop(l.role,l.model)) && l.due>=4 && (if(l.platform!=null)l.engine==null&&l.transmission==null&&l.role=="Платформа"&&l.due>=l.platform.months&&l.due.toLong()<=g.month.toLong()+l.platform.months&&g.platformAllowed(l.model,l.platform,l.due-l.platform.months)&&l.unitCost==l.platform.unitCost else if(l.transmission!=null)l.engine==null && l.role=="Трансмиссия" && l.due>=l.transmission.months && l.due.toLong()<=g.month.toLong()+l.transmission.months && g.transmissionAllowed(l.model,l.transmission,l.due-l.transmission.months) && l.unitCost==l.transmission.unitCost else if(l.engine==null)l.unitCost==g.partCost(l.role,l.model)*3/4 else l.role=="Двигатель" && l.due>=l.engine.months && l.due.toLong()<=g.month.toLong()+l.engine.months && g.engineAllowed(l.model,l.engine,l.due-l.engine.months) && l.unitCost==l.engine.unitCost) && l.price in 1..1000000 && l.plan in 0..ComponentLine.CAPACITY && l.sold>=0);if(l.due<=g.month)require(g.commerce.listingPrices()[l.id]==l.price);g.lines[l.name]=l}
                g.products.forEachIndexed{i,x->val selected=g.roles(x.kind).mapNotNull{r->get("p.$i.component.$r").takeIf{it.isNotEmpty()}?.let{r to it}}.toMap();g.designCost(x.kind,x.models,g.bodyAssignments[x.name],selected);if(g.historical)require(x.models.first() in g.bodyRights || "Кузов" in selected);if(selected.isNotEmpty())g.componentAssignments[x.name]=selected}
            }
            if(num("version")>=9)g.products.forEachIndexed{i,x->val s=get("p.$i.gear");if(s.isNotEmpty()){val gear=RunningGear.decode(s);require(num("version")>=23||!gear.advancedWheels);require(num("version")>=45||gear.finish.isStandard);g.designCost(x.kind,x.models,g.bodyAssignments[x.name],g.componentSelection(x.name),gear);g.runningGear[x.name]=gear}}
            if(num("version")>=12){
                repeat(num("facilities").also{require(it>=0 && it<(Int.MAX_VALUE-1000)/1200)}){i->val k="facility.$i.";val f=Facility(get(k+"name"),FacilityKind.valueOf(get(k+"kind")),num(k+"due"),if(num("version")>=13)Country.valueOf(get(k+"country")) else g.home);require(g.historical && f.name.isNotBlank() && f.name.length<=40 && f.name !in g.facilities && f.name !in listOf("Мастерская","Первый автосалон") && f.due>=f.kind.months && f.due.toLong()<=g.month.toLong()+f.kind.months);require(g.territoryAvailable(f.country) && (f.country==g.home || g.home!=Country.LOCAL && f.country!=Country.LOCAL && (f.kind==FacilityKind.DEALER||num("version")>=24 && g.extendedCatalog)));val upgraded=if(num("version")>=38){val count=num(k+"expansions");val due=num(k+"expansionDue");require(count>=0 && due>=-1 && (due==-1 || (due>g.month && due.toLong()<=g.month.toLong()+f.expansionMonths)) && (count==0 && due==-1 || f.due<=g.month) && count.toLong()*f.expansionMonths<=g.month.toLong()-minOf(g.month,f.due));f.copy(expansions=count,expansionDue=due.takeIf{it>=0})}else f;require(upgraded.reservedOverhead<=Int.MAX_VALUE-1000L);val staffed=if(num("version")>=39){val target=num(k+"staffTarget");require(target in -1..upgraded.units && (target==-1||upgraded.due<=g.month));upgraded.copy(staffTarget=target.takeIf{it>=0})}else upgraded;val improved=if(num("version")>=40){val trained=get(k+"trained").toBooleanStrict();val td=num(k+"trainingDue");val modernized=get(k+"modernized").toBooleanStrict();val md=num(k+"modernizationDue");fun valid(done:Boolean,due:Int,duration:Int):Boolean {return if(done)due==-1&&g.month.toLong()>=f.due.toLong()+duration else due==-1||(f.due<=g.month&&due>g.month&&due.toLong()<=g.month.toLong()+duration&&due.toLong()>=f.due.toLong()+duration)};require(valid(trained,td,f.trainingMonths)&&valid(modernized,md,f.modernizationMonths)&&(f.kind==FacilityKind.ASSEMBLY||!modernized&&md==-1));staffed.copy(trained=trained,trainingDue=td.takeIf{it>=0},modernized=modernized,modernizationDue=md.takeIf{it>=0})}else staffed;g.facilities[f.name]=improved}
                require(g.facilities.values.sumOf{it.reservedOverhead}<=Int.MAX_VALUE-1000L)
                val produced=num("lastAssembly");require(produced in -1..g.capacity && (g.historical || produced==-1));g.lastAssemblyOutput=produced.takeIf{it>=0}
                if(g.historical){val plant=g.commerce.plantInfo(g.owner);require(plant.capacity==g.capacity && plant.overhead==g.assemblyOverhead())}
            }
            if(num("version")>=24){
                repeat(num("plantAssignments").also{require(it in 0..g.products.size)}){i->val model=get("pa.$i.model");require(model !in g.plantAssignments);g.assignSite(model,get("pa.$i.site"))}
                repeat(num("plantOutput").also{require(it in 0..g.assemblySites.size)}){i->val site=get("po.$i.site");val n=num("po.$i.units");require(site !in g.plantOutput && g.assemblySites.any{it.name==site} && n in 0..g.siteCapacity(site));g.plantOutput[site]=n}
                require(g.plantOutput.isEmpty() || (g.plantOutput.size==g.assemblySites.size && g.plantOutput.values.sum()==g.lastAssemblyOutput))
            }
            if(num("version")>=25){
                g.regionalLogistics=get("regional").toBooleanStrict();require(!g.regionalLogistics||g.historical)
                val goods=g.logisticsGoods().toSet();val sites=g.assemblySites.map{it.name}.toSet()
                repeat(num("regionStocks").also{require(it>=0 && (g.regionalLogistics||it==0))}){i->val site=get("rs.$i.site");val id=get("rs.$i.id");val n=num("rs.$i.n");require(site in sites && site!="Мастерская" && id in goods && n>0 && (site to id) !in g.regionalStock);g.regionalStock[site to id]=n}
                repeat(num("shipments").also{require(it>=0 && (g.regionalLogistics||it==0))}){i->val a=get("sh.$i.from");val b=get("sh.$i.to");val id=get("sh.$i.id");val n=num("sh.$i.n");val due=num("sh.$i.due");require(a in sites && b in sites && a!=b && id in goods && n>0 && due>=0 && due.toLong()<=g.month.toLong()+g.route(a,b).first);g.shipments+=PlantShipment(a,b,id,n,due)}
            }
            if(num("version")>=41){
                g.setInternationalDealerSupply(get("internationalDealerSupply").toBooleanStrict())
                val count=num("dealerShipments");require(count>=0&&(count==0||g.regionalLogistics&&g.home!=Country.LOCAL))
                val sites=g.assemblySites.filter{it.name!="Мастерская"}.associateBy{it.name}
                repeat(count){i->val k="ds.$i.";val from=get(k+"from");val country=Country.valueOf(get(k+"country"));val model=get(k+"model");val n=num(k+"quantity");val due=num(k+"due")
                    val site=sites.getValue(from);require(country!=Country.LOCAL&&country!=site.country&&g.territoryAvailable(country)&&g.marketCapacity(country)>0&&g.products.any{it.name==model&&it.stage==3}&&n>0&&due>site.due&&due.toLong()<=g.month.toLong()+2)
                    require(g.dealerPending(model,country)+n<=Int.MAX_VALUE)
                    g.dealerShipments+=DealerShipment(from,country,model,n,due)
                }
            }
            if(num("version")>=26){
                g.independentSuppliers=get("independentSuppliers").toBooleanStrict();g.autoLogistics=get("autoLogistics").toBooleanStrict();require(!g.autoLogistics||g.regionalLogistics)
                for(f in SupplierMarket.firms){val seller=SupplierMarket.identity(f,g.owner);require(g.commerce.hasCompany(seller)==g.independentSuppliers);if(g.independentSuppliers){val plant=g.commerce.plantInfo(seller);require(plant.capacity==f.capacity&&plant.overhead==300);for(id in g.supplierParts(f)){val sku=SupplierMarket.sku(f,id);require(g.commerce.makerOf(sku)==seller&&g.commerce.listingPrices()[sku] in setOf(85,95,105).map{maxOf(1,g.standardPrice(id)*it/100)})}}}
            }
            if(num("version")>=27){
                val count=num("automakers");require(count==0||count==AutomakerSpec.firms.size)
                for(spec in AutomakerSpec.firms)require(g.commerce.hasCompany(spec.identity(g.owner))==(count>0))
                repeat(count){i->val k="ai.$i.";val spec=AutomakerSpec.firms[i];require(num(k+"id")==spec.id);val name=spec.identity(g.owner);val f=AutomakerState(spec,name);if(num("version")>=32){f.exportCountry=get(k+"exportCountry").takeIf{it.isNotEmpty()}?.let{Country.valueOf(it)};f.exportDue=num(k+"exportDue");require(if(f.exportCountry==null)f.exportDue==-1 else f.exportCountry!=spec.country&&f.exportCountry!=Country.LOCAL&&g.territoryAvailable(f.exportCountry!!)&&f.exportDue>=2&&f.exportDue.toLong()<=g.month.toLong()+2)};val plant=g.commerce.plantInfo(name);require(plant.capacity==spec.capacity&&plant.overhead==spec.overhead)
                    repeat(num(k+"knowledge").also{require(it in 0..22)}){j->val role=get(k+"k.$j.role");val m=num(k+"k.$j.model");val due=num(k+"k.$j.due");val key=role to m;require(role in g.roles("Автомобиль")&&m in g.availableModels(role)&&key !in f.knowledge&&due>=g.availableFrom(role,m)+g.studyMonths(m)&&due.toLong()<=g.month.toLong()+g.studyMonths(m));f.knowledge[key]=due}
                    repeat(num(k+"models").also{require(it>=0)}){j->val q=k+"m.$j.";val x=Product(get(q+"name"),"Автомобиль",get(q+"models").split(',').map{it.toInt()},num(q+"price"),num(q+"plan"),num(q+"due"),num(q+"stage"),num(q+"stock"),get(q+"sold").toLong(),num(q+"last"));g.parts(x.kind,x.models);require(x.name==spec.modelPrefix+" "+(j+1)&&x.models[0] in spec.bodies&&HistoricalCatalog.compatible(x.models)&&g.roles(x.kind).zip(x.models).all{(f.knowledge[it]?:Int.MAX_VALUE)<=x.due-2}&&x.due>=2&&x.due.toLong()<=g.month.toLong()+2&&x.price in 1..1000000&&x.plan in 0..spec.capacity&&x.stage in listOf(0,2,3)&&x.stock>=0&&x.sold>=0&&x.lastSold>=0&&x.lastSold.toLong()<=x.sold);val id=g.aiId(f,x.name);if(x.stage==3)require(g.commerce.makerOf(id)==name&&g.commerce.stock(name,id)==x.stock)else require(g.commerce.makerOf(id)==null&&x.stock==0&&x.sold==0L);f.models+=x};g.automakers+=f
                }
            }
            if(num("version")>=32){g.internationalMarkets=get("internationalMarkets").toBooleanStrict();require(!g.internationalMarkets||g.customerMarkets&&g.home!=Country.LOCAL)
                val names=(g.marketRows()+if(num("version")>=49)g.resaleRows()else emptyList()).map{it.first}.toSet();repeat(num("worldSales").also{require(it in 0..Country.entries.size*(g.automakers.size+2))}){i->val c=Country.valueOf(get("ws.$i.country"));val company=get("ws.$i.company");val n=num("ws.$i.units");val key=c to company;require(g.internationalMarkets&&c!=Country.LOCAL&&g.territoryAvailable(c)&&company in names&&n>=0&&key !in g.worldSales);g.worldSales[key]=n};for(c in g.marketCountries())require(g.worldRetail(c)<=g.marketDemand(c))
            }
            if(num("version")>=10){g.dealerPlan=num("dealerTarget");require(g.dealerPlan in 0..g.dealerCapacity)}
            if(num("version")>=11){val ids=(g.marketRows()+if(num("version")>=49)g.resaleRows()else emptyList()).map{it.second}.toSet();repeat(num("lastRetail").also{require(it>=0)}){i->val id=get("retail.$i.id");val n=num("retail.$i.units");require(g.historical && id in ids && n>=0 && id !in g.lastRetail);g.lastRetail[id]=n};require(g.retailTotal<=if(g.internationalMarkets)g.marketCountries().sumOf{g.marketDemand(it)} else if(num("version")>=13)g.demandAt()+g.facilityProjects.filter{it.kind==FacilityKind.DEALER && it.country!=g.home && it.due<=g.month}.map{it.country}.distinct().sumOf{g.marketDemand(it)/3} else g.demandAt())}
            if(num("version")>=13){repeat(num("countrySales").also{require(it>=0)}){i->val country=Country.valueOf(get("cs.$i.country"));val n=num("cs.$i.units");require(g.historical && g.territoryAvailable(country) && country !in g.countrySales && n in 0..g.marketCapacity(country));g.countrySales[country]=n};require(g.countrySales.values.sum()<=g.retailTotal)}
            if(g.worldSales.isNotEmpty()){require(g.worldSales.values.sum()==g.retailTotal);for((c,n) in g.countrySales)require(g.marketParticipants(c)[g.owner]==n);for((key,n) in g.worldSales)if(key.second==g.owner)require(g.marketSales(key.first)==n)}
            if(num("version")>=29)require(g.modelOutput.isEmpty()||g.modelOutput.values.sum()==g.lastAssemblyOutput)
            if(num("version")>=37){g.setDirectDealerSupply(get("directDealerSupply").toBooleanStrict())}
            if(num("version")>=36){g.setAutomaticFinishedFreight(get("automaticFinishedFreight").toBooleanStrict())}
            if(num("version")>=35){g.automaticDealerSupply=get("automaticDealerSupply").toBooleanStrict();val rows=get("operationsHistory").split(';').filter{it.isNotEmpty()}.map{OperatingMonth.decode(it)};require(rows.size<=12&&rows.zipWithNext().all{(a,b)->b.month==a.month+1}&&(rows.isEmpty()||rows.last().month==g.month));g.monthlyReports.addAll(rows)}
            if(num("version")>=43)get("vehicleDraft").takeIf{it.isNotEmpty()}?.let{val draft=VehicleDraft.decode(it);require(num("version")>=45||draft.gear.finish.isStandard);g.setVehicleDraft(draft)}
            if(num("version")>=47){
                require(g.extendedCatalog&&g.historical&&g.customerMarkets)
                repeat(num("marketing").also{require(it>=(if(num("version")>=49)0 else 1)&&it.toLong()<=g.products.size.toLong()*Country.entries.size*CustomerGroup.entries.size*(if(num("version")>=48)g.month.toLong()+1 else 1L))}){i->
                    val k="ad.$i.";val name=get(k+"model");val country=Country.valueOf(get(k+"country"));val audience=CustomerGroup.valueOf(get(k+"audience"));val budget=get(k+"budget").toLong();val months=num(k+"months");val start=num(k+"start")
                    require(g.products.any{it.name==name&&it.stage==3&&it.kind=="Автомобиль"}&&(country!=Country.LOCAL||country==g.home))
                    require(budget in 1..1_000_000_000L&&months in 1..12&&start>0&&start<=Int.MAX_VALUE-months+1&&start.toLong()<=g.month.toLong()+1)
                    val observed=if(num("version")>=48)num(k+"observed")else 0
                    val sales=if(num("version")>=48)get(k+"sales").toLong()else 0L
                    val revenue=if(num("version")>=48)get(k+"revenue").toLong()else 0L
                    val campaign=MarketingCampaign(name,country,audience,budget,months,start,observed,sales,revenue)
                    require(observed in 0..minOf(months,(g.month-start+1).coerceAtLeast(0))&&sales in 0..observed.toLong()*Int.MAX_VALUE&&revenue>=sales&&revenue<=sales*1_000_000L)
                    require(num("version")>=48||campaign.end>=g.month)
                    require(g.marketing.none{it.model==name&&it.country==country&&it.audience==audience&&it.start<=campaign.end&&campaign.start<=it.end})
                    g.marketing+=campaign
                }
            }
            if(num("version")==50||num("version")>=51&&p.containsKey("afterSales")){require(g.extendedCatalog&&g.historical&&g.edition==Edition.automotive);g.afterSales=AfterSales.decode(get("afterSales"),g.month,g.products.filter{it.stage==3}.associate{it.name to it.sold})}
            if(num("version")>=51){
                require(g.extendedCatalog&&g.historical&&g.edition==Edition.automotive)
                val engines=g.lines.values.filter{it.engine!=null&&it.due<=g.month}.associate{it.name to it.model}
                val models=g.automakers.flatMap{f->f.models.map{x->
                    val id=g.aiId(f,x.name)
                    val produced=if(x.stage==3)x.sold+g.commerce.stock(f.name,id)+g.commerce.dealerStock(f.name,id)+g.marketCountries().filter{it!=g.home}.sumOf{g.commerce.exportStock(f.name,id,it).toLong()}else 0L
                    (f.name to x.name) to (x.models[2] to produced)
                }}.toMap()
                g.technologyLicensing=TechnologyLicensing.decode(get("technologyLicensing"),engines.keys,models,engines)
            }
            return g
        }
    }
}
