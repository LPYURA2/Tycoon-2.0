import unittest, tempfile, json
from pathlib import Path
from core import Company, Technology, World, Event

class TimelineTests(unittest.TestCase):
    def world(self):
        return World(1980, [Technology('base', 1950), Technology('chip', 1980, ('base',), 20, 3), Technology('next', 1981, ('chip',), 30, 2)], [Company('Player', 100, {'base'}), Company('Rival', 100, {'base'}, True, ('chip','next'))], [Event(1979,'research','Historical','base'), Event(1979,'commercial','Historical','base')])
    def test_delayed_completion(self):
        w=self.world(); w.research('Player','chip'); w.advance_months(2)
        self.assertNotIn('chip',w.companies['Player'].knowledge)
        w.advance_months(); self.assertIn('chip',w.companies['Player'].knowledge)
        self.assertEqual(w.firsts['research','chip'].company,'Player')
    def test_autonomous_research(self):
        w=self.world(); w.advance_months(4)
        self.assertEqual(w.firsts['research','chip'].company,'Rival')
        self.assertEqual(w.companies['Rival'].cash,80)
    def test_historical_first(self):
        w=self.world(); self.assertFalse(w.release('Player','p',['base'])[0].first)
        self.assertEqual(w.firsts['commercial','base'].company,'Historical')
    def test_pending_cannot_release(self):
        w=self.world(); w.research('Player','chip')
        with self.assertRaises(ValueError): w.release('Player','p',['chip'])
        self.assertFalse(w.products)
    def test_pending_duplicate_no_charge(self):
        w=self.world(); w.research('Player','chip')
        with self.assertRaises(ValueError): w.research('Player','chip')
        self.assertEqual(w.companies['Player'].cash,80)
    def test_next_era(self):
        w=self.world(); w.advance_months(4)
        with self.assertRaises(ValueError): w.research('Rival','next')
        w.advance_months(8); self.assertIn(('Rival','next'),w.projects)
    def test_month_wrap(self):
        w=self.world(); w.advance_months(12); self.assertEqual((w.year,w.month),(1981,1))
    def test_same_time_step_equivalence(self):
        a,b=self.world(),self.world(); a.advance(2)
        for _ in range(24): b.advance_months()
        self.assertEqual(a.snapshot(),b.snapshot())
    def test_save_resume(self):
        w=self.world(); w.research('Player','chip'); w.release('Player','p',['base']); w.advance_months(1)
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'save.json'; w.save(p); r=World.load(p)
            self.assertEqual(w.snapshot(),r.snapshot()); w.advance(2); r.advance(2)
            self.assertEqual(w.snapshot(),r.snapshot())
    def test_invalid_version(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'save.json'; p.write_text(json.dumps({'version':999}))
            with self.assertRaises(ValueError): World.load(p)
    def test_tampered_first(self):
        w=self.world()
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'save.json'; w.save(p); data=json.loads(p.read_text()); data['history'][0]['first']=False; p.write_text(json.dumps(data))
            with self.assertRaises(ValueError): World.load(p)
    def test_future_history_rejected(self):
        with self.assertRaises(ValueError): World(1980,[],[],[Event(1981,'research','X','T')])
    def test_invalid_ticks(self):
        for n in (0,-1,True,1.5):
            with self.assertRaises(ValueError): self.world().advance_months(n)
    def test_budget_stops_ai(self):
        w=self.world(); w.companies['Rival'].cash=0; w.advance(3)
        self.assertNotIn('chip',w.companies['Rival'].knowledge)
        self.assertEqual(w.companies['Rival'].cash,0)

if __name__=='__main__': unittest.main()
