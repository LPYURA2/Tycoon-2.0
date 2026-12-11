import tempfile
import unittest
from pathlib import Path
from game_session import Session, EDITIONS, TECH

class SessionTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory(); self.addCleanup(self.tmp.cleanup)
        self.path=Path(self.tmp.name)/'save.json'
    def session(self,edition='automotive'):
        s=Session(edition,self.path); s.new('My Company'); return s
    def test_two_editions_and_save(self):
        for edition,kinds in EDITIONS.items():
            s=self.session(edition); s.advance(); t=Session(edition,self.path); t.load()
            self.assertEqual(t.world.snapshot(),s.world.snapshot()); self.assertEqual(t.owner,'My Company')
            self.assertEqual(set(t.world.markets).intersection(('car','phone','console')),set(kinds))
    def test_wrong_edition(self):
        self.session(); t=Session('technology',self.path)
        with self.assertRaises(ValueError): t.load()
    def test_full_player_cycle(self):
        for edition,kinds in EDITIONS.items():
            for kind in kinds:
                s=self.session(edition); parts={r:v[0] for r,v in s.parts(kind).items()}
                with self.assertRaises(ValueError): s.project('First',kind,parts,220,10)
                s.research(); s.advance(); s.advance(); self.assertIn(TECH,s.world.companies[s.owner].knowledge)
                p=s.project('First',kind,parts,220,10); s.advance(); s.advance(); s.progress(p); s.progress(p); s.advance()
                self.assertGreater(s.world.lines[p].sold,0); self.assertIsNotNone(s.world.adoption[p]); self.assertTrue(s.world.reviews[p])
                s.configure(p,200,5); self.assertEqual(s.world.lines[p].plan,5)
    def test_rival_runs(self):
        s=self.session(); news=[]
        for _ in range(6): news+=s.advance()
        self.assertTrue(news); self.assertGreater(s.world.lines['Northstar car'].sold,0)
        self.assertEqual(len({n['id'] for n in news}),len(news))
    def test_invalid_name_preserves_save(self):
        s=self.session(); before=self.path.read_bytes()
        with self.assertRaises(ValueError): s.new('Atlas Components')
        self.assertEqual(self.path.read_bytes(),before)
    def test_invalid_project_no_mutation(self):
        s=self.session(); before=s.world.snapshot()
        with self.assertRaises(ValueError): s.project('X','phone',{},200,10)
        self.assertEqual(before,s.world.snapshot())

    def test_build_staging(self):
        from prepare_android import prepare, FILES
        for edition in EDITIONS:
            dst=Path(self.tmp.name)/edition; prepare(edition,dst)
            self.assertTrue(all((dst/f).exists() for f in FILES))
            self.assertIn(f'package.name = {edition}',(dst/'buildozer.spec').read_text())
            self.assertIn(repr(edition),(dst/'edition.py').read_text())
