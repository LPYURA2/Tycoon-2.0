"""Kivy Android UI. Original low-poly office and ordinary game menus."""
from pathlib import Path
from kivy.app import App
from kivy.clock import Clock
from kivy.graphics import Color, Mesh, Rectangle
from kivy.metrics import dp
from kivy.uix.boxlayout import BoxLayout
from kivy.uix.button import Button
from kivy.uix.label import Label
from kivy.uix.popup import Popup
from kivy.uix.scrollview import ScrollView
from kivy.uix.spinner import Spinner
from kivy.uix.textinput import TextInput
from kivy.uix.widget import Widget
from game_session import Session, EDITIONS, TECH
try:
    from edition import EDITION
except ImportError:
    EDITION = 'automotive'

NAMES = {'car':'Автомобиль','phone':'Смартфон','console':'Консоль'}
TITLE = 'Automotive Empire' if EDITION=='automotive' else 'Technology Empire'

class Office(Widget):
    def __init__(self, **kw):
        super().__init__(**kw); self.bind(pos=self.draw,size=self.draw)
    def draw(self,*_):
        self.canvas.clear()
        scale=min(self.width/16,self.height/11); ox=self.center_x-8*scale; oy=self.center_y-5.5*scale
        def point(x,y,z=0): return (ox+(8+(x-y)*.85)*scale,oy+(2+(x+y)*.43+z)*scale)
        def poly(points,rgb):
            v=[]
            for x,y,z in points: v.extend((*point(x,y,z),0,0))
            Color(*rgb); Mesh(vertices=v,indices=list(range(len(points))),mode='triangle_fan')
        def block(x,y,z,a,b,h,c):
            poly([(x,y,z),(x+a,y,z),(x+a,y,z+h),(x,y,z+h)],tuple(t*.78 for t in c))
            poly([(x,y,z),(x,y+b,z),(x,y+b,z+h),(x,y,z+h)],tuple(t*.60 for t in c))
            poly([(x,y,z+h),(x+a,y,z+h),(x+a,y+b,z+h),(x,y+b,z+h)],c)
        with self.canvas:
            Color(.17,.36,.48); Rectangle(pos=self.pos,size=self.size)
            block(0,0,-.3,8,8,.3,(.72,.67,.57))
            block(0,7.8,0,8,.2,2.7,(.78,.82,.83)); block(7.8,0,0,.2,8,2.7,(.64,.72,.76))
            for x in (1,3.3,5.6): block(x,7.62,1.1,1.6,.18,1.1,(.47,.74,.85))
            for x,y in ((1.2,5),(4.5,5),(1.2,2),(4.5,2)):
                block(x,y,0,1.7,.8,.65,(.62,.45,.28)); block(x+.5,y+.2,.65,.6,.18,.45,(.24,.34,.39))
                block(x+.5,y-.6,0,.6,.5,.5,(.19,.25,.30))
            block(6.7,6.6,0,.7,.7,.5,(.38,.29,.21)); block(6.8,6.7,.5,.5,.5,.7,(.26,.55,.31))

