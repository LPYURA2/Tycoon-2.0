package org.tycoon2.nativegame

/** Guidance only: never changes the economy or grants/revokes access to an operation. */
enum class GrowthStage(val title:String){
    FIRST_CAR("Первая модель"), DEVELOPMENT("Разработка"), FIRST_SALES("Первые продажи"), SERIES("Серийное производство"), NETWORK("Развитие компании"), INDUSTRY("Промышленная группа"), INTERNATIONAL("Международная компания")
}
enum class GrowthAction(val title:String){
    DESIGN("Создать автомобиль"), PROJECTS("Перейти к проектам"), PRODUCTION("Управлять выпуском"), RESEARCH("Исследовать технологии"), EXPAND("Расширить производство"), COMPONENTS("Разработать компоненты"), WORLD("Изучить мировые рынки"), LOGISTICS("Управлять логистикой")
}
data class GrowthAdvice(val stage:GrowthStage,val action:GrowthAction,val explanation:String){
    val simpleMenus get()=stage.ordinal<=GrowthStage.SERIES.ordinal
}
object GrowthGuide {
    fun advise(g:Game):GrowthAdvice {
        val projects=g.projects;val released=projects.filter{it.stage==3};val sold=projects.sumOf{it.sold};val facilities=g.facilityProjects
        return when {
            facilities.any{it.country!=g.home}->GrowthAdvice(GrowthStage.INTERNATIONAL,GrowthAction.LOGISTICS,"Следите за местными запасами, доставками и продажами на разных рынках. Зарубежные предприятия сохраняют самостоятельные мощности.")
            g.componentLines.isNotEmpty()->GrowthAdvice(GrowthStage.INDUSTRY,GrowthAction.COMPONENTS,"Развивайте собственные детали и продавайте их другим компаниям. Выпуск автомобилей не обязателен.")
            facilities.isNotEmpty()||released.size>=2->GrowthAdvice(GrowthStage.NETWORK,GrowthAction.RESEARCH,"Улучшайте модельный ряд, изучайте технологии и планируйте выпуск с учётом мощности заводов и сбыта.")
            projects.isEmpty()->GrowthAdvice(GrowthStage.FIRST_CAR,GrowthAction.DESIGN,"Создайте первый автомобиль. Базовые детали по лицензии мастерская может изготовить сама; ручные закупки необязательны.")
            released.isEmpty()->GrowthAdvice(GrowthStage.DEVELOPMENT,GrowthAction.PROJECTS,"Дождитесь готовности прототипа и выпустите автомобиль. Отдельно закупать базовые детали не нужно при включённом базовом производстве.")
            sold==0L->GrowthAdvice(GrowthStage.FIRST_SALES,GrowthAction.PRODUCTION,"Установите цену и месячный план. Каждая партия собирается заново, продажи ограничены спросом и запасом.")
            g.lastAssemblyOutput==g.capacity && released.sumOf{it.lastSold}>=g.capacity && g.cash>=FacilityKind.ASSEMBLY.investment+FacilityKind.DEALER.investment+g.capacity*released.minOf{g.designCost(it.kind,it.models,g.bodyFor(it.name)?.name,g.componentSelection(it.name),g.gearFor(it.name))}.toLong()->GrowthAdvice(GrowthStage.SERIES,GrowthAction.EXPAND,"Мастерская загружена, автомобили продаются. Можно расширить сборку и сбыт, оставив деньги на следующую партию.")
            else->GrowthAdvice(GrowthStage.SERIES,GrowthAction.PRODUCTION,"Сравните план с продажами и остатками. Улучшайте автомобиль и исследуйте новые технологии в удобном темпе.")
        }
    }
}
