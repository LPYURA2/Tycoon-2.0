import unittest
import xml.etree.ElementTree as ET
from tools.recover_android_save import convert


class AndroidRecoveryTests(unittest.TestCase):
    def test_backup_format(self):
        root = ET.Element('map')
        ET.SubElement(root, 'string', name='world').text = 'owner=Чай\ncommerce=one\\ntwo\n'
        ET.SubElement(root, 'long', name='clock_elapsed', value='12345')
        ET.SubElement(root, 'boolean', name='keep_screen', value='true')
        out = convert(ET.tostring(root, encoding='utf-8'))
        self.assertIn('elapsed=12345\nkeepScreen=true\n', out)
        self.assertIn('world=owner\\=Чай\\ncommerce\\=one\\\\ntwo\\n', out)

    def test_reject_invalid_backup(self):
        for raw in (b'<map/>', b'<!DOCTYPE map><map/>', b'<other/>', b'<map><string name="world">x</string><long name="clock_elapsed" value="30000"/></map>'):
            with self.assertRaises(ValueError):
                convert(raw)
