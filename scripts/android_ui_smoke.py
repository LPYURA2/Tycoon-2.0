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

def find(predicate, description, scroll=True):
    # First inspect the current viewport, then scroll down and back up.
    for direction in ([0, 1, -1] if scroll else [0]):
        for _ in range(1 if direction == 0 else 6):
            tree = hierarchy()
            for node in tree.iter("node"):
                if predicate(node) and len(bounds(node)) == 4:
                    x1,y1,x2,y2 = bounds(node)
                    if x2>x1 and y2>y1:
                        return node
            if direction:
                window = tree.find("node")
                x1,y1,x2,y2 = bounds(window)
                x = (x1+x2)//2
                top, bottom = y1+(y2-y1)//4, y1+(y2-y1)*3//4
                a,b = (bottom,top) if direction==1 else (top,bottom)
                adb("shell","input","swipe",str(x),str(a),str(x),str(b),"450")
                time.sleep(.4)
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
        if any(n.get("text")=="Важные события" for n in tree.iter("node")):
            click("Закрыть",False)
        time.sleep(1)
    raise AssertionError("Expected campaign state not reached")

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
    text_node("К расчёту",False)
    text_node("Сохранить черновик",False)
    text_node("Инженерный режим",False)
    tap(find(lambda n:n.get("content-desc")=="Раздел: Двигатель","pinned engine category",False))
    text_node("Выберите готовую деталь")
    screenshot("03a-engine-category")
    click("Инженерный режим",False)
    text_node("Выберите готовую деталь")
    screenshot("03b-engine-expanded")
    click("Обычный режим",False)
    text_node("Выберите готовую деталь")
    tap(find(lambda n:n.get("content-desc")=="Раздел: Обзор","pinned overview category",False))
    text_node("Комплектация автомобиля",False)
    enter("SmokeCar")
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
    text_node("Цена продажи (USD)",False)
    text_node("Машин в месяц",False)
    text_node("Начать разработку",False)
    screenshot("05-project-calculation")
    click("Начать разработку",False)
    text_node("Управление моделью",False)
    state=saved()
    assert state["p.0.name"]=="SmokeCar" and state["products"]=="1" and state["vehicleDraft"]==""
    screenshot("06-prototype")
    adb("shell","input","keyevent","4")
    wait_saved(lambda s:int(s["p.0.stage"])>=1,110)
    click("Проекты",False)
    click("Выпустить")
    assert saved()["p.0.stage"]=="3"
    adb("shell","input","keyevent","4")
    wait_saved(lambda s:int(s["p.0.sold"])>0,80)
    screenshot("07-first-sale")
    print("ANDROID_UI_PASS: licence, constructor, persistent draft, prototype, launch and sale")
except Exception:
    try:
        screenshot("FAIL")
        hierarchy()
    except Exception:
        pass
    raise
finally:
    (OUT/"logcat.txt").write_text(adb("logcat","-d","-t","2000"),encoding="utf-8")
