"""Product development, verified adoption and editorial market reactions."""
from copy import deepcopy


class Lifecycle:
    def _init_lifecycle(self):
        self.prototypes, self.adoption, self.reviews = {}, {}, {}

    def start_prototype(self, owner, product, kind, parts, technology, market, price, assembly_cost, plan, months, budget):
        self._validate_design_launch(owner, product, kind, parts, technology, market, price, assembly_cost, plan)
        if product in self.prototypes or type(months) is not int or months < 1 or type(budget) is not int or budget < 1:
            raise ValueError('Invalid or duplicate prototype')
        c = self.companies[owner]
        if c.cash < budget: raise ValueError('Insufficient prototype funds')
        c.cash -= budget
        self.prototypes[product] = dict(owner=owner, kind=kind, parts=dict(parts), technology=technology,
            market=market, price=price, assembly_cost=assembly_cost, plan=plan, stage='prototype', due=self.tick+months, budget=budget)
        self._record('prototype_started', owner, product)

    def _prototype_step(self):
        for pid, p in sorted(self.prototypes.items()):
            if p['stage'] == 'prototype' and p['due'] <= self.tick:
                p['stage'] = 'ready'; self._record('prototype_ready', p['owner'], pid)

    def announce_prototype(self, owner, product):
        p = self.prototypes[product]
        if p['owner'] != owner or p['stage'] != 'ready': raise ValueError('Prototype not ready')
        p['stage'] = 'announced'; self._record('product_announced', owner, product)

    def launch_prototype(self, owner, product):
        p = self.prototypes[product]
        if p['owner'] != owner or p['stage'] != 'announced': raise ValueError('Prototype not announced')
        return self.launch_design(owner, product, *(p[k] for k in ('kind','parts','technology','market','price','assembly_cost','plan')))

    def _note_sale(self, product):
        if product not in self.adoption or self.adoption[product] is not None: return
        self.adoption[product] = self.tick
        owner, _, tech = self.products[product]
        self._record('first_sale', owner, product)
        for t in tech: self._record('commercial', owner, t)

    def _review_step(self):
        for pid, d in sorted(self.designs.items()):
            line = self.lines[pid]
            if not line.sold: continue  # no invented consumer reception before retail sales
            peers = [self.designs[p]['performance'] for p,l in self.lines.items()
                     if p in self.designs and l.market == line.market and l.sold and l.retail and (l.stock or l.plan)]
            reference = self.markets[line.market][1]
            benchmark = max(peers, default=d['performance'])
            facts = [line.price, reference, d['quality'], d['performance'], benchmark, d['efficiency']]
            previous = self.reviews.get(pid, [])
            if previous and (previous[-1]['facts'] == facts or self.tick - previous[-1]['tick'] < 3): continue
            value = max(0, min(100, 100*reference//line.price))
            speed = min(100, 100*d['performance']//benchmark)
            quality = min(100, d['quality'])
            scores = {'value': (5*value+3*quality+2*speed)//10,
                      'enthusiast': (2*value+2*quality+6*speed)//10}
            price_note = 'цена не выше ориентира рынка' if line.price <= reference else 'цена выше ориентира рынка'
            speed_note = 'на уровне наиболее производительных моделей' if d['performance'] >= benchmark else 'уступает наиболее производительной модели'
            text = {'value': f'Для экономных покупателей: {price_note}; качество {d["quality"]}.',
                    'enthusiast': f'Для энтузиастов: {speed_note}; производительность {d["performance"]}.'}
            self.reviews.setdefault(pid, []).append(dict(tick=self.tick, facts=facts, scores=scores, text=text))
            self._record('review_published', self.products[pid][0], pid)

    def _retail_weight(self, pid, ref):
        line = self.lines[pid]
        score = 100
        if self.reviews.get(pid):
            values = self.reviews[pid][-1]['scores'].values()
            score = 80 + sum(values)//5  # bounded 80–120%; previous reviews, not future sales
        return max(1, line.quality*ref*score//(100*line.price))

    def _life_snapshot(self):
        return deepcopy(dict(prototypes=self.prototypes, adoption=self.adoption, reviews=self.reviews))

    def _restore_life(self, d):
        self.prototypes, self.adoption, self.reviews = d['prototypes'], d['adoption'], d['reviews']
