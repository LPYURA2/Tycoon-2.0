"""Black-box Android smoke test: genuine UI taps, normal clock, read-only save inspection."""
import pathlib
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PKG = "org.tycoon2.automotive"
OUT = pathlib.Path("dist/android-ui")
OUT.mkdir(parents=True, exist_ok=True)

def adb(*args, binary=False):
    p = subprocess.run(["adb", *args], check=True, stdout=subprocess.PIPE,
                       stderr=subprocess.PIPE, timeout=40)
    return p.stdout if binary else p.stdout.decode("utf-8", errors="replace")

def screenshot(name):
    (OUT / (name + ".png")).write_bytes(adb("exec-out", "screencap", "-p", binary=True))

def hierarchy():
    for _ in range(3):
        try:
            adb("shell", "uiautomator", "dump", "/sdcard/tycoon-ui.xml")
            xml = adb("shell", "cat", "/sdcard/tycoon-ui.xml")
            (OUT / "last-hierarchy.xml").write_text(xml, encoding="utf-8")
            return ET.fromstring(xml)
        except (subprocess.SubprocessError, ET.ParseError):
            time.sleep(1)
    raise RuntimeError("UI hierarchy unavailable")

def bounds(node):
    return [int(x) for x in re.findall(r"\d+", node.get("bounds", ""))]

