"""Run one explicitly supervised M3 attempt through the fixed local developer bridge."""
from pathlib import Path
import argparse, datetime, json, os, re, time, uuid

parser=argparse.ArgumentParser()
parser.add_argument('--game-dir',default=str(Path(os.environ['APPDATA'])/'PrismLauncher/instances/26.2/minecraft'))
parser.add_argument('--max-seconds',type=int,default=210)
parser.add_argument('--stop-on-failure',action='store_true')
args=parser.parse_args()
dev=Path(args.game_dir)/'config/crits-addons/dev'
def state(): return json.loads((dev/'status.json').read_text(encoding='utf-8'))
def request(action):
    current=state()
    stamp=datetime.datetime.fromisoformat(re.sub(r'(\.\d{6})\d+',r'\1',current['time']).replace('Z','+00:00'))
    if (datetime.datetime.now(datetime.timezone.utc)-stamp).total_seconds()>5: raise RuntimeError('Developer heartbeat is stale')
    data={'id':str(uuid.uuid4()),'action':action,'issuedAt':datetime.datetime.now(datetime.timezone.utc).isoformat(),'build':current['build']}
    tmp=dev/'trial-request.tmp';tmp.write_text(json.dumps(data));os.replace(tmp,dev/'request.json')
    return data['id']
initial=state();prior=initial.get('trial',{}).get('id')
print('REQUEST',request('queue-m3'),initial['build'],flush=True)
last=None;began=time.monotonic();outcome=None
while time.monotonic()-began<args.max_seconds:
    try:
        s=state();trial=s.get('trial',{})
        key=(trial.get('outcome'),s.get('room'),s.get('clear',{}).get('status'),s.get('camp',{}).get('phase'))
        if key!=last:
            print(json.dumps({'time':s.get('time'),'build':s['build'],'trial':trial,'room':s.get('room'),'health':s.get('health'),'blood':s.get('blood'),'camp':s.get('camp')},ensure_ascii=True),flush=True)
            last=key
        if trial.get('id') and trial['id']!=prior and trial.get('outcome') in ('SUCCESS','FAILURE'):
            outcome=trial['outcome']
            if outcome=='SUCCESS' or args.stop_on_failure or s.get('dungeonEnded'):break
        if outcome and (s.get('dungeonEnded') or not s.get('inDungeon')):break
    except (OSError,json.JSONDecodeError):pass
    time.sleep(1)
if args.stop_on_failure and outcome!='SUCCESS':
    print('STOP',request('stop'),flush=True)
print('RESULT',outcome or 'SUPERVISED_TIMEOUT',flush=True)
