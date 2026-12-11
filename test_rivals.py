import json
import tempfile
import unittest
from pathlib import Path
from core import World, Company
import test_design


class RivalTests(unittest.TestCase):
    def fixture(self, profile='value', reserve=100):
        f = test_design.DesignTests()
        w = f.world()
        w.companies['Rival'] = Company('Rival', 2000, {'base','integration'}, True)
        w.plant('Rival', 10)
        w.strategy('Rival', profile, reserve)
        w.rival_candidate('Rival','R','phone',f.parts('phone'),'integration','phone',5,2,60)
        return w,f

    def test_autonomous_full_cycle(self):
        w,f=self.fixture(); w.advance_months(); self.assertEqual(w.prototypes['R']['stage'],'prototype')
        w.advance_months(2); self.assertEqual(w.prototypes['R']['stage'],'announced'); self.assertNotIn(('commercial','integration'),w.firsts)
        w.advance_months(); self.assertEqual(w.prototypes['R']['stage'],'launched'); self.assertGreater(w.lines['R'].sold,0)
        self.assertEqual(w.firsts['commercial','integration'].company,'Rival')
        self.assertEqual(w.input_used['Rival'],{p:10 for p in f.parts('phone').values()})

    def test_profiles_and_budget(self):
        a,_=self.fixture(); b,_=self.fixture('premium'); a.advance_months(4); b.advance_months(4)
        self.assertLess(a.lines['R'].price,b.lines['R'].price)
        w,_=self.fixture(reserve=1990); w.advance_months(6); self.assertFalse(w.prototypes); self.assertEqual(w.companies['Rival'].cash,2000)

    def test_supplier_unavailable(self):
        w,_=self.fixture(); w.wholesale_listing('processor'); w.advance_months(5)
        self.assertFalse(w.prototypes); w.wholesale_listing('processor',10); w.advance_months(4); self.assertGreater(w.lines['R'].sold,0)

    def test_demand_decline_reduces_output(self):
        w,_=self.fixture(); w.advance_months(5); self.assertGreater(w.lines['R'].plan,0)
        w.market('phone',0,100); w.advance_months(); self.assertEqual(w.lines['R'].plan,0)
        w.market('phone',10,100); w.advance_months(); self.assertGreater(w.lines['R'].plan,0)

    def test_inventory_and_price_response(self):
        w,_=self.fixture('premium'); w.advance_months(4); l=w.lines['R']; l.stock=25; price=l.price
        w.advance_months(); self.assertLess(w.lines['R'].price,price); self.assertEqual(w.lines['R'].plan,0)

    def test_never_manage_player(self):
        w,_=self.fixture(); before=w.companies['Player'].cash
        with self.assertRaises(ValueError): w.strategy('Player','premium')
        w.advance_months(8); self.assertEqual(w.companies['Player'].cash,before)

    def test_knowledge_prerequisite(self):
        w,_=self.fixture(); w.companies['Rival'].knowledge.remove('integration'); w.advance_months(8); self.assertFalse(w.prototypes)

    def test_feed_fact_sources(self):
        w,_=self.fixture(); w.advance_months(4); feed=w.public_feed(100)
        self.assertTrue(any(x['important'] for x in feed)); self.assertTrue(any(x['kind']=='review_published' for x in feed))
        for item in feed:
            e=w.history[item['id']]; self.assertEqual((item['year'],item['month'],item['kind'],item['subject']),(e.year,e.month,e.kind,e.subject))
            self.assertEqual(item['important'],e.kind=='commercial' and e.first)
        self.assertFalse(any(x['kind']=='prototype_started' for x in feed))

    def test_feed_pagination(self):
        w,_=self.fixture(); w.advance_months(5); all_items=w.public_feed(100); first=w.public_feed(2); second=w.public_feed(100,first[-1]['id']); self.assertEqual(first+second,all_items)
        with self.assertRaises(ValueError): w.public_feed(0)

    def test_save_resume_and_legacy(self):
        w,_=self.fixture(); w.advance_months(2)
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'save'; w.save(p); r=World.load(p); self.assertEqual(w.snapshot(),r.snapshot()); w.advance_months(10); r.advance_months(10); self.assertEqual(w.snapshot(),r.snapshot()); self.assertEqual(w.public_feed(),r.public_feed())
            old=w.snapshot(); old['version']=5; del old['rivals']; p.write_text(json.dumps(old)); self.assertFalse(World.load(p).strategies)

if __name__ == '__main__': unittest.main()
