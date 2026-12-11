import json
import tempfile
import unittest
from pathlib import Path
import test_design
from core import World


class LifecycleTests(unittest.TestCase):
    def setup_world(self):
        fixture = test_design.DesignTests()
        w = fixture.world()
        w.research('Player', 'integration'); w.advance_months(2)
        return w, fixture

    def start(self, w, f, pid='P', owner='Player'):
        w.start_prototype(owner, pid, 'phone', f.parts('phone'), 'integration', 'phone', 100, 5, 10, 2, 60)

    def test_prototype_is_delayed_and_paid(self):
        w,f=self.setup_world(); cash=w.companies['Player'].cash; self.start(w,f)
        self.assertEqual(w.companies['Player'].cash,cash-60)
        w.advance_months(); self.assertEqual(w.prototypes['P']['stage'],'prototype')
        with self.assertRaises(ValueError): w.announce_prototype('Player','P')
        w.advance_months(); self.assertEqual(w.prototypes['P']['stage'],'ready')
        self.assertNotIn('P',w.products)

    def test_announcement_does_not_grant_first(self):
        w,f=self.setup_world(); self.start(w,f); w.advance_months(2); w.announce_prototype('Player','P')
        self.assertNotIn(('commercial','integration'),w.firsts)
        w.launch_prototype('Player','P'); self.assertIsNone(w.adoption['P'])
        w.advance_months(); self.assertEqual(w.lines['P'].sold,0); self.assertFalse(w.reviews)
        self.assertNotIn(('commercial','integration'),w.firsts)

    def test_first_actual_sale_and_review(self):
        w,f=self.setup_world(); self.start(w,f); w.advance_months(2); w.announce_prototype('Player','P'); w.launch_prototype('Player','P'); f.source(w,'phone'); w.advance_months()
        self.assertEqual(w.firsts['commercial','integration'].company,'Player')
        self.assertEqual(w.adoption['P'],w.tick); self.assertEqual(w.lines['P'].sold,10)
        self.assertEqual(len(w.reviews['P']),1); self.assertEqual(set(w.reviews['P'][0]['scores']),{'value','enthusiast'})
        w.advance_months(4); self.assertEqual(len(w.reviews['P']),1)
        self.assertEqual(sum(e.kind=='first_sale' and e.subject=='P' for e in w.history),1)

    def test_later_release_can_sell_first(self):
        w,f=self.setup_world(); w.launch_design('Player','P','phone',f.parts('phone'),'integration','phone',100,5,0)
        w.companies['Supplier'].knowledge.add('integration')
        w.launch_design('Supplier','R','phone',f.parts('phone'),'integration','phone',100,5,1)
        w.advance_months(2); self.assertEqual(w.firsts['commercial','integration'].company,'Supplier')
        f.source(w,'phone'); w.configure('P','phone',100,5,80,10); w.advance_months(2)
        self.assertGreater(w.lines['P'].sold,0); self.assertEqual(w.firsts['commercial','integration'].company,'Supplier')

    def test_b2b_sale_counts_but_no_consumer_review(self):
        w,f=self.setup_world(); w.launch_design('Player','P','phone',f.parts('phone'),'integration','phone',100,5,10)
        w.configure('P','phone',100,5,80,10,False); f.source(w,'phone'); w.advance_months()
        w.offer('sale','Player','Supplier','P',1,100); w.accept_offer('sale','Supplier')
        self.assertEqual(w.adoption['P'],w.tick); w.advance_months(); self.assertNotIn('P',w.reviews)

    def test_price_change_updates_review_and_weight(self):
        w,f=self.setup_world(); w.launch_design('Player','P','phone',f.parts('phone'),'integration','phone',100,5,10); f.source(w,'phone'); w.advance_months()
        initial=w.reviews['P'][0]; w.configure('P','phone',180,5,80,10); w.advance_months(3)
        self.assertEqual(len(w.reviews['P']),2); latest=w.reviews['P'][-1]
        self.assertLess(latest['scores']['value'],initial['scores']['value']); self.assertIn('выше',latest['text']['value'])
        self.assertNotEqual(latest['scores']['value'],latest['scores']['enthusiast'])
        self.assertEqual(w._retail_weight('P',100),max(1,80*100*(80+sum(latest['scores'].values())//5)//18000))

    def test_new_competitor_changes_comparison(self):
        w,f=self.setup_world(); w.launch_design('Player','P','phone',f.parts('phone'),'integration','phone',100,5,10); f.source(w,'phone'); w.advance_months()
        original=w.reviews['P'][0]['scores']['enthusiast']
        w.release('Supplier','fast',['base']); w.configure('fast','processor',20,5,80,10,False)
        w.component_spec('Supplier','fast','processor','A',200,50)
        w.companies['Supplier'].knowledge.add('integration'); w.plant('Supplier',200)
        parts=f.parts('phone'); parts['processor']='fast'
        w.launch_design('Supplier','R','phone',parts,'integration','phone',100,5,10)
        w.advance_months(4)
        self.assertGreater(w.lines['R'].sold,0); self.assertLess(w.reviews['P'][-1]['scores']['enthusiast'],original)
        self.assertIn('уступает',w.reviews['P'][-1]['text']['enthusiast'])

    def test_contract_delivery_counts_as_sale(self):
        w,f=self.setup_world(); w.launch_design('Player','P','phone',f.parts('phone'),'integration','phone',100,5,10)
        w.configure('P','phone',100,5,80,10,False); f.source(w,'phone'); w.advance_months()
        w.propose_contract('contract','Player','Supplier','P',1,100,1,'Player'); w.respond_contract('contract','Supplier',True)
        w.advance_months(); self.assertEqual(w.contracts['contract'].status,'fulfilled'); self.assertEqual(w.adoption['P'],w.tick)

    def test_reservation_and_ownership(self):
        w,f=self.setup_world(); self.start(w,f); before=json.dumps(w.snapshot(),sort_keys=True)
        with self.assertRaises(ValueError): w.release('Player','P',['integration'])
        with self.assertRaises(ValueError): w.launch_design('Player','P','phone',f.parts('phone'),'integration','phone',100,5,10)
        with self.assertRaises(ValueError): w.announce_prototype('Supplier','P')
        self.assertEqual(json.dumps(w.snapshot(),sort_keys=True),before)

    def test_insufficient_budget_no_mutation(self):
        w,f=self.setup_world(); w.companies['Player'].cash=59; before=json.dumps(w.snapshot(),sort_keys=True)
        with self.assertRaises(ValueError): self.start(w,f)
        self.assertEqual(json.dumps(w.snapshot(),sort_keys=True),before)

    def test_save_resume_and_legacy(self):
        w,f=self.setup_world(); self.start(w,f); w.advance_months()
        with tempfile.TemporaryDirectory() as d:
            path=Path(d)/'save'; w.save(path); r=World.load(path); self.assertEqual(w.snapshot(),r.snapshot())
            for x in (w,r):
                x.advance_months(); x.announce_prototype('Player','P'); x.launch_prototype('Player','P'); f.source(x,'phone'); x.advance_months(4)
            self.assertEqual(w.snapshot(),r.snapshot())
            data=w.snapshot(); data['version']=4; del data['life']; path.write_text(json.dumps(data)); old=World.load(path)
            self.assertEqual(old.firsts,w.firsts); self.assertFalse(old.prototypes)


if __name__ == '__main__': unittest.main()
