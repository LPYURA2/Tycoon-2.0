"""Physical inputs, voluntary wholesale listings and recurring supply contracts."""
from dataclasses import dataclass, asdict
from design import Designs


def positive(n):
    if type(n) is not int or n <= 0:
        raise ValueError('Expected positive integer')
    return n


@dataclass
class Contract:
    seller: str
    buyer: str
    product: str
    quantity: int
    price: int
    periods: int
    proposer: str
    status: str = 'proposed'
    due: int = 0
    delivered: int = 0
    seller_misses: int = 0
    buyer_misses: int = 0


class Supply(Designs):
    def _init_supply(self):
        self.recipes, self.listings, self.policies = {}, {}, {}
        self.component_specs, self.designs = {}, {}
        self.contracts, self.internal_used, self.input_used = {}, {}, {}

    def recipe(self, product, inputs):
        if product not in self.lines or product in self.designs or not isinstance(inputs, dict):
            raise ValueError('Unknown line or invalid recipe')
        result = {}
        for market, quantity in inputs.items():
            if market not in self.markets or market == self.lines[product].market:
                raise ValueError('Invalid input market')
            result[market] = positive(quantity)
        self.recipes[product] = result

    def wholesale_listing(self, product, price=None):
        if product not in self.lines:
            raise ValueError('Unknown line')
        if price is None:
            self.listings.pop(product, None)
        else:
            self.listings[product] = positive(price)

    def sourcing_policy(self, buyer, market, max_price, min_quality=1):
        if buyer not in self.companies or (market not in self.markets and not (market.startswith('@') and market[1:] in self.component_specs)):
            raise ValueError('Unknown buyer or market')
        self.policies.setdefault(buyer, {})[market] = [positive(max_price), positive(min_quality)]

    def _matches(self, pid, market):
        return self.lines[pid].market == market if market in self.markets else market == "@" + pid

    def _sources(self, buyer, market):
        # Purchased stock first, then the company's own physical inventory.
        for pid, quantity in sorted(self.holdings.get(buyer, {}).items()):
            if quantity and self._matches(pid, market):
                yield pid, quantity, False
        for pid, line in sorted(self.lines.items()):
            if line.stock and self._matches(pid, market) and self.products[pid][0] == buyer:
                yield pid, line.stock, True

    def _input_capacity(self, buyer, product, planned):
        for market, quantity in self.recipes.get(product, {}).items():
            planned = min(planned, sum(n for _, n, _ in self._sources(buyer, market)) // quantity)
        return planned

    def _consume_inputs(self, buyer, product, units):
        for market, per_unit in self.recipes.get(product, {}).items():
            needed = per_unit * units
            for pid, available, own in list(self._sources(buyer, market)):
                n = min(needed, available)
                if own:
                    self.lines[pid].stock -= n
                    self.internal_used[pid] = self.internal_used.get(pid, 0) + n
                else:
                    self.holdings[buyer][pid] -= n
                    used = self.input_used.setdefault(buyer, {})
                    used[pid] = used.get(pid, 0) + n
                needed -= n
                if not needed: break
            if needed: raise RuntimeError('Input accounting inconsistency')

    def component_needs(self, buyer):
        required = {}
        capacity = self.plants.get(buyer, (0, 0))[0]
        for pid, line in sorted(self.lines.items()):
            if self.products[pid][0] != buyer: continue
            n = min(line.plan, capacity)
            capacity -= n
            for market, qty in self.recipes.get(pid, {}).items():
                required[market] = required.get(market, 0) + n * qty
        return {m: max(0, n - sum(q for _, q, _ in self._sources(buyer, m))) for m, n in required.items()}

    def _transfer_stock(self, seller, buyer, product, quantity, price):
        line, b, s = self.lines[product], self.companies[buyer], self.companies[seller]
        total = quantity * price
        if line.stock < quantity or b.cash < total:
            raise ValueError('Insufficient stock or funds')
        line.stock -= quantity; line.wholesale += quantity
        b.cash -= total; s.cash += total
        held = self.holdings.setdefault(buyer, {})
        held[product] = held.get(product, 0) + quantity
        self._account(buyer, 'purchases', total); self._account(seller, 'wholesale', total)
        self._note_sale(product)

    def propose_contract(self, cid, seller, buyer, product, quantity, price, periods, proposer):
        if (cid in self.contracts or seller == buyer or buyer not in self.companies
                or product not in self.lines or self.products[product][0] != seller
                or proposer not in (seller, buyer)):
            raise ValueError('Invalid contract')
        self.contracts[cid] = Contract(seller, buyer, product, positive(quantity), positive(price), positive(periods), proposer)
        self._record('contract_proposed', proposer, cid)

    def respond_contract(self, cid, party, accept):
        c = self.contracts[cid]
        if c.status != 'proposed' or party == c.proposer or party not in (c.buyer, c.seller) or type(accept) is not bool:
            raise ValueError('Invalid response')
        c.status = 'active' if accept else 'rejected'
        if accept: c.due = self.tick + 1
        self._record('contract_accepted' if accept else 'contract_rejected', party, cid)

    def _supplier_reliability(self, seller):
        delivered = sum(c.delivered for c in self.contracts.values() if c.seller == seller)
        missed = sum(c.seller_misses for c in self.contracts.values() if c.seller == seller)
        return (delivered + 1) * 100 // (delivered + missed + 1)

    def _supply_step(self):
        # Contract deliveries take priority over spot purchases, using available inventory.
        for cid, c in sorted(self.contracts.items()):
            if c.status != 'active' or c.due > self.tick: continue
            if self.lines[c.product].stock < c.quantity:
                c.seller_misses += 1
                self._record('contract_seller_missed', c.seller, cid)
            elif self.companies[c.buyer].cash < c.quantity * c.price:
                c.buyer_misses += 1
                self._record('contract_buyer_missed', c.buyer, cid)
            else:
                self._transfer_stock(c.seller, c.buyer, c.product, c.quantity, c.price)
                c.delivered += 1
                self._record('contract_delivery', c.seller, cid)
            c.due += 1
            if c.delivered + c.seller_misses + c.buyer_misses == c.periods:
                c.status = 'fulfilled' if c.delivered == c.periods else 'ended_with_misses'
                self._record('contract_ended', c.seller, cid)
        for buyer, policies in sorted(self.policies.items()):
            for market, needed in sorted(self.component_needs(buyer).items()):
                if not needed or market not in policies: continue
                max_price, min_quality = policies[market]
                candidates = [p for p, price in self.listings.items() if self.products[p][0] != buyer
                              and self._matches(p, market) and self.lines[p].quality >= min_quality and price <= max_price]
                candidates.sort(key=lambda p: (self.listings[p], -self._supplier_reliability(self.products[p][0]), -self.lines[p].quality, p))
                for p in candidates:
                    price = self.listings[p]
                    n = min(needed, self.lines[p].stock, max(0, self.companies[buyer].cash // price))
                    if n:
                        self._transfer_stock(self.products[p][0], buyer, p, n, price)
                        self._record('spot_purchase', buyer, p)
                        needed -= n
                    if not needed: break

    def _supply_snapshot(self):
        return {'recipes': self.recipes, 'listings': self.listings, 'policies': self.policies,
                'contracts': {k: asdict(v) for k, v in self.contracts.items()},
                'internal_used': self.internal_used, 'input_used': self.input_used,
                'component_specs': self.component_specs, 'designs': self.designs}

    def _restore_supply(self, data):
        for k in ('recipes', 'listings', 'policies', 'internal_used', 'input_used'):
            setattr(self, k, data[k])
        self.contracts = {k: Contract(**v) for k, v in data['contracts'].items()}
        self.component_specs = data.get('component_specs', {})
        self.designs = data.get('designs', {})
