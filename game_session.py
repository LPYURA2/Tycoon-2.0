"""Android vertical slice. Uses Core 0.7 directly; no parallel simulation."""
from pathlib import Path
from core import World, Company, Technology, Event
from design import SCHEMAS

EDITIONS = {'automotive': ('car',), 'technology': ('phone', 'console')}
SUPPLIER = 'Atlas Components'
RIVAL = 'Northstar Industries'
TECH = 'integration'


def new_world(edition, name):
    if edition not in EDITIONS or not isinstance(name, str):
        raise ValueError('Invalid edition or company')
    name = name.strip()
    if not name or len(name) > 32 or name.casefold() in {SUPPLIER.casefold(), RIVAL.casefold()}:
        raise ValueError('Введите другое название компании')
    kinds = EDITIONS[edition]
    w = World(2000, [Technology('base', 1900), Technology(TECH, 1990, ('base',), 500, 2)],
              [Company(name, 40000, {'base'}), Company(SUPPLIER, 1000000, {'base'}, True),
               Company(RIVAL, 40000, {'base', TECH}, True)],
              [Event(1990, 'research', 'История отрасли', 'base'), Event(1991, 'commercial', 'История отрасли', 'base')])
    roles = sorted({r for kind in kinds for r in SCHEMAS[kind]})
    w.plant(SUPPLIER, len(roles)*200, 30)
    w.plant(name, 40, 50); w.plant(RIVAL, 40, 50)
    for role in roles:
        w.market(role, 0, 40)
        for model, cost, price, quality, performance in [('Standard', 10, 25, 65, 75), ('Pro', 20, 45, 85, 110)]:
            pid = role + ' ' + model
            w.release(SUPPLIER, pid, ['base']); w.configure(pid, role, price, cost, quality, 100, False)
            w.component_spec(SUPPLIER, pid, role, 'A', performance, 100 if model=='Standard' else 75)
            w.wholesale_listing(pid, price)
    w.strategy(RIVAL, 'premium', 5000)
    for kind in kinds:
        w.market(kind, 60, 220 if kind=='car' else 250)
        w.rival_candidate(RIVAL, 'Northstar '+kind, kind, {r:r+' Pro' for r in SCHEMAS[kind]}, TECH, kind, 15, 2, 500)
    return w, name


class Session:
    def __init__(self, edition, path):
        if edition not in EDITIONS: raise ValueError('Invalid edition')
        self.edition, self.path = edition, Path(path)
        self.world = self.owner = None
        self.cursor = 0

    def new(self, name):
        self.world, self.owner = new_world(self.edition, name)
        self.cursor = len(self.world.history)
        self.save()

    def load(self):
        w = World.load(self.path)
        players = [c.id for c in w.companies.values() if not c.autonomous]
        if len(players) != 1 or set(w.markets).intersection(SCHEMAS) != set(EDITIONS[self.edition]):
            raise ValueError('Save belongs to another edition')
        self.world, self.owner = w, players[0]
        self.cursor = len(w.history)

    def save(self):
        if self.world is not None:
            self.path.parent.mkdir(parents=True, exist_ok=True)
            self.world.save(self.path)

    def research(self):
        self.world.research(self.owner, TECH); self.save()

    def parts(self, kind):
        if kind not in EDITIONS[self.edition]: raise ValueError('Wrong edition')
        return {r:sorted(p for p,s in self.world.component_specs.items() if s['role']==r) for r in SCHEMAS[kind]}

    def preview(self, kind, parts):
        if kind not in EDITIONS[self.edition]: raise ValueError('Wrong edition')
        return self.world.preview_design(self.owner, kind, parts, 15)

    def project(self, name, kind, parts, price, quantity):
        name = name.strip()
        if not name or len(name)>40 or not 1<=quantity<=40: raise ValueError('Неверное имя или объём (1–40)')
        self.preview(kind, parts)
        pid = self.owner + ' / ' + name
        self.world.start_prototype(self.owner, pid, kind, parts, TECH, kind, price, 15, quantity, 2, 500)
        self.save(); return pid

    def progress(self, pid):
        p = self.world.prototypes[pid]
        if p['owner'] != self.owner: raise ValueError('Not your project')
        if p['stage']=='ready': self.world.announce_prototype(self.owner,pid)
        elif p['stage']=='announced':
            self.world.launch_prototype(self.owner,pid)
            for part in p['parts'].values(): self.world.sourcing_policy(self.owner,'@'+part,self.world.listings[part])
        else: raise ValueError('Project is not ready')
        self.save()

    def configure(self, pid, price, plan):
        if self.world.products[pid][0]!=self.owner or not 0<=plan<=40: raise ValueError('Invalid plan')
        l = self.world.lines[pid]
        self.world.configure(pid,l.market,price,l.cost,l.quality,plan,l.retail); self.save()

    def advance(self):
        self.world.advance_months(); self.save()
        items = [e for e in self.world.public_feed(len(self.world.history) or 1) if e['id']>=self.cursor]
        self.cursor = len(self.world.history)
        return [e for e in reversed(items) if e['important']]

    def sales(self):
        return [(p,l.sold,l.stock,l.price,l.plan) for p,l in sorted(self.world.lines.items()) if self.world.products[p][0]==self.owner]
