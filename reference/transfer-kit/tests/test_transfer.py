import collections, hashlib, itertools, json, math, pathlib, random, sys, unittest
ROOT=pathlib.Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'reference/portable'))
import engine as E
C,S,V=E.load_data()
def read(n):return json.loads((ROOT/'data/portable'/n).read_text())
class TransferTests(unittest.TestCase):
 def test_card_counts(self):
  cards=read('cards.json');self.assertEqual(collections.Counter(c['category'] for c in cards),{'planes':220,'weapons':75,'equipment':40,'pilots':30,'support':15,'maneuvers':20});self.assertEqual(len({c['id'] for c in cards}),400)
  self.assertEqual(sum(c.get('classified',False) for c in cards),110)
 def test_aircraft_fidelity(self):
  cards=read('cards.json');self.assertEqual([r['id'] for r in S],list(range(220)))
  for i,s in enumerate(S):
   self.assertEqual(cards[i]['name'],s['name']);self.assertEqual(cards[i]['stats'],s['stats']);self.assertEqual(set(s['stats']),set(E.ATTRS));self.assertTrue(all(1<=n<=100 for n in s['stats'].values()));self.assertEqual(cards[i]['compatible_weapon_ids'],[f'weapons:{j}' for j in C['compatibility'][i]])
  self.assertEqual(sorted(v['parent_id'] for v in V),list(range(110)))
  for j,v in enumerate(V):self.assertEqual(cards[110+j]['variant_definition'],v)
 def test_missions(self):
  m=read('missions.json');self.assertEqual(len(m),50)
  for i,r in enumerate(m):self.assertEqual([r['name'],r['domain'],r['contacts']],C['missions'][i]);self.assertEqual(r['metadata'],C['mission_meta'][i])
 def test_weights(self):
  self.assertEqual(len(E.WEIGHTS),13)
  for w in list(E.WEIGHTS.values())+[w for w in E.AUX if w]:self.assertAlmostEqual(sum(w.values()),1);self.assertTrue(set(w)<=set(E.ATTRS))
 def test_exact_probability(self):
  for ps in ([.5]*5,[.08,.92,.6,.3,.7],[.92]*5,[.08]*5):
   brute=sum(math.prod(p if bit else 1-p for p,bit in zip(ps,bits)) for bits in itertools.product([0,1],repeat=5) if sum(bits)>=3);self.assertAlmostEqual(E.win_probability(ps),brute)
 def test_modifiers(self):
  base=S[0]['stats']; clean=E.adjusted(base,[],C); armed=E.adjusted(base,['weapons:0'],C); damaged=E.adjusted(base,['weapons:0'],C,condition=.5)
  self.assertAlmostEqual(armed['air_combat']-clean['air_combat'],24*.16+3*.6);self.assertLess(damaged['air_combat'],armed['air_combat'])
  for idx,power in [(0,5),(10,7),(20,9),(30,9)]:self.assertAlmostEqual(E.adjusted(base,[f'equipment:{idx}'],C)['avionics']-clean['avionics'],power)
  self.assertAlmostEqual(E.adjusted(base,[],C,pilot={'effect':'accuracy','level':2})['avionics'],clean['avionics']+7)
 def test_squad_aggregation(self):
  ds=[{'stats':dict.fromkeys(E.ATTRS,n)} for n in (50,70)]; s=E.squad_score(ds,'Arrow');self.assertAlmostEqual(s['air_combat'],.65*70+.35*60+3+4);self.assertAlmostEqual(s['strike'],.65*70+.35*60+3)
 def test_resolution(self):
  base=S[0]['stats'];deck=[{'id':0,'stats':E.adjusted(base,['weapons:0'],C),'hull':100,'damage':15}];p=E.plan(E.squad_score(deck),{'kind':'Air superiority','challenge':60});rng=random.Random(42);a=E.resolve(p,deck,rng);self.assertEqual(a,E.resolve(p,deck,random.Random(42)));self.assertTrue(15<=a['damage']['0']<=100);self.assertEqual(a['win'],a['wins']>=3);self.assertEqual(a['rank'],['D','D','D','B','A','S'][a['wins']]);self.assertNotIn('success',p['phases'][0]);observed=sum(E.resolve(p,deck,rng)['win'] for _ in range(10000))/10000;self.assertLess(abs(observed-p['probability']),.025)
 def test_challenge_and_weather(self):
  career=read('starter_career.json');m=E.mission_for(C,0,career);self.assertEqual(m['challenge'],53);self.assertEqual(m['kind'],'Air superiority');clear=E.plan(S[0]['stats'],m);storm=E.plan(S[0]['stats'],dict(m,weather='Storm'));self.assertLess(storm['probability'],clear['probability']);self.assertEqual(clear['phases'][0]['rating']-storm['phases'][0]['rating'],3)
 def test_all_card_effects(self):
  for i,s in enumerate(S):
   p=C['planes'][i]; ability=V[i-110]['ability'] if i>=110 else None; a=E.adjusted(s['stats'],[],C,ability=ability);self.assertTrue(all(0<=n<=115 for n in a.values()))
  for category in ('weapons','equipment'):
   for i in range(len(C[category])):self.assertNotEqual(E.adjusted(S[0]['stats'],[f'{category}:{i}'],C),S[0]['stats'])
  for category,arg in [('pilots','pilot'),('support','support'),('maneuvers','maneuvers')]:
   for card in C[category]:self.assertNotEqual(E.adjusted(S[0]['stats'],[],C,**{arg:[card] if arg=='maneuvers' else card}),S[0]['stats'])
 def test_vectors(self):
  for v in json.loads((ROOT/'tests/simulation_vectors.json').read_text()):
   ds=[]
   for d in v['decks']:
    i=d['id'];opts=d['adjustments'];s=E.adjusted(S[i]['stats'],d['slots'],C,**opts);ds.append(dict(id=i,stats=s,hull=C['planes'][i][1],damage=d['damage']))
   p=E.plan(E.squad_score(ds,v['formation']),v['mission'],v.get('enemy'))
   self.assertAlmostEqual(p['probability'],v['expected_preview']['probability'],places=12)
   self.assertEqual(p,v['expected_preview']);self.assertEqual(ds,v['expected_decks'])
if __name__=='__main__':unittest.main()
