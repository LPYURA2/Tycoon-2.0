"""Opt-in commercial AI and a public feed projected from actual world events."""
from copy import deepcopy


class Rivals:
    def _init_rivals(self):
        self.strategies, self.candidates, self.sales_samples = {}, {}, {}

    def strategy(self, company, profile, reserve=0):
        if company not in self.companies or not self.companies[company].autonomous:
            raise ValueError('Only autonomous companies may use a rival strategy')
        if profile not in ('value', 'premium') or type(reserve) is not int or reserve < 0:
            raise ValueError('Invalid strategy')
        self.strategies[company] = {'profile': profile, 'reserve': reserve}

    def rival_candidate(self, company, product, kind, parts, technology, market, assembly_cost, months, budget):
        if (company not in self.strategies or product in self.products or product in self.prototypes
                or product in self.candidates or product in self.ai_catalog or technology not in self.technologies
                or market not in self.markets or any(type(n) is not int or n < 1 for n in (months, budget))):
            raise ValueError('Invalid candidate')
        self.preview_design(company, kind, parts, assembly_cost)
        if any(self.lines[p].market == market for p in parts.values()):
            raise ValueError('Invalid component market')
        self.candidates[product] = dict(owner=company, kind=kind, parts=dict(parts), technology=technology,
            market=market, assembly_cost=assembly_cost, months=months, budget=budget)

    def _rival_cost(self, owner, parts, assembly):
        prices = {}
        for p in parts.values():
            if self.products[p][0] == owner:
                prices[p] = self.lines[p].cost
            elif p in self.listings:
                prices[p] = self.listings[p]
            else:
                return None, {}
        return assembly + sum(prices.values()), prices

    def _target_price(self, profile, reference, cost):
        return max(cost + max(1, cost//10), reference * (90 if profile == 'value' else 120)//100)

    def _rival_step(self):
        for cid, strategy in sorted(self.strategies.items()):
            company = self.companies[cid]
            cap, overhead = self.plants.get(cid, (0, 0))
            reserve = strategy['reserve']
            available = max(0, company.cash - reserve - overhead)
            profile = strategy['profile']
            # Ready projects are announced; launch on a later tick, never award first place here.
            for pid, p in sorted(self.prototypes.items()):
                if p['owner'] != cid: continue
                if p['stage'] == 'ready': self.announce_prototype(cid, pid)
                elif p['stage'] == 'announced': self.launch_prototype(cid, pid)
            remaining = cap
            for pid, d in sorted(self.designs.items()):
                if self.products[pid][0] != cid: continue
                l = self.lines[pid]
                if not l.retail: continue
                demand, ref = self.markets[l.market]
                cost, prices = self._rival_cost(cid, d['parts'], l.cost)
                sold = l.sold - self.sales_samples.get(pid, l.sold)
                target = max(1, sold + max(1, sold//5)) if pid in self.sales_samples else l.plan
                if sold == 0 and l.stock: target = 0
                price = l.price
                plan = 0
                if cost is not None and demand:
                    desired = self._target_price(profile, ref, cost)
                    if pid in self.sales_samples and l.stock > sold:
                        desired = max(cost + 1, desired * 9//10)
                    step = max(1, price//10)
                    price += max(-step, min(step, desired-price))
                    if cost < price <= 2*ref:
                        plan = min(remaining, available//cost, max(0, min(demand,target)-l.stock))
                        for p, limit in prices.items():
                            if self.products[p][0] != cid: self.sourcing_policy(cid, '@'+p, limit)
                        remaining -= plan; available -= plan*cost
                if price != l.price or plan != l.plan:
                    self.configure(pid, l.market, price, l.cost, l.quality, plan, l.retail)
                self.sales_samples[pid] = l.sold
            if not remaining or any(p['owner']==cid and p['stage']!='launched' for p in self.prototypes.values()): continue
            choices = []
            for pid, p in sorted(self.candidates.items()):
                if p['owner']!=cid or pid in self.products or pid in self.prototypes or p['technology'] not in company.knowledge: continue
                demand, ref = self.markets[p['market']]
                cost, _ = self._rival_cost(cid,p['parts'],p['assembly_cost'])
                if cost is None or not demand: continue
                price = self._target_price(profile,ref,cost)
                plan = min(remaining, demand, (max(0,available-p['budget']))//cost)
                if plan and price <= 2*ref:
                    choices.append(((price-cost)*plan, pid, p, price, plan))
            if choices:
                _, pid, p, price, plan = max(choices, key=lambda x:(x[0],x[1]))
                self.start_prototype(cid,pid,p['kind'],p['parts'],p['technology'],p['market'],price,p['assembly_cost'],plan,p['months'],p['budget'])

    def public_feed(self, limit=30, before=None):
        if type(limit) is not int or limit < 1 or (before is not None and (type(before) is not int or before < 0)):
            raise ValueError('Invalid feed pagination')
        end = len(self.history) if before is None else min(before,len(self.history))
        items = []
        for i in range(end-1,-1,-1):
            e = self.history[i]
            important = e.kind == 'commercial' and e.first
            if e.kind == 'commercial':
                title = f'{e.company}: '+('первое коммерческое внедрение' if e.first else 'коммерческое внедрение')+f' — {e.subject}'
            elif e.kind == 'product_announced': title = f'{e.company} анонсирует {e.subject}'
            elif e.kind == 'first_sale': title = f'{e.subject}: состоялась первая продажа'
            elif e.kind == 'review_published': title = f'Опубликована оценка {e.subject}'
            else: continue  # no private research, supplier problems or confidential contracts
            items.append(dict(id=i, year=e.year, month=e.month, company=e.company, subject=e.subject,
                              kind=e.kind, important=important, title=title))
            if len(items) == limit: break
        return items

    def _rivals_snapshot(self):
        return deepcopy(dict(strategies=self.strategies,candidates=self.candidates,sales_samples=self.sales_samples))

    def _restore_rivals(self, d):
        self.strategies, self.candidates, self.sales_samples = d['strategies'],d['candidates'],d['sales_samples']
