"""Portable source/data checks; does not execute GDScript."""
import itertools,json,math,pathlib,re,unittest,random
ROOT=pathlib.Path(__file__).resolve().parents[1]
def read(n):return json.loads((ROOT/'data'/f'{n}.json').read_text())
class DataTests(unittest.TestCase):
 def setUp(self):
  self.c=read('catalog'); self.v=read('secret_variants'); self.s=read('card_stats')
 def test_catalog(self):
  self.assertEqual([len(self.c[k]) for k in ('planes','weapons','equipment','missions')],[110,75,40,50]);self.assertEqual(len(self.v),110)
  self.assertEqual(sum(len(read(k)) for k in ('pilots','support','maneuvers')),65)
 def test_ids(self):
  self.assertEqual([r['id'] for r in self.s],list(range(220)))
  self.assertEqual([r['name'] for r in self.s[:110]],[r[0] for r in self.c['planes']])
  self.assertEqual([r['name'] for r in self.s[110:]],[r['designation']+' '+r['nickname'] for r in self.v])
  self.assertEqual(sorted(r['parent_id'] for r in self.v),list(range(110)))
 def test_ratings(self):
  keys=set(self.s[0]['stats']);self.assertEqual(len(keys),12)
  for r in self.s:
   self.assertEqual(set(r['stats']),keys);self.assertTrue(all(1<=x<=100 for x in r['stats'].values()))
   self.assertTrue((ROOT/'art'/f"{r['role'].lower()}.svg").exists())
 def test_mission_weights(self):
  text=(ROOT/'simulation.gd').read_text(); data=text.split('const WEIGHTS = ',1)[1].split('\nconst AUX',1)[0]
  weights=json.loads(data);self.assertEqual(len(weights),13)
  for k,w in weights.items():self.assertAlmostEqual(sum(w.values()),1.0);self.assertTrue(set(w)<=set(self.s[0]['stats']))
 def test_probability_reference(self):
  # Independent exact enumeration cross-check of the dynamic-programming formula.
  for probs in ([.5]*5,[.08,.92,.6,.3,.7],[.92]*5,[.08]*5):
   dp=[1.]+[0.]*5
   for p in probs:
    for j in range(5,0,-1):dp[j]=dp[j]*(1-p)+dp[j-1]*p
    dp[0]*=1-p
   brute=sum(math.prod(p if b else 1-p for p,b in zip(probs,bits)) for bits in itertools.product([0,1],repeat=5) if sum(bits)>=3)
   self.assertAlmostEqual(sum(dp[3:]),brute)
 def test_manual_combat_removed(self):
  s=(ROOT/'main.gd').read_text(); self.assertNotIn('func act(',s);self.assertNotIn('func end_turn(',s);self.assertIn('Sim.resolve(',s);self.assertIn('Sim.plan(',s)
 def test_effects_mapped(self):
  supported={'accuracy','focus','lock','scan','guard','heal','evade','energy','fuel','range','damage','assist','equipment'}
  for k in ('pilots','support','maneuvers'):
   self.assertTrue({r['effect'] for r in read(k)}<=supported)
  self.assertTrue({r['ability']['effect'] for r in self.v}<=supported)
 def test_compatibility(self):
  self.assertEqual(len(self.c['compatibility']),110)
  for ids in self.c['compatibility']:self.assertTrue(all(0<=i<75 for i in ids))
if __name__=='__main__':unittest.main(verbosity=2)
