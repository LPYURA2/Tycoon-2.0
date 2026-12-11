"""Integer-money economic prototype. All quantities are whole units."""
from dataclasses import dataclass, asdict
from supply import Supply


def integer(value, minimum=0):
    if type(value) is not int or value < minimum:
        raise ValueError('Invalid economic quantity')
    return value

@dataclass
class Line:
    market: str
    price: int
    cost: int
    quality: int
    plan: int
    retail: bool = True
    stock: int = 0
    produced: int = 0
    sold: int = 0
    wholesale: int = 0

@dataclass
class Offer:
    seller: str
    buyer: str
    product: str
    quantity: int
    price: int
    status: str = 'open'

class Economy(Supply):
    def _init_economy(self):
        self.markets, self.plants, self.lines = {}, {}, {}
        self.needs, self.holdings, self.offers, self.accounts = {}, {}, {}, {}
        self.ai_catalog = {}
        self._init_supply()

    def market(self, name, demand, reference_price):
        if name.startswith("@") and name not in self.markets: raise ValueError("Reserved component selector")
        self.markets[name] = (integer(demand), integer(reference_price, 1))

    def plant(self, company, capacity, overhead=0):
        if company not in self.companies: raise ValueError('Unknown company')
        self.plants[company] = (integer(capacity), integer(overhead))

    def configure(self, product, market, price, cost, quality, plan, retail=True):
        if product not in self.products or market not in self.markets:
            raise ValueError('Unknown product or market')
        if type(retail) is not bool: raise ValueError('Invalid channel')
        if product in self.designs and (cost != self.designs[product]["assembly_cost"] or quality != self.designs[product]["quality"]):
            raise ValueError("Released design specifications are immutable")
        line = Line(market, integer(price,1), integer(cost,1), integer(quality,1), integer(plan), retail)
        if product in self.lines:
            old = self.lines[product]
            if old.market != market: raise ValueError('Product market is immutable')
            for k in ('stock','produced','sold','wholesale'): setattr(line,k,getattr(old,k))
        self.lines[product] = line

    def procurement(self, buyer, market, quantity, max_price):
        if buyer not in self.companies or market not in self.markets: raise ValueError('Unknown buyer or market')
        self.needs.setdefault(buyer,{})[market] = [integer(quantity),integer(max_price,1)]

    def _account(self, company, key, amount):
        a = self.accounts.setdefault(company, {'retail':0,'wholesale':0,'production':0,'overhead':0,'purchases':0})
        a[key] += amount

    def offer(self, id, seller, buyer, product, quantity, price):
        if id in self.offers or seller == buyer or buyer not in self.companies or product not in self.lines or self.products[product][0] != seller:
            raise ValueError('Invalid offer')
        self.offers[id] = Offer(seller,buyer,product,integer(quantity,1),integer(price,1))
        self._record('offer_created',seller,id)

    def accept_offer(self, id, buyer):
        o = self.offers[id]
        if o.status != 'open' or o.buyer != buyer: raise ValueError('Offer unavailable')
        l = self.lines[o.product]; b = self.companies[buyer]; s = self.companies[o.seller]
        total = o.quantity * o.price
        if l.stock < o.quantity or b.cash < total: raise ValueError('Insufficient stock or funds')
        l.stock -= o.quantity; l.wholesale += o.quantity
        b.cash -= total; s.cash += total
        h = self.holdings.setdefault(buyer,{})
        h[o.product] = h.get(o.product,0) + o.quantity
        self._account(buyer,'purchases',total); self._account(o.seller,'wholesale',total)
        self._note_sale(o.product)
        o.status = 'accepted'
        self._record('wholesale_sale',o.seller,id)

    def reject_offer(self,id,buyer):
        o = self.offers[id]
        if o.status != 'open' or o.buyer != buyer: raise ValueError('Offer unavailable')
        o.status = 'rejected'; self._record('offer_rejected',buyer,id)

    def ai_product(self, company, product, technologies, market, price, cost, quality, plan, retail=True):
        if company not in self.companies or not self.companies[company].autonomous or market not in self.markets or product in self.products or product in self.ai_catalog or product in self.prototypes:
            raise ValueError('Invalid candidate')
        if type(retail) is not bool: raise ValueError('Invalid channel')
        technologies = list(technologies)
        if not technologies or not set(technologies) <= self.technologies.keys(): raise ValueError('Unknown technology')
        self.ai_catalog[product] = [company,technologies,market,integer(price,1),integer(cost,1),integer(quality,1),integer(plan),retail]

    def _economic_step(self):
        # Candidates are scenario data, not a fully generative design AI.
        for pid,args in sorted(self.ai_catalog.items()):
            c,tech,market,price,cost,q,plan,retail = args
            if pid not in self.products and set(tech) <= self.companies[c].knowledge and self.companies[c].cash >= cost and self.plants.get(c,(0,0))[0] > 0:
                self.release(c,pid,tech,defer_commercial=True); self.configure(pid,market,price,cost,q,plan,retail)
        self._supply_step()
        remaining = {}
        for cid,(cap,overhead) in sorted(self.plants.items()):
            c = self.companies[cid]
            # Unpaid overhead halts plant; no automatic debt in this prototype.
            if c.cash < overhead:
                remaining[cid] = 0; continue
            c.cash -= overhead; self._account(cid,'overhead',overhead); remaining[cid] = cap
        for pid,l in sorted(self.lines.items()):
            cid = self.products[pid][0]; c = self.companies[cid]
            n = min(l.plan,remaining.get(cid,0),max(0,c.cash//l.cost))
            n = self._input_capacity(cid, pid, n)
            if n:
                self._consume_inputs(cid, pid, n)
                remaining[cid] -= n; c.cash -= n*l.cost; l.stock += n; l.produced += n
                self._account(cid,'production',n*l.cost)
        # AI buyers consider actual stated needs and inventory acquired previously.
        for oid,o in sorted(self.offers.items()):
            if o.status != 'open' or not self.companies[o.buyer].autonomous: continue
            l = self.lines[o.product]; need = self.needs.get(o.buyer,{}).get(l.market)
            if not need: continue
            held = sum(n for p,n in self.holdings.get(o.buyer,{}).items() if self.lines[p].market == l.market)
            if o.price <= need[1] and o.quantity <= max(0,need[0]-held):
                try: self.accept_offer(oid,o.buyer)
                except ValueError: pass
        # Retail market is finite. Allocate by relative attractiveness, redistribute unused shares.
        for market,(demand,ref) in sorted(self.markets.items()):
            pool = {p:l for p,l in self.lines.items() if l.market == market and l.retail and l.stock and l.price <= ref*2}
            while demand and pool:
                weights = {p:self._retail_weight(p,ref) for p in pool}
                total = sum(weights.values()); initial = demand
                for p in sorted(pool,key=lambda p:(-weights[p],p)):
                    l=pool[p]; n=min(l.stock,demand,max(1,initial*weights[p]//total))
                    if not n: continue
                    l.stock -= n; l.sold += n; demand -= n
                    c=self.products[p][0]; self.companies[c].cash += n*l.price; self._account(c,'retail',n*l.price)
                    self._note_sale(p)
                pool={p:l for p,l in pool.items() if l.stock}

    def _economy_snapshot(self):
        return {'markets':self.markets,'plants':self.plants,'lines':{k:asdict(v) for k,v in self.lines.items()},'needs':self.needs,'holdings':self.holdings,'offers':{k:asdict(v) for k,v in self.offers.items()},'accounts':self.accounts,'ai_catalog':self.ai_catalog, 'supply':self._supply_snapshot()}

    def _restore_economy(self,d):
        self.markets={k:tuple(v) for k,v in d['markets'].items()}; self.plants={k:tuple(v) for k,v in d['plants'].items()}
        self.lines={k:Line(**v) for k,v in d['lines'].items()}; self.offers={k:Offer(**v) for k,v in d['offers'].items()}
        for k in ('needs','holdings','accounts','ai_catalog'): setattr(self,k,d[k])
        if 'supply' in d: self._restore_supply(d['supply'])
