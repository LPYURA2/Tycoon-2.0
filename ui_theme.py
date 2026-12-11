"""Editable visual resources, independent of the simulation and saved world."""
import json
from pathlib import Path

ASSETS = Path(__file__).resolve().parent / 'assets'


def load_theme(directory=ASSETS):
    data = json.loads((Path(directory) / 'theme.json').read_text(encoding='utf-8'))
    for key, length in [('button_color', 4), ('office_background', 3)]:
        value = data[key]
        if not isinstance(value, list) or len(value) != length or any(type(n) not in (int, float) or not 0 <= n <= 1 for n in value):
            raise ValueError('Invalid color: ' + key)
    for key in ('button_height', 'padding', 'spacing'):
        if type(data[key]) is not int or not 0 <= data[key] <= 100:
            raise ValueError('Invalid dimension: ' + key)
    if data['button_height'] < 40 or type(data['sales_width']) not in (int, float) or not .15 <= data['sales_width'] <= .45:
        raise ValueError('Invalid touch target or sales panel')
    return data


def office_image(edition, directory=ASSETS):
    if edition not in ('automotive', 'technology'):
        raise ValueError('Invalid edition')
    path = Path(directory) / ('office-' + edition + '.png')
    return path if path.is_file() else None
