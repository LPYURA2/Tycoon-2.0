"""Data-driven product design prototype. Metrics are game units, not engineering predictions."""
from copy import deepcopy

# role: (category of component, compatibility pair is checked below)
SCHEMAS = {
    'car': ('platform', 'engine', 'transmission'),
    'phone': ('board', 'processor', 'display', 'battery'),
    'console': ('board', 'processor', 'memory', 'cooling'),
}
PAIRS = {
    'car': (('platform', 'engine'), ('engine', 'transmission')),
    'phone': (('board', 'processor'),),
    'console': (('board', 'processor'),),
}


def whole(value, minimum=1):
    if type(value) is not int or value < minimum:
        raise ValueError('Invalid design quantity')
    return value


class Designs:
    def component_spec(self, owner, product, role, interface, performance, efficiency):
        if (product not in self.lines or self.products[product][0] != owner
                or product in self.component_specs or role not in {r for rs in SCHEMAS.values() for r in rs}
                or not isinstance(interface, str) or not interface.strip()):
            raise ValueError('Invalid or already registered component')
        self.component_specs[product] = dict(role=role, interface=interface,
                                             performance=whole(performance), efficiency=whole(efficiency))

    def preview_design(self, owner, kind, parts, assembly_cost):
        if owner not in self.companies or kind not in SCHEMAS or not isinstance(parts, dict) or set(parts) != set(SCHEMAS[kind]):
            raise ValueError('Missing or unexpected design roles')
        whole(assembly_cost)
        specs = {}
        for role, pid in parts.items():
            if not isinstance(pid, str) or pid not in self.component_specs or self.component_specs[pid]['role'] != role:
                raise ValueError('Component role mismatch')
            specs[role] = self.component_specs[pid]
        for a, b in PAIRS[kind]:
            if specs[a]['interface'] != specs[b]['interface']:
                raise ValueError('Incompatible component interfaces')
        # Supplier list price is a planning estimate, not the actual inventory valuation.
        cost = sum(self.lines[p].cost if self.products[p][0] == owner else self.listings.get(p, self.lines[p].price) for p in parts.values())
        quality = sum(self.lines[p].quality for p in parts.values()) // len(parts)
        main = specs['engine' if kind == 'car' else 'processor']
        return dict(kind=kind, parts=dict(parts), assembly_cost=assembly_cost,
                    estimated_unit_cost=cost + assembly_cost, quality=quality,
                    performance=main['performance'], efficiency=main['efficiency'])

    def _validate_design_launch(self, owner, product, kind, parts, technology, market, price, assembly_cost, plan):
        design = self.preview_design(owner, kind, parts, assembly_cost)
        whole(price); whole(plan, 0)
        if (market not in self.markets or technology not in self.companies[owner].knowledge
                or technology not in self.technologies or product in self.products or product in self.ai_catalog
                or any(self.lines[p].market == market for p in parts.values())):
            raise ValueError('Invalid market, product or unavailable integration technology')
        if any('@'+p in self.markets for p in parts.values()):
            raise ValueError('Reserved component selector collision')
        return design

    def launch_design(self, owner, product, kind, parts, technology, market, price, assembly_cost, plan):
        design = self._validate_design_launch(owner, product, kind, parts, technology, market, price, assembly_cost, plan)
        p = self.prototypes.get(product)
        if p is not None and (p["stage"] != "announced" or
                [p[k] for k in ("owner","kind","parts","technology","market","price","assembly_cost","plan")] !=
                [owner,kind,parts,technology,market,price,assembly_cost,plan]):
            raise ValueError("Prototype must be announced and specification unchanged")
        self.release(owner, product, [technology], defer_commercial=True, prepared=p is not None)
        self.configure(product, market, price, assembly_cost, design['quality'], plan)
        self.recipes[product] = {'@'+p: 1 for p in parts.values()}
        self.designs[product] = deepcopy(design)
        if p is not None: p["stage"] = "launched"
        self._record('design_launched', owner, product)
        return deepcopy(design)