class TycoonApp(App):
    def build(self):
        self.title=TITLE; self.session=Session(EDITION,Path(self.user_data_dir)/'world.json')
        self.root_box=BoxLayout(orientation='vertical',padding=dp(8),spacing=dp(5))
        self.speed=0; self.elapsed=0; self.modal=None; self.in_office=False
        self.month_seconds=6; self.config.setdefaults('game', {'month_seconds':'6'})
        self.month_seconds=self.config.getint('game','month_seconds') if self.config.getint('game','month_seconds') in (3,6,12) else 6
        Clock.schedule_interval(self.tick,.25); self.menu(); return self.root_box
    def button(self,text,fn):
        b=Button(text=text,size_hint_y=None,height=dp(46),background_normal='',background_color=(.18,.39,.52,1)); b.bind(on_release=lambda *_:self.safe(fn)); return b
    def label(self,text='',**kw): return Label(text=text,**kw)
    def safe(self,fn):
        try: fn()
        except (ValueError,KeyError,OSError) as exc: self.dialog('Не удалось выполнить',lambda b:self.line(b,str(exc)))
    def menu(self):
        self.speed=0; self.in_office=False; r=self.root_box; r.clear_widgets()
        r.add_widget(self.label(TITLE,font_size='30sp')); r.add_widget(Office())
        r.add_widget(self.button('Новая игра',self.new_dialog)); b=self.button('Продолжить',self.resume_game); b.disabled=not self.session.path.exists(); r.add_widget(b)
        r.add_widget(self.button('Настройки',self.settings))
    def dialog(self,title,fill):
        if self.modal: self.modal.dismiss()
        box=BoxLayout(orientation='vertical',spacing=dp(5),padding=dp(8)); scroll=ScrollView()
        content=BoxLayout(orientation='vertical',size_hint_y=None,spacing=dp(5)); content.bind(minimum_height=content.setter('height'))
        fill(content); scroll.add_widget(content); box.add_widget(scroll)
        p=Popup(title=title,content=box,size_hint=(.9,.94),auto_dismiss=False); self.modal=p
        p.bind(on_dismiss=lambda *_:setattr(self,'modal',None)); box.add_widget(self.button('Закрыть',p.dismiss)); p.open()
    def line(self,b,text):
        l=self.label(text,size_hint_y=None,height=dp(36),halign='left',valign='middle'); l.bind(width=lambda w,v:setattr(w,'text_size',(v,None))); b.add_widget(l)
    def field(self,b,hint,value=''):
        t=TextInput(text=value,hint_text=hint,multiline=False,size_hint_y=None,height=dp(44)); b.add_widget(t); return t
    def new_dialog(self):
        def fill(b):
            self.line(b,'Новая игра заменит прежнее сохранение.'); n=self.field(b,'Название компании')
            b.add_widget(self.button('Создать компанию',lambda:self.enter_new(n.text)))
        self.dialog('Новая игра',fill)
    def enter_new(self,name): self.session.new(name); self.modal.dismiss(); self.office()
    def resume_game(self): self.session.load(); self.office()
    def settings(self):
        def fill(b):
            self.line(b,'Длительность месяца при обычной скорости');
            for sec in (3,6,12): b.add_widget(self.button(f'{sec} сек.',lambda n=sec:self.set_month_seconds(n)))
        self.dialog('Настройки',fill)
    def set_month_seconds(self,n):
        self.month_seconds=n; self.config.set('game','month_seconds',str(n)); self.config.write(); self.modal.dismiss()
    def office(self):
        self.in_office=True; r=self.root_box; r.clear_widgets(); top=BoxLayout(size_hint_y=None,height=dp(48),spacing=dp(4))
        self.budget=self.label(); self.date=self.label(); top.add_widget(self.budget); top.add_widget(self.date); top.add_widget(self.button('Меню',self.leave)); r.add_widget(top)
        self.headline=self.label(size_hint_y=None,height=dp(36),shorten=True,shorten_from='right'); self.headline.bind(width=lambda w,v:setattr(w,'text_size',(v,None))); r.add_widget(self.headline)
        mid=BoxLayout(); self.sales_label=self.label(size_hint_x=.28,halign='left',valign='top'); self.sales_label.bind(size=lambda w,v:setattr(w,'text_size',v)); mid.add_widget(self.sales_label); mid.add_widget(Office()); r.add_widget(mid)
        time=BoxLayout(size_hint_y=None,height=dp(46),spacing=dp(4))
        for title,speed in [('Пауза',0),('▶',1),('▶▶',3)]: time.add_widget(self.button(title,lambda s=speed:self.set_speed(s)))
        time.add_widget(self.button('+ месяц',self.advance)); r.add_widget(time)
        nav=BoxLayout(size_hint_y=None,height=dp(48),spacing=dp(4))
        for title,fn in [('Продукты',self.products),('НИОКР',self.research),('Завод',self.factory),('Рынок',self.market),('Новости',self.news)]: nav.add_widget(self.button(title,fn))
        r.add_widget(nav); self.refresh()
    def leave(self): self.session.save(); self.menu()
    def set_speed(self,n): self.speed=n; self.elapsed=0
    def tick(self,dt):
        if self.in_office and self.speed and not self.modal:
            self.elapsed+=dt*self.speed
            if self.elapsed>=self.month_seconds: self.elapsed=0; self.safe(self.advance)
    def advance(self):
        news=self.session.advance(); self.refresh()
        if news: self.dialog('Важные события',lambda b:[self.line(b,e['title']) for e in news])
    def refresh(self):
        if not self.in_office:return
        w=self.session.world; self.budget.text=f'{self.session.owner}\n$ {w.companies[self.session.owner].cash:,}'; self.date.text=f'{w.month:02d}.{w.year}'
        feed=w.public_feed(1); self.headline.text=feed[0]['title'] if feed else 'Нет новых сообщений'
        self.sales_label.text='Продажи за всё время\n\n'+'\n'.join(f'{p.split(" / ")[-1]}: {sold}' for p,sold,*_ in self.session.sales()[:8])
    def action(self,fn): fn(); self.refresh(); self.modal.dismiss()
    def research(self):
        def fill(b):
            w=self.session.world; owner=self.session.owner; p=w.projects.get((owner,TECH)); text='Освоено' if TECH in w.companies[owner].knowledge else f'Осталось {p.due-w.tick} мес.' if p else 'Интеграция: $500 / 2 мес.'
            self.line(b,text); bt=self.button('Исследовать',lambda:self.action(self.session.research)); bt.disabled=bool(p or TECH in w.companies[owner].knowledge); b.add_widget(bt)
        self.dialog('Исследования',fill)
    def products(self):
        def fill(b):
            for kind in EDITIONS[EDITION]: b.add_widget(self.button('Создать: '+NAMES[kind],lambda k=kind:self.designer(k)))
            for pid,p in self.session.world.prototypes.items():
                if p['owner']!=self.session.owner:continue
                self.line(b,pid+' — '+{'prototype':'разработка','ready':'готов','announced':'анонсирован','launched':'выпущен'}[p['stage']])
                if p['stage'] in ('ready','announced'): b.add_widget(self.button('Анонс' if p['stage']=='ready' else 'Выпустить',lambda x=pid:self.action(lambda:self.session.progress(x))))
        self.dialog('Продукты',fill)
    def designer(self,kind):
        def fill(b):
            n=self.field(b,'Название модели'); p=self.field(b,'Цена','220'); q=self.field(b,'Штук в месяц','10'); fields={}
            for role,choices in self.session.parts(kind).items():
                self.line(b,role); sp=Spinner(text=choices[0],values=choices,size_hint_y=None,height=dp(44)); fields[role]=sp; b.add_widget(sp)
            status=self.label(size_hint_y=None,height=dp(64)); b.add_widget(status)
            def parts():return {r:s.text for r,s in fields.items()}
            def preview(*_):
                d=self.session.preview(kind,parts()); status.text=f'Себестоимость ~USD {d["estimated_unit_cost"]} / качество {d["quality"]}\nПроизводительность {d["performance"]} / бюджет проекта $500'
            for sp in fields.values():sp.bind(text=preview)
            preview(); b.add_widget(self.button('Начать разработку',lambda:self.action(lambda:self.session.project(n.text,kind,parts(),int(p.text),int(q.text)))))
        self.dialog(NAMES[kind],fill)
    def factory(self):
        def fill(b):
            self.line(b,'Мощность: 40 единиц за месяц (общая)')
            for pid,sold,stock,price,plan in self.session.sales():
                self.line(b,f'{pid}: продано {sold}, на складе {stock}'); p=self.field(b,'Цена',str(price)); q=self.field(b,'План',str(plan)); b.add_widget(self.button('Изменить',lambda x=pid,a=p,c=q:self.action(lambda:self.session.configure(x,int(a.text),int(c.text)))))
        self.dialog('Производство',fill)
    def market(self):
        self.dialog('Поставщики',lambda b:[self.line(b,f'{p}: USD {price} • на складе {self.session.world.lines[p].stock}') for p,price in sorted(self.session.world.listings.items())])
    def news(self):
        def fill(b):
            for e in self.session.world.public_feed(50):self.line(b,f'{e["month"]:02d}.{e["year"]} — {e["title"]}')
            for pid,reviews in self.session.world.reviews.items():
                self.line(b,pid); self.line(b,reviews[-1]['text']['value']); self.line(b,reviews[-1]['text']['enthusiast'])
        self.dialog('Новости и оценки',fill)
    def on_pause(self): self.speed=0; self.session.save(); return True
    def on_stop(self): self.session.save()

if __name__=='__main__': TycoonApp().run()
