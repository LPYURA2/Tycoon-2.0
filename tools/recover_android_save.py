#!/usr/bin/env python3
"""Convert a backup of old Android debug-build preferences to .tysave."""
import argparse
from pathlib import Path
import xml.etree.ElementTree as ET


def escape_property(value):
    return value.replace('\\', '\\\\').replace('\r', '\\r').replace('\n', '\\n').replace('\t', '\\t').replace(' ', '\\ ').replace('=', '\\=').replace(':', '\\:')


def convert(raw, edition='automotive'):
    if len(raw) > 16 * 1024 * 1024 or b'<!DOCTYPE' in raw.upper():
        raise ValueError('Unsafe or oversized XML')
    root = ET.fromstring(raw)
    if root.tag != 'map':
        raise ValueError('Not Android preferences')
    world = root.find("string[@name='world']")
    if world is None or not world.text:
        raise ValueError('No saved campaign')
    elapsed = root.find("long[@name='clock_elapsed']")
    screen = root.find("boolean[@name='keep_screen']")
    elapsed = int(elapsed.get('value', '0')) if elapsed is not None else 0
    screen = screen.get('value', 'false') if screen is not None else 'false'
    if not 0 <= elapsed < 30000 or screen not in ('true', 'false'):
        raise ValueError('Invalid settings')
    return f'format=tycoon-save-1\nedition={edition}\nelapsed={elapsed}\nkeepScreen={screen}\nworld={escape_property(world.text)}\n'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('input', type=Path)
    parser.add_argument('output', type=Path)
    parser.add_argument('--edition', choices=['automotive', 'technology'], default='automotive')
    args = parser.parse_args()
    if args.input.resolve() == args.output.resolve():
        parser.error('Input and output must differ')
    args.output.write_text(convert(args.input.read_bytes(), args.edition), encoding='utf-8')


if __name__ == '__main__':
    main()
