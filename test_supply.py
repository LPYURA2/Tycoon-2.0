import json
import tempfile
import unittest
from pathlib import Path
from core import World, Company, Technology


class SupplyTests(unittest.TestCase):
    def world(self):
        w = World(2000, [Technology('base', 1900)], [Company('A', 10000, {'base'}), Company('B', 10000, {'base'}, True), Company('C', 10000, {'base'})])
        w.market('chips', 0, 10); w.market('devices', 0, 100)
        w.plant('A', 20); w.plant('C', 20); w.plant('B', 10)
        for seller, pid, quality in [('A', 'a', 80), ('C', 'c', 90)]:
            w.release(seller, pid, ['base']); w.configure(pid, 'chips', 10, 2, quality, 20, False)
        w.release('B', 'd', ['base']); w.configure('d', 'devices', 100, 5, 80, 10, False)
        w.recipe('d', {'chips': 2})
        return w

    def test_no_components_no_output(self):
        w = self.world(); w.advance_months(); self.assertEqual(w.lines['d'].produced, 0)
        self.assertEqual(w.component_needs('B'), {'chips': 20})

    def test_purchased_inputs_consumed(self):
        w = self.world(); w.advance_months(); w.offer('o', 'A', 'B', 'a', 13, 8); w.accept_offer('o', 'B')
        w.advance_months(); self.assertEqual(w.lines['d'].produced, 6)
        self.assertEqual(w.holdings['B']['a'], 1); self.assertEqual(w.input_used['B']['a'], 12)

    def test_listing_requires_consent(self):
        w = self.world(); w.sourcing_policy('B', 'chips', 10); w.advance_months(2)
        self.assertEqual(w.lines['d'].produced, 0); self.assertFalse(w.holdings)

    def test_autonomous_supplier_choice(self):
        w = self.world(); w.wholesale_listing('a', 8); w.wholesale_listing('c', 9); w.sourcing_policy('B', 'chips', 10)
        w.advance_months(2); self.assertEqual(w.lines['d'].produced, 10); self.assertEqual(w.input_used['B'], {'a': 20})
        self.assertEqual(w.accounts['A']['wholesale'], 160); self.assertNotIn('C', [x.company for x in w.history if x.kind == 'spot_purchase'])
        self.assertEqual(w.component_needs('B'), {'chips': 20})

    def test_quality_and_price_limits(self):
        w = self.world(); w.wholesale_listing('a', 6); w.wholesale_listing('c', 9); w.sourcing_policy('B', 'chips', 8, 85)
        w.advance_months(2); self.assertEqual(w.lines['d'].produced, 0)
        w.sourcing_policy('B', 'chips', 9, 85); w.advance_months(); self.assertEqual(w.input_used['B'], {'c': 20})

    def test_own_inventory(self):
        w = self.world(); w.plant('B', 30); w.release('B', 'b', ['base']); w.configure('b', 'chips', 10, 2, 80, 20, False)
        w.advance_months(); self.assertEqual(w.lines['d'].produced, 10); self.assertEqual(w.internal_used['b'], 20)
        self.assertEqual(w.lines['b'].stock, 0); self.assertNotIn('B', w.holdings)

    def test_two_lines_share_stock(self):
        w = self.world(); w.plant('B', 20); w.release('B', 'e', ['base']); w.configure('e', 'devices', 100, 5, 80, 10, False); w.recipe('e', {'chips': 2})
        w.advance_months(); w.offer('o', 'A', 'B', 'a', 20, 8); w.accept_offer('o', 'B'); w.advance_months()
        self.assertEqual(w.lines['d'].produced + w.lines['e'].produced, 10); self.assertEqual(w.holdings['B']['a'], 0)

    def test_contract_consent(self):
        w = self.world(); w.propose_contract('x', 'A', 'B', 'a', 10, 8, 2, 'A')
        with self.assertRaises(ValueError): w.respond_contract('x', 'A', True)
        w.advance_months(2); self.assertEqual(w.contracts['x'].delivered, 0)
        w.respond_contract('x', 'B', True); w.advance_months(2); self.assertEqual(w.contracts['x'].status, 'fulfilled')
        self.assertEqual(w.contracts['x'].delivered, 2); self.assertEqual(w.lines['d'].produced, 10)

    def test_buyer_can_propose(self):
        w = self.world(); w.propose_contract('x', 'A', 'B', 'a', 10, 8, 2, 'B'); w.respond_contract('x', 'A', False)
        w.advance_months(3); self.assertEqual(w.contracts['x'].status, 'rejected'); self.assertEqual(w.contracts['x'].delivered, 0)

    def test_contract_misses_and_priority(self):
        w = self.world(); w.propose_contract('x', 'A', 'B', 'a', 20, 8, 2, 'A'); w.respond_contract('x', 'B', True)
        w.wholesale_listing('a', 5); w.sourcing_policy('B', 'chips', 10); w.advance_months(2)
        c = w.contracts['x']; self.assertEqual((c.seller_misses, c.delivered, c.status), (1, 1, 'ended_with_misses'))
        self.assertEqual(w.accounts['A']['wholesale'], 160); self.assertEqual(w._supplier_reliability('A'), 66)
        self.assertIn('contract_seller_missed', [e.kind for e in w.history])

    def test_buyer_default_preserves_stock(self):
        w = self.world(); w.advance_months(); w.propose_contract('x', 'A', 'B', 'a', 10, 8, 1, 'B'); w.respond_contract('x', 'A', True)
        w.companies['B'].cash = 0; w.advance_months(); c = w.contracts['x']
        self.assertEqual((c.buyer_misses, c.delivered, w.lines['a'].stock), (1, 0, 40)); self.assertEqual(w._supplier_reliability('A'), 100)

    def test_save_resume_and_legacy(self):
        w = self.world(); w.advance_months(); w.propose_contract('x', 'A', 'B', 'a', 10, 8, 3, 'A'); w.respond_contract('x', 'B', True)
        w.advance_months()
        with tempfile.TemporaryDirectory() as d:
            p = Path(d) / 'save.json'; w.save(p); r = World.load(p)
            self.assertEqual(w.snapshot(), r.snapshot()); w.advance_months(3); r.advance_months(3); self.assertEqual(w.snapshot(), r.snapshot())
            data = w.snapshot(); data['version'] = 2; del data['economy']['supply']; p.write_text(json.dumps(data)); old = World.load(p)
            self.assertFalse(old.contracts); self.assertEqual(old.lines['a'], w.lines['a'])

    def test_invalid_recipe_contract(self):
        w = self.world()
        for recipe in ({'chips': 0}, {'chips': True}, {'devices': 1}, {'unknown': 1}):
            with self.assertRaises(ValueError): w.recipe('d', recipe)
        self.assertEqual(w.recipes['d'], {'chips': 2})
        with self.assertRaises(ValueError): w.propose_contract('x', 'C', 'B', 'a', 10, 8, 2, 'B')
        self.assertFalse(w.contracts)

    def test_inventory_conservation(self):
        w = self.world(); w.wholesale_listing('a', 8); w.sourcing_policy('B', 'chips', 10); w.advance_months(8)
        for pid, line in w.lines.items():
            self.assertEqual(line.produced, line.stock + line.sold + line.wholesale + w.internal_used.get(pid, 0))
            self.assertEqual(line.wholesale, sum(x.get(pid, 0) for x in w.holdings.values()) + sum(x.get(pid, 0) for x in w.input_used.values()))


if __name__ == '__main__': unittest.main()