def tap(node):
    x1, y1, x2, y2 = bounds(node)
    assert x2 > x1 and y2 > y1, node.attrib
    adb("shell", "input", "tap", str((x1+x2)//2), str((y1+y2)//2))
    time.sleep(.6)

def acknowledge_overlay(tree):
    nodes=list(tree.iter("node"))
    if any(n.get("package")=="android" and n.get("resource-id")=="android:id/immersive_cling_title" for n in nodes):
        ok=next((n for n in nodes if n.get("package")=="android" and n.get("resource-id")=="android:id/ok"),None)
        if ok is not None:
            screenshot("00-android-fullscreen-tutorial")
            tap(ok)
            return True
    if any(n.get("package")==PKG and n.get("text")=="Важные события" for n in nodes):
        close=next((n for n in nodes if n.get("package")==PKG and n.get("text","").strip().casefold()=="закрыть"),None)
        if close is not None:
            tap(close)
            return True
    return False

def find(predicate, description, scroll=True):
    # Inspect the real visible nodes. Swipes are scoped to independently scrolling panes.
    def inspect():
        tree=hierarchy()
        if acknowledge_overlay(tree):
            tree=hierarchy()
        for node in tree.iter("node"):
            if predicate(node) and len(bounds(node))==4:
                x1,y1,x2,y2=bounds(node)
                if x2>x1 and y2>y1:
                    return tree,node
        return tree,None
    tree,node=inspect()
    if node is not None:
        return node
    # A new full-screen dialog can arrive after the previous hierarchy snapshot.
    # Require the same visible element, but allow a bounded transition window.
    deadline=time.monotonic()+(5 if scroll else 12)
    while time.monotonic()<deadline:
        time.sleep(.4)
        tree,node=inspect()
        if node is not None:
            return node
    if scroll:
        names=["Выбор и настройка комплектующих","Содержимое раздела",
               "Автомобиль и характеристики","Навигация разделов"]
        if description=="editable field":
            names.insert(0,names.pop(2))
        panes=[]
        for name in names:
            match=next((n for n in tree.iter("node") if n.get("content-desc")==name and len(bounds(n))==4),None)
            if match is not None:
                panes.append(bounds(match))
        if not panes:
            panes=[bounds(tree.find("node"))]
        for x1,y1,x2,y2 in panes:
            if x2-x1<40 or y2-y1<80:
                continue
            x=(x1+x2)//2
            top,bottom=y1+(y2-y1)//5,y1+(y2-y1)*4//5
            for direction in (1,-1):
                for _ in range(6):
                    a,b=(bottom,top) if direction==1 else (top,bottom)
                    adb("shell","input","swipe",str(x),str(a),str(x),str(b),"450")
                    time.sleep(.4)
                    _,node=inspect()
                    if node is not None:
                        return node
    raise AssertionError("Not found: "+description)

def text_node(text, scroll=True):
    return find(lambda n:n.get("text","").strip().casefold()==text.casefold(),text,scroll)

def click(text, scroll=True):
    tap(text_node(text,scroll))

def enter(text):
    tap(find(lambda n:n.get("class")=="android.widget.EditText","editable field"))
    adb("shell","input","text",text)
    time.sleep(.5)
    if re.search(r"mInputShown=true|mIsInputViewShown=true",adb("shell","dumpsys","input_method")):
        adb("shell","input","keyevent","4")
    time.sleep(.5)

def saved():
    xml=adb("shell","run-as",PKG,"cat","shared_prefs/tycoon_native.xml")
    world=ET.fromstring(xml).find("./string[@name='world']")
    assert world is not None
    return dict(line.split("=",1) for line in (world.text or "").splitlines()
                if "=" in line and not line.startswith(("#","!")))

def start():
    adb("shell","am","start","-W","-n",PKG+"/org.tycoon2.nativegame.MainActivity")
    # A clean Android image may display the system's first-use immersive tutorial.
    # Acknowledge only that exact system-owned window, as a real user would.
    deadline=time.monotonic()+25
    while time.monotonic()<deadline:
        tree=hierarchy()
        nodes=list(tree.iter("node"))
        tutorial=any(n.get("package")=="android" and
                     n.get("resource-id")=="android:id/immersive_cling_title" for n in nodes)
        if tutorial:
            ok=next((n for n in nodes if n.get("package")=="android" and
                     n.get("resource-id")=="android:id/ok"),None)
            if ok is not None:
                screenshot("00-android-fullscreen-tutorial")
                tap(ok)
                print("Acknowledged Android immersive tutorial")
        elif any(n.get("package")==PKG and n.get("resource-id")==PKG+":id/new_game"
                 for n in nodes):
            return
        time.sleep(.5)
    raise AssertionError("Automotive main menu did not become available")

def wait_saved(predicate,seconds):
    deadline=time.monotonic()+seconds
    while time.monotonic()<deadline:
        state=saved()
        if predicate(state):
            return state
        # Important event dialogs pause the ordinary calendar; dismiss if present.
        tree=hierarchy()
        acknowledge_overlay(tree)
        time.sleep(1)
    raise AssertionError("Expected campaign state not reached")

if __name__ == "__main__":
    try:
        adb("shell","wm","size","810x1440")
        adb("shell","wm","density","160")
        adb("shell","pm","clear",PKG)
        start()
        screenshot("01-menu")
        click("Новая игра",False)
        enter("SmokeWorks")
        click("Создать компанию")
        text_node("Лицензия на автомобиль",False)
        screenshot("02-licence")
        click("Купить и открыть конструктор")
        text_node("Создание автомобиля",False)
        text_node("Комплектация автомобиля",False)
        find(lambda n:n.get("content-desc")=="Автомобиль и характеристики","independent preview pane",False)
        find(lambda n:n.get("content-desc")=="Выбор и настройка комплектующих","independent configuration pane",False)
        text_node("К расчёту",False)
        text_node("Сохранить черновик",False)
        text_node("Инженерный режим",False)
        tap(find(lambda n:n.get("content-desc")=="Раздел: Двигатель","pinned engine category",False))
        text_node("Выберите готовую деталь")
        screenshot("03a-engine-category")
        click("Инженерный режим",False)
        text_node("Выберите готовую деталь")
        screenshot("03b-engine-expanded")
        tap(find(lambda n:n.get("content-desc")=="Раздел: КПП","pinned transmission category",False))
        find(lambda n:n.get("content-desc","").startswith("Схема трансмиссии · "),"configured transmission preview")
        screenshot("03b-transmission-expanded")
        tap(find(lambda n:n.get("content-desc")=="Раздел: Двигатель","pinned engine category",False))
        click("Обычный режим",False)
        text_node("Выберите готовую деталь")
        tap(find(lambda n:n.get("content-desc")=="Раздел: Обзор","pinned overview category",False))
        text_node("Комплектация автомобиля",False)
        enter("SmokeCar")
        tap(find(lambda n:n.get("content-desc")=="Раздел: Кузов","body category",False))
        text_node("Материалы и оформление")
        text_node("Материал кузова")
        click("Сталь")
        click("Лёгкие сплавы")
        find(lambda n:n.get("content-desc","").startswith("Схема кузова "),"actual configured car drawing")
        screenshot("03c-body-material")
        for view,label in [("Спереди","front"),("Сзади","rear"),("Салон","interior"),("Профиль","side")]:
            click(view)
            find(lambda n:n.get("content-desc","").startswith("Схема кузова ") and n.get("content-desc","").endswith(" · "+view),"configured vehicle "+label)
            screenshot("03c-vehicle-"+label)
        tap(find(lambda n:n.get("content-desc")=="Раздел: Обзор","overview category",False))
        screenshot("03-designer")
        click("Сохранить черновик")
        state=saved()
        assert state["rights"]=="0" and state["products"]=="0" and "SmokeCar" in state["vehicleDraft"]
        adb("shell","am","force-stop",PKG)
        start()
        click("Продолжить",False)
        click("Проекты",False)
        click("Продолжить черновик")
        text_node("SmokeCar")
        screenshot("04-restored-draft")
        click("К расчёту",False)
        text_node("Расчёт проекта",False)
        text_node("Начать разработку",False)
        screenshot("05-project-calculation")
        click("Начать разработку",False)
        find(lambda n:n.get("content-desc","").startswith("Разработка проектов:"),"office development progress",False)
        state=saved()
        assert state["p.0.name"]=="SmokeCar" and state["products"]=="1" and state["vehicleDraft"]==""
        assert state["p.0.gear"].split(",")[10]=="1"
        screenshot("06-prototype")
        wait_saved(lambda s:int(s["p.0.stage"])>=1,110)
        click("Проекты",False)
        text_node("Новая модель",False)
        click("Готовые прототипы",False)
        text_node("SmokeCar")
        text_node("Новая модель",False)
        screenshot("06-project-catalogue")
        text_node("Новая модель",False)
        find(lambda n:n.get("content-desc")=="Навигация разделов","catalogue sidebar",False)
        find(lambda n:n.get("content-desc")=="Содержимое раздела","catalogue content",False)
        click("Выпустить")
        text_node("Подготовка выпуска",False)
        text_node("Цена продажи (USD)",False)
        text_node("Все действующие рынки")
        click("Все действующие рынки")
        text_node("Ограничивать запас двумя месячными планами")
        screenshot("06a-release-setup")
        click("Начать продажи",False)
        assert saved()["p.0.stage"]=="3"
        assert saved()["p.0.markets"] not in ("*","")
        assert int(saved()["p.0.stockTarget"])>=0
        wait_saved(lambda s:int(s["p.0.sold"])>0,80)
        screenshot("07-first-sale")
        click("Заводы",False)
        text_node("Производство",False)
        text_node("Все предприятия",False)
        text_node("Готовый запас",False)
        text_node("Автомобили в производстве",False)
        text_node("SmokeCar",False)
        screenshot("07a-production-overview")
        click("‹  Офис",False)
        tap(find(lambda n:n.get("content-desc")=="Раздел офиса: Рынок","market navigation",False))
        tree=hierarchy()
        if any(n.get("text")=="Обзор рынка и конкурентов" for n in tree.iter("node")):
            click("Обзор рынка и конкурентов")
        elif any(n.get("text")=="Мировой рынок" for n in tree.iter("node")):
            click("Мировой рынок",False)
            click("Обзор рынка")
        else:
            click("Обзор рынка и конкурентов")
        click("Сравнить автомобили")
        text_node("Сравнение автомобилей",False)
        click("Семейные",False)
        text_node("Привлекательность с учётом цены")
        screenshot("07b-market-comparison")
        click("‹  Офис",False)
        tap(find(lambda n:n.get("content-desc")=="Раздел офиса: Новости","news navigation",False))
        click("Обзоры моделей",False)
        text_node("Оценки покупателей",False)
        click("Открыть архив обзоров")
        click("Мои автомобили",False)
        text_node("SmokeCar")
        text_node("Цена на дату оценки")
        screenshot("07c-review-archive")
        click("К новостям",False)
        click("Поиск публикаций",False)
        text_node("Поиск публикаций",False)
        enter("SmokeCar")
        click("Найти",False)
        click("Первые продажи",False)
        text_node("SmokeCar")
        screenshot("07d-publication-search")
        click("‹  Офис",False)
        print("ANDROID_UI_FIRST_CAR_PASS: licence, constructor, persistent draft, prototype, launch and sale",flush=True)
        # Continue the same campaign without editing the saved game or speeding up time.
        click("Проекты",False)
        click("Новая модель",False)
        text_node("Лицензия на автомобиль",False)
        click("Открыть конструктор")
        text_node("Создание автомобиля",False)
        enter("SmokeNext")
        tap(find(lambda n:n.get("content-desc")=="Раздел: Двигатель","engine category",False))
        tap(find(lambda n:n.get("text","").startswith("Освоить "),"engine family study"))
        state=saved()
        assert state["studies"]=="1" and "SmokeNext" in state["vehicleDraft"]
        study_due=int(state["study.0.due"])
        screenshot("08-engine-study")
        click("Сохранить проект и вернуться в офис")
        wait_saved(lambda x:int(x["month"])>=study_due,150)
        click("Проекты",False)
        click("Продолжить черновик")
        text_node("SmokeNext")
        click("Создать собственный компонент")
        text_node("Конструктор двигателя",False)
        enter("SmokeMotor")
        text_node("Диаметр цилиндра / радиус ротора, мм")
        text_node("Точная настройка")
        screenshot("09-engine-geometry")
        click("Точная настройка",False)
        text_node("Скрыть точную настройку",False)
        click("Скрыть точную настройку",False)
        click("Начать разработку",False)
        text_node("Создание автомобиля",False)
        state=saved()
        assert state["lines"]=="1" and state["l.0.name"]=="SmokeMotor" and state["l.0.engine"]
        assert "SmokeNext" in state["vehicleDraft"]
        engine_due=int(state["l.0.due"])
        screenshot("10-engine-development")
        click("Сохранить проект и вернуться в офис")
        wait_saved(lambda x:int(x["month"])>=engine_due,240)
        click("Проекты",False)
        click("Продолжить черновик")
        tap(find(lambda n:n.get("content-desc","").startswith("SmokeMotor · свой узел"),"ready own engine"))
        screenshot("11-own-engine-selected")
        click("К расчёту",False)
        click("Начать разработку",False)
        find(lambda n:n.get("content-desc","").startswith("Разработка проектов:"),"second office development progress",False)
        state=saved()
        assert state["products"]=="2" and state["p.1.name"]=="SmokeNext"
        assert any(k.startswith("p.1.component.") and v=="SmokeMotor" for k,v in state.items())
        wait_saved(lambda x:int(x["p.1.stage"])>=1,150)
        click("Проекты",False)
        click("Выпустить")
        text_node("Подготовка выпуска",False)
        click("Начать продажи",False)
        assert saved()["p.1.stage"]=="3"
        state=wait_saved(lambda x:int(x["p.1.sold"])>0,180)
        screenshot("12-own-engine-car-sale")
        # Campaign is paid from the real company balance; normal calendar produces the report.
        click("Проекты",False)
        click("Открыть модель")
        click("Обслуживание автомобилей")
        text_node("Обслуживание автомобилей",False)
        click("Включить обслуживание")
        text_node("Включены в программу")
        text_node("Доверие к обслуживанию")
        screenshot("12-service-program")
        click("К модели",False)
        click("Рынки")
        # Section navigation remains stationary while the right-hand content scrolls.
        nav_before=bounds(text_node("Рынки",False))
        panel=find(lambda n:n.get("content-desc")=="Содержимое раздела","independent content pane",False)
        x1,y1,x2,y2=bounds(panel)
        x=(x1+x2)//2
        adb("shell","input","swipe",str(x),str(y1+(y2-y1)*3//4),str(x),str(y1+(y2-y1)//4),"450")
        time.sleep(.5)
        assert bounds(text_node("Рынки",False))==nav_before
        text_node("К списку проектов",False)
        screenshot("12a-fixed-navigation")
        click("Обзор",False)
        click("Рынки",False)
        click("Требования рынка")
        click("Подобрать улучшения: Семейные")
        text_node("Развитие под аудиторию",False)
        screenshot("12a-audience-development")
        click("Назад")
        click("К модели")
        click("Оптовые продажи модели")
        text_node("Доступно на центральном складе")
        text_node("Свободная потребность покупателя")
        text_node("Перепродано за прошлый месяц")
        screenshot("12b-wholesale-model")
        click("К модели",False)
        click("Маркетинг модели")
        text_node("Новая кампания")
        screenshot("13-marketing-setup")
        before=saved()
        click("Запустить кампанию",False)
        after=saved()
        assert after["marketing"]=="1" and after["ad.0.budget"]=="1000"
        assert int(after["cash"])==int(before["cash"])-1000 and after["ad.0.observed"]=="0"
        screenshot("14-marketing-started")
        click("История кампаний")
        text_node("История кампаний",False)
        screenshot("15-marketing-history")
        click("‹  Офис",False)
        state=wait_saved(lambda x:int(x.get("ad.0.observed","0"))>=1,120)
        assert int(state["ad.0.sales"])>=0 and int(state["ad.0.revenue"])>=0
        adb("shell","am","force-stop",PKG)
        start()
        click("Продолжить",False)
        assert int(saved()["ad.0.observed"])>=1
        click("Проекты",False)
        click("Открыть модель")
        click("Рынки")
        click("Маркетинг модели")
        click("История кампаний")
        text_node("Продано целевой аудитории")
        screenshot("16-marketing-restored")
        print("ANDROID_UI_MARKETING_PASS: campaign payment, ordinary calendar, report, restart",flush=True)
        print("ANDROID_UI_PASS: first car, family research, own engine development, installation, second launch and sale, marketing",flush=True)
        print("ANDROID_UI_JOURNEY_RESULT month="+state["month"]+" ownCarSold="+state["p.1.sold"]+" cash="+state["cash"],flush=True)
    except Exception:
        try:
            screenshot("FAIL")
            hierarchy()
        except Exception:
            pass
        raise
    finally:
        (OUT/"logcat.txt").write_text(adb("logcat","-d","-t","2000"),encoding="utf-8")
