"""Tycoon Core 0.7: deterministic monthly simulation, standard library only."""
from dataclasses import dataclass, field, asdict
import json
from pathlib import Path
import tempfile
import os
from economy import Economy
from lifecycle import Lifecycle
from rivals import Rivals

@dataclass
class Technology:
    id: str
    earliest_year: int
    prerequisites: tuple[str, ...] = ()
    cost: int = 0
    months: int = 0  # legacy fixtures only; scenario projects use positive durations
    def __post_init__(self):
        if type(self.cost) is not int or type(self.months) is not int or min(self.cost, self.months) < 0:
            raise ValueError('Invalid project cost or duration')
        self.prerequisites = tuple(self.prerequisites)

@dataclass
class Company:
    id: str
    cash: int
    knowledge: set[str] = field(default_factory=set)
    autonomous: bool = False
    priorities: tuple[str, ...] = ()
    def __post_init__(self):
        self.knowledge = set(self.knowledge)
        self.priorities = tuple(self.priorities)

@dataclass(frozen=True)
class Event:
    year: int
    kind: str
    company: str
    subject: str
    first: bool = False
    month: int = 1

@dataclass(frozen=True)
class Project:
    company: str
    technology: str
    due: int

class World(Economy, Lifecycle, Rivals):
    def __init__(self, year, technologies, companies, historical=(), month=1):
        if not 1 <= month <= 12:
            raise ValueError('Invalid month')
        self.year, self.month = year, month
        technologies, companies = list(technologies), list(companies)
        self.technologies = {t.id: t for t in technologies}
        self.companies = {c.id: c for c in companies}
        if len(self.technologies) != len(technologies) or len(self.companies) != len(companies):
            raise ValueError('Duplicate IDs')
        self.history, self.firsts, self.products, self.projects = [], {}, {}, {}
        self._init_economy()
        self._init_lifecycle()
        self._init_rivals()
        for e in historical:
            if not 1 <= e.month <= 12 or (e.year, e.month) >= (year, month):
                raise ValueError('Historical facts must precede start')
            self._append(e.year, e.month, e.kind, e.company, e.subject)

    @property
    def tick(self):
        return self.year * 12 + self.month - 1

    def _append(self, year, month, kind, company, subject):
        if self.history and (year, month) < (self.history[-1].year, self.history[-1].month):
            raise ValueError('History cannot go backwards')
        key = (kind, subject)
        first = kind in ('research', 'commercial') and key not in self.firsts
        event = Event(year, kind, company, subject, first, month)
        self.history.append(event)
        if first:
            self.firsts[key] = event
        return event

    def _record(self, kind, company, subject):
        return self._append(self.year, self.month, kind, company, subject)

    def research(self, company_id, tech_id):
        c, t = self.companies[company_id], self.technologies[tech_id]
        key = (company_id, tech_id)
        if tech_id in c.knowledge or key in self.projects:
            raise ValueError('Technology already known or in development')
        if self.year < t.earliest_year or not set(t.prerequisites) <= c.knowledge:
            raise ValueError('Scientific prerequisites missing')
        if c.cash < t.cost:
            raise ValueError('Insufficient funds')
        c.cash -= t.cost
        if t.months:
            p = Project(company_id, tech_id, self.tick + t.months)
            self.projects[key] = p
            return self._record('research_started', company_id, tech_id)
        c.knowledge.add(tech_id)
        return self._record('research', company_id, tech_id)

    def release(self, company_id, product_id, technologies, *, defer_commercial=False, prepared=False):
        c = self.companies[company_id]
        technologies = tuple(dict.fromkeys(technologies))
        if product_id in self.products or not technologies or not set(technologies) <= c.knowledge:
            raise ValueError('Invalid product or unavailable technology')
        if product_id in self.prototypes and not prepared:
            raise ValueError("Product ID reserved by prototype")
        self.products[product_id] = (company_id, self.year, technologies)
        if defer_commercial:
            self.adoption[product_id] = None
            return [self._record("product_released", company_id, product_id)]
        return [self._record('commercial', company_id, t) for t in technologies]

    def _step(self):
        self.year, m = divmod(self.tick + 1, 12)
        self.month = m + 1
        # Stable insertion order resolves same-month events; not a claim of exact real-world priority.
        for key, p in list(self.projects.items()):
            if p.due <= self.tick:
                self.companies[p.company].knowledge.add(p.technology)
                del self.projects[key]
                self._record('research', p.company, p.technology)
        for c in sorted(self.companies.values(), key=lambda c: c.id):
            if not c.autonomous or any(k[0] == c.id for k in self.projects):
                continue
            for tid in c.priorities:
                if tid not in self.technologies or tid in c.knowledge:
                    continue
                try:
                    self.research(c.id, tid)
                except ValueError:
                    continue
                break  # one autonomous decision per month

        self._prototype_step()
        self._rival_step()
        self._economic_step()
        self._review_step()

    def advance_months(self, months=1):
        if type(months) is not int or months <= 0:
            raise ValueError('Time must advance by positive whole months')
        for _ in range(months):
            self._step()

    def advance(self, years=1):
        if type(years) is not int or years <= 0:
            raise ValueError('Time must advance by positive whole years')
        self.advance_months(years * 12)

    def news(self):
        return [f'{e.year}: {e.company} — {"first " if e.first else ""}{e.kind}: {e.subject}' for e in self.history]

    def snapshot(self):
        return {'version': 6, 'year': self.year, 'month': self.month,
                'technologies': [asdict(t) for t in self.technologies.values()],
                'companies': [{**asdict(c), 'knowledge': sorted(c.knowledge)} for c in self.companies.values()],
                'history': [asdict(e) for e in self.history],
                'rivals': self._rivals_snapshot(), 'life': self._life_snapshot(), 'economy': self._economy_snapshot(), 'products': self.products, 'projects': [asdict(p) for p in self.projects.values()]}

    def save(self, path):
        path = Path(path)
        tmp = None
        try:
            with tempfile.NamedTemporaryFile(mode='w', encoding='utf-8', dir=path.parent, delete=False) as f:
                tmp = f.name
                json.dump(self.snapshot(), f, ensure_ascii=False, sort_keys=True)
                f.flush(); os.fsync(f.fileno())
            os.replace(tmp, path)
        finally:
            if tmp and os.path.exists(tmp): os.unlink(tmp)

    @classmethod
    def load(cls, path):
        d = json.loads(Path(path).read_text(encoding='utf-8'))
        if d['version'] not in (1, 2, 3, 4, 5, 6):
            raise ValueError('Unsupported save version')
        w = cls(d['year'], [Technology(**t) for t in d['technologies']],
                [Company(**c) for c in d['companies']], month=d['month'])
        for data in d['history']:
            e = Event(**data)
            if not 1 <= e.month <= 12 or (e.year, e.month) > (w.year, w.month):
                raise ValueError('Invalid history date')
            if w._append(e.year, e.month, e.kind, e.company, e.subject) != e:
                raise ValueError('Inconsistent historical priority')
        w.products = {k: (v[0], v[1], tuple(v[2])) for k,v in d['products'].items()}
        for p_data in d['projects']:
            p = Project(**p_data)
            key = p.company, p.technology
            if key in w.projects or p.company not in w.companies or p.technology not in w.technologies or p.due <= w.tick or p.technology in w.companies[p.company].knowledge:
                raise ValueError('Invalid active project')
            w.projects[key] = p
        if d['version'] in (2, 3, 4, 5, 6):
            w._restore_economy(d['economy'])
        if d["version"] in (5, 6): w._restore_life(d["life"])
        if d["version"] == 6: w._restore_rivals(d["rivals"])
        return w
