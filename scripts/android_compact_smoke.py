"""Short separate Android compact-screen scenario; no injected world state."""
from android_ui_smoke import adb, start, screenshot, click, enter, text_node, find, tap, bounds, saved, hierarchy, OUT
import time

try:
    adb("shell","wm","size","720x1280")
    adb("shell","wm","density","240")
    adb("shell","pm","clear","org.tycoon2.automotive")
    start()
    screenshot("compact-01-menu")
    click("Новая игра",False)
    enter("CompactWorks")
    click("Создать компанию")
    click("Купить и открыть конструктор")
    text_node("Создание автомобиля",False)
    text_node("К расчёту",False)
    text_node("Сохранить черновик",False)
    preview=find(lambda n:n.get("content-desc")=="Автомобиль и характеристики","preview pane",False)
    original=bounds(preview)
    enter("CompactCar")
    tap(find(lambda n:n.get("content-desc")=="Раздел: Двигатель","engine category",False))
    text_node("Выберите готовую деталь")
    panel=find(lambda n:n.get("content-desc")=="Выбор и настройка комплектующих","configuration pane",False)
    x1,y1,x2,y2=bounds(panel)
    assert x2-x1>100 and y2-y1>120, bounds(panel)
    x=(x1+x2)//2
    adb("shell","input","swipe",str(x),str(y1+(y2-y1)*4//5),str(x),str(y1+(y2-y1)//5),"450")
    time.sleep(.5)
    assert bounds(find(lambda n:n.get("content-desc")=="Автомобиль и характеристики","stationary preview",False))==original
    text_node("К расчёту",False)
    screenshot("compact-02-designer")
    tap(find(lambda n:n.get("content-desc")=="Раздел: Обзор","overview category",False))
    text_node("Комплектация автомобиля",False)
    click("Сохранить черновик",False)
    assert "CompactCar" in saved()["vehicleDraft"] and saved()["products"]=="0"
    screenshot("compact-03-office")
    adb("shell","am","force-stop","org.tycoon2.automotive")
    start()
    click("Продолжить",False)
    click("Проекты",False)
    click("Продолжить черновик")
    text_node("CompactCar")
    click("К расчёту",False)
    text_node("Начать разработку",False)
    screenshot("compact-04-calculation")
    print("ANDROID_COMPACT_PASS: 1280x720 at 240dpi, independent panes, pinned actions and restored draft",flush=True)
except Exception:
    screenshot("compact-FAIL")
    hierarchy()
    raise
finally:
    (OUT/"compact-logcat.txt").write_text(adb("logcat","-d","-t","2000"),encoding="utf-8")
    adb("shell","am","force-stop","org.tycoon2.automotive")
    adb("shell","wm","size","810x1440")
    adb("shell","wm","density","160")
