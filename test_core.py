import unittest
from core import Company, Technology, World

class WorldTests(unittest.TestCase):
    def setUp(self):
        self.w = World(1974, [Technology('awd', 1970, ('mechanics',), 20), Technology('future', 2000, (), 100)], [Company('Player', 100, {'mechanics'}), Company('Rival', 100, {'mechanics'}), Company('Startup', 10)])

    def test_player_first_persists(self):
        self.assertTrue(self.w.research('Player', 'awd').first)
        self.w.advance()
        self.assertTrue(self.w.release('Player', 'P1', ['awd'])[0].first)
        self.w.advance(5)
        self.assertFalse(self.w.research('Rival', 'awd').first)
        self.assertFalse(self.w.release('Rival', 'R1', ['awd'])[0].first)
        self.assertEqual(self.w.firsts['commercial', 'awd'].company, 'Player')
        self.assertIn('1980: Rival — commercial: awd', self.w.news())

    def test_research_not_commercial_first(self):
        self.w.research('Player', 'awd')
        self.w.research('Rival', 'awd')
        self.assertTrue(self.w.release('Rival', 'R1', ['awd'])[0].first)
        self.assertFalse(self.w.release('Player', 'P1', ['awd'])[0].first)

    def test_era_guard(self):
        with self.assertRaises(ValueError): self.w.research('Player', 'future')
        self.assertEqual(self.w.companies['Player'].cash, 100)
        self.assertEqual(self.w.history, [])

    def test_prerequisites(self):
        with self.assertRaises(ValueError): self.w.research('Startup', 'awd')
        self.assertFalse(self.w.history)

    def test_money(self):
        self.w.companies['Player'].cash = 19
        with self.assertRaises(ValueError): self.w.research('Player', 'awd')
        self.assertEqual(self.w.companies['Player'].cash, 19)

    def test_release_requires_technology(self):
        with self.assertRaises(ValueError): self.w.release('Player', 'P1', ['awd'])
        self.assertFalse(self.w.products)

    def test_duplicate_research(self):
        self.w.research('Player', 'awd')
        with self.assertRaises(ValueError): self.w.research('Player', 'awd')
        self.assertEqual(self.w.companies['Player'].cash, 80)

    def test_no_rewind(self):
        with self.assertRaises(ValueError): self.w.advance(-1)

    def test_rival_can_win(self):
        self.assertTrue(self.w.research('Rival', 'awd').first)
        self.assertFalse(self.w.research('Player', 'awd').first)

if __name__ == '__main__': unittest.main()
