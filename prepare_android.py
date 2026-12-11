"""Prepare two independent Buildozer projects without duplicating core code."""
import argparse
import shutil
from pathlib import Path

FILES = ('main.py','office_view.py','ui_theme.py','game_session.py','core.py','economy.py','supply.py','design.py','lifecycle.py','rivals.py')

def prepare(edition, destination):
    if edition not in ('automotive','technology'): raise ValueError('Invalid edition')
    root=Path(__file__).resolve().parent; dst=Path(destination)
    dst.mkdir(parents=True,exist_ok=True)
    for name in FILES: shutil.copyfile(root/name,dst/name)
    shutil.copytree(root/'assets', dst/'assets', dirs_exist_ok=True)
    (dst/'edition.py').write_text(f'EDITION = {edition!r}\n',encoding='utf-8')
    title='Automotive Empire' if edition=='automotive' else 'Technology Empire'
    (dst/'buildozer.spec').write_text(f'''[app]
title = {title}
package.name = {edition}
package.domain = org.tycoon2
source.dir = .
source.include_exts = py,json,png
version = 0.8.1
requirements = python3,kivy==2.3.1
orientation = landscape
fullscreen = 1
android.api = 35
android.minapi = 24
android.archs = arm64-v8a, armeabi-v7a
android.accept_sdk_license = True

[buildozer]
log_level = 2
warn_on_root = 1
''',encoding='utf-8')

if __name__=='__main__':
    parser=argparse.ArgumentParser(); parser.add_argument('edition',choices=['automotive','technology']); parser.add_argument('destination'); a=parser.parse_args(); prepare(a.edition,a.destination)
