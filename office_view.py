"""Replaceable office artwork; fallback geometry is only a placeholder."""
from kivy.core.image import Image as CoreImage
from kivy.graphics import Color, Mesh, Rectangle
from kivy.uix.widget import Widget
from ui_theme import office_image

class Office(Widget):
    def __init__(self, edition, theme, **kw):
        super().__init__(**kw); self.theme=theme
        path=office_image(edition); self.texture=CoreImage(str(path)).texture if path else None
        self.bind(pos=self.draw,size=self.draw)
    def draw(self,*_):
        self.canvas.clear()
        if self.texture and self.width > 0 and self.height > 0:
            ratio=min(self.width/self.texture.width,self.height/self.texture.height)
            w,h=self.texture.width*ratio,self.texture.height*ratio
            with self.canvas:
                Color(*self.theme['office_background']); Rectangle(pos=self.pos,size=self.size)
                Color(1,1,1,1); Rectangle(texture=self.texture,pos=(self.center_x-w/2,self.center_y-h/2),size=(w,h))
            return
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
            Color(*self.theme['office_background']); Rectangle(pos=self.pos,size=self.size)
            block(0,0,-.3,8,8,.3,(.72,.67,.57))
            block(0,7.8,0,8,.2,2.7,(.78,.82,.83)); block(7.8,0,0,.2,8,2.7,(.64,.72,.76))
            for x in (1,3.3,5.6): block(x,7.62,1.1,1.6,.18,1.1,(.47,.74,.85))
            for x,y in ((1.2,5),(4.5,5),(1.2,2),(4.5,2)):
                block(x,y,0,1.7,.8,.65,(.62,.45,.28)); block(x+.5,y+.2,.65,.6,.18,.45,(.24,.34,.39))
                block(x+.5,y-.6,0,.6,.5,.5,(.19,.25,.30))
            block(6.7,6.6,0,.7,.7,.5,(.38,.29,.21)); block(6.8,6.7,.5,.5,.5,.7,(.26,.55,.31))

