import json
import tempfile
import unittest
from pathlib import Path
from ui_theme import load_theme, office_image
from prepare_android import prepare


class ThemeTests(unittest.TestCase):
    def test_theme_default(self):
        self.assertEqual(load_theme()['button_height'], 46)

    def test_invalid_theme(self):
        with tempfile.TemporaryDirectory() as d:
            p = Path(d) / 'theme.json'; data = load_theme(); data['button_height'] = 1
            p.write_text(json.dumps(data))
            with self.assertRaises(ValueError): load_theme(d)

    def test_independent_edition_art(self):
        with tempfile.TemporaryDirectory() as d:
            p = Path(d) / 'office-automotive.png'; p.touch()
            self.assertEqual(office_image('automotive', d), p)
            self.assertIsNone(office_image('technology', d))
            with self.assertRaises(ValueError): office_image('../bad', d)

    def test_build_resources(self):
        with tempfile.TemporaryDirectory() as d:
            for edition in ('automotive', 'technology'):
                p = Path(d) / edition; prepare(edition, p)
                self.assertEqual(load_theme(p / 'assets'), load_theme())
                self.assertTrue((p / 'office_view.py').is_file())
                self.assertIn('source.include_exts = py,json,png', (p / 'buildozer.spec').read_text())
