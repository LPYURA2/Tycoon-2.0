import unittest, tempfile, json
from pathlib import Path
from core import World, Company, Technology

class EconomyTests(unittest.TestCase):
    def world(self, retail=False):
        w=World(2000,[Technology('base',1900)], [Company('A',1000,{'base'}),Company('B',1000,{'base'},True)])
        w.market('chips',10,20); w.plant('A',20,10); w.release('A','p',['base']); w.configure('p','chips',20,5,80,20,retail)
        return w
    def test_production_and_overhead(self):
        w=self.world(); w.advance_months(); self.assertEqual((w.lines['p'].stock,w.companies['A'].cash),(20,890))
    def test_retail(self):
        w=self.world(True); w.advance_months(); self.assertEqual((w.lines['p'].stock,w.lines['p'].sold,w.companies['A'].cash),(10,10,1090))
    def test_capacity_shared(self):
        w=self.world(); w.release('A','q',['base']); w.configure('q','chips',20,5,80,20,False); w.advance_months(); self.assertEqual(sum(l.produced for l in w.lines.values()),20)
    def test_budget(self):
        w=self.world(); w.companies['A'].cash=29; w.advance_months(); self.assertEqual((w.lines['p'].produced,w.companies['A'].cash),(3,4))
    def test_overhead_unaffordable(self):
        w=self.world(); w.companies['A'].cash=9; w.advance_months(); self.assertEqual(w.lines['p'].produced,0)
    def test_wholesale_conservation(self):
        w=self.world(); w.advance_months(); before=sum(c.cash for c in w.companies.values()); w.offer('o','A','B','p',5,15); w.accept_offer('o','B'); self.assertEqual(sum(c.cash for c in w.companies.values()),before); self.assertEqual(w.holdings['B']['p'],5); self.assertEqual(w.lines['p'].stock,15)
        self.assertEqual(w.accounts['A']['wholesale'],75); self.assertEqual(w.accounts['B']['purchases'],75)
    def test_no_double_acceptance(self):
        w=self.world(); w.advance_months(); w.offer('o','A','B','p',5,15); w.accept_offer('o','B'); before=w.companies['A'].cash
        with self.assertRaises(ValueError): w.accept_offer('o','B')
        self.assertEqual(w.companies['A'].cash,before)
    def test_insufficient_stock_no_mutation(self):
        w=self.world(); w.offer('o','A','B','p',5,15); before=w.snapshot()
        with self.assertRaises(ValueError): w.accept_offer('o','B')
        self.assertEqual(w.companies['B'].cash,1000); self.assertEqual(w.offers['o'].status,'open')
    def test_insufficient_cash(self):
        w=self.world(); w.advance_months(); w.offer('o','A','B','p',5,1000)
        with self.assertRaises(ValueError): w.accept_offer('o','B')
        self.assertEqual(w.lines['p'].stock,20)
    def test_ownership(self):
        w=self.world()
        with self.assertRaises(ValueError): w.offer('o','B','A','p',1,1)
    def test_ai_procurement(self):
        w=self.world(); w.procurement('B','chips',5,16); w.offer('o','A','B','p',5,15); w.advance_months(); self.assertEqual(w.offers['o'].status,'accepted'); w.offer('o2','A','B','p',1,15); w.advance_months(); self.assertEqual(w.offers['o2'].status,'open')
    def test_ai_price(self):
        w=self.world(); w.procurement('B','chips',5,16); w.offer('o','A','B','p',5,17); w.advance_months(); self.assertEqual(w.offers['o'].status,'open')
    def test_rejection(self):
        w=self.world(); w.offer('o','A','B','p',5,15); w.reject_offer('o','B'); w.advance_months(); self.assertEqual(w.offers['o'].status,'rejected')
    def test_competitor_launch_and_market(self):
        w=self.world(True); w.plant('B',20); w.ai_product('B','r',['base'],'chips',20,5,80,20); w.advance_months(); self.assertIn('r',w.products); self.assertEqual(w.lines['p'].sold+w.lines['r'].sold,10); self.assertEqual(w.lines['r'].sold,5)
    def test_quality_price(self):
        w=self.world(True); w.plant('B',20); w.ai_product('B','r',['base'],'chips',10,5,80,20); w.advance_months(); self.assertGreater(w.lines['r'].sold,w.lines['p'].sold)
    def test_save_resume(self):
        w=self.world(True); w.procurement('B','chips',5,20); w.offer('o','A','B','p',5,15); w.advance_months()
        with tempfile.TemporaryDirectory() as d:
            path=Path(d)/'save.json'; w.save(path); r=World.load(path); self.assertEqual(w.snapshot(),r.snapshot()); w.advance(2); r.advance(2); self.assertEqual(w.snapshot(),r.snapshot())
    def test_legacy_save(self):
        w=self.world(); data=w.snapshot(); data['version']=1; del data['economy']
        with tempfile.TemporaryDirectory() as d:
            path=Path(d)/'save.json'; path.write_text(json.dumps(data)); r=World.load(path); self.assertEqual(r.products,w.products); self.assertFalse(r.lines)
    def test_invalid_quantity(self):
        w=self.world()
        for q in (0,-1,True,1.5):
            with self.assertRaises(ValueError): w.offer('o','A','B','p',q,10)
    def test_inventory_identity(self):
        w=self.world(True); w.procurement('B','chips',5,20); w.offer('o','A','B','p',5,15); w.advance(5); l=w.lines['p']; self.assertEqual(l.produced,l.stock+l.sold+l.wholesale)
if __name__=='__main__': unittest.main()
