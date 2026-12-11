import json
import tempfile
import unittest
from pathlib import Path
from core import World, Company, Technology
from design import SCHEMAS


class DesignTests(unittest.TestCase):
    def world(self):
        w = World(2000, [Technology('base', 1900), Technology('integration', 1990, ('base',), 50, 2)],
                  [Company('Supplier', 100000, {'base'}), Company('Player', 100000, {'base'})])
        w.plant('Supplier', 100); w.plant('Player', 10)
        roles = sorted({r for rs in SCHEMAS.values() for r in rs})
        for role in roles:
            w.market(role, 0, 20)
            w.release('Supplier', role, ['base']); w.configure(role, role, 20, 5, 80, 10, False)
            w.component_spec('Supplier', role, role, 'A', 100, 50)
            w.wholesale_listing(role, 10)
        for kind in SCHEMAS: w.market(kind, 10, 100)
        return w

    def parts(self, kind):
        return {r:r for r in SCHEMAS[kind]}

    def launch(self, w, kind='phone'):
        w.research('Player', 'integration'); w.advance_months(2)
        return w.launch_design('Player', 'P', kind, self.parts(kind), 'integration', kind, 100, 5, 10)

    def source(self, w, kind):
        for role in SCHEMAS[kind]: w.sourcing_policy('Player', '@'+role, 10)

    def test_preview_has_no_side_effects(self):
        w=self.world(); before=json.dumps(w.snapshot(),sort_keys=True)
        self.assertEqual(w.preview_design('Player','phone',self.parts('phone'),5)['estimated_unit_cost'],45)
        self.assertEqual(json.dumps(w.snapshot(),sort_keys=True),before)

    def test_requires_research(self):
        w=self.world(); before=json.dumps(w.snapshot(),sort_keys=True)
        with self.assertRaises(ValueError): w.launch_design('Player','P','car',self.parts('car'),'integration','car',100,5,10)
        self.assertEqual(json.dumps(w.snapshot(),sort_keys=True),before)

    def test_missing_role(self):
        w=self.world(); parts=self.parts('car'); del parts['engine']
        with self.assertRaises(ValueError): w.preview_design('Player','car',parts,5)

    def test_wrong_role(self):
        w=self.world(); parts=self.parts('phone'); parts['processor']='battery'
        with self.assertRaises(ValueError): w.preview_design('Player','phone',parts,5)

    def test_incompatible_interface(self):
        w=self.world(); w.release('Supplier','engineB',['base']); w.configure('engineB','engine',20,5,80,10,False)
        w.component_spec('Supplier','engineB','engine','B',120,40)
        parts=self.parts('car'); parts['engine']='engineB'
        with self.assertRaises(ValueError): w.preview_design('Player','car',parts,5)

    def test_all_three_products(self):
        for kind in SCHEMAS:
            with self.subTest(kind=kind):
                w=self.world(); d=self.launch(w,kind); self.source(w,kind); w.advance_months()
                self.assertEqual(w.lines['P'].sold,10); self.assertEqual(w.lines['P'].cost,5)
                self.assertEqual(w.accounts['Player']['purchases'],10*10*len(SCHEMAS[kind]))
                self.assertEqual(w.accounts['Player']['production'],50)
                self.assertEqual(w.accounts['Player']['retail'],1000)
                self.assertEqual(d['quality'],80)
                self.assertEqual(w.input_used['Player'],{r:10 for r in SCHEMAS[kind]})

    def test_wrong_model_does_not_substitute(self):
        w=self.world(); self.launch(w); w.release('Supplier','other',['base']); w.configure('other','processor',20,5,80,10,False)
        w.component_spec('Supplier','other','processor','A',200,70); w.wholesale_listing('other',1)
        self.source(w,'phone'); w.wholesale_listing('processor'); w.advance_months(2)
        self.assertEqual(w.lines['P'].produced,0); self.assertNotIn('other',w.holdings.get('Player',{}))
        self.assertEqual(w.component_needs('Player')['@processor'],10)
        w.wholesale_listing('processor',10); w.advance_months(); self.assertEqual(w.lines['P'].sold,10)

    def test_supplier_ownership(self):
        w=self.world()
        with self.assertRaises(ValueError): w.component_spec('Player','engine','engine','A',1,1)
        with self.assertRaises(ValueError): w.component_spec('Supplier','engine','engine','A',1,1)

    def test_released_bom_is_immutable(self):
        w=self.world(); d=self.launch(w); d['parts']['processor']='battery'
        self.assertEqual(w.designs['P']['parts']['processor'],'processor')
        with self.assertRaises(ValueError): w.recipe('P',{})
        with self.assertRaises(ValueError): w.configure('P','phone',90,1,80,10)
        w.configure('P','phone',90,5,80,5); self.assertEqual(w.lines['P'].plan,5)

    def test_save_resume_and_v3(self):
        w=self.world(); self.launch(w); self.source(w,'phone'); w.advance_months()
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'save'; w.save(p); r=World.load(p); self.assertEqual(w.snapshot(),r.snapshot()); w.advance_months(2); r.advance_months(2); self.assertEqual(w.snapshot(),r.snapshot())
            old=self.world().snapshot(); old['version']=3; del old['economy']['supply']['component_specs']; del old['economy']['supply']['designs']; p.write_text(json.dumps(old)); self.assertFalse(World.load(p).designs)

    def test_invalid_launch_does_not_record_history(self):
        w=self.world(); w.research('Player','integration'); w.advance_months(2); before=json.dumps(w.snapshot(),sort_keys=True)
        with self.assertRaises(ValueError): w.launch_design('Player','P','phone',self.parts('phone'),'integration','phone',0,5,10)
        self.assertEqual(json.dumps(w.snapshot(),sort_keys=True),before)

    def test_exact_selector_reserved(self):
        w=self.world()
        with self.assertRaises(ValueError): w.market('@processor',0,1)


if __name__ == '__main__': unittest.main()
