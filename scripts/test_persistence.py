"""Create/check a reservation across a deliberate application/database restart."""
import argparse,json,os,uuid
from datetime import date,timedelta
from pathlib import Path
import requests

p=argparse.ArgumentParser();p.add_argument('mode',choices=['create','check']);p.add_argument('--url',default='http://127.0.0.1:8080');a=p.parse_args()
root=Path(__file__).resolve().parent.parent;record=root/'.run'/'persistence-record.json';record.parent.mkdir(exist_ok=True)
config={}
if (root/'.env').exists():
    for line in (root/'.env').read_text(encoding='utf-8').splitlines():
        if '=' in line:k,v=line.split('=',1);config[k]=v
s=requests.Session();s.trust_env=False;base=a.url.rstrip('/')+'/api'
def post(path,payload):
    token=s.get(base+'/auth/csrf',timeout=15).json()['token']
    return s.post(base+path,json=payload,headers={'X-XSRF-TOKEN':token},timeout=20)
r=post('/auth/login',{'username':'student','password':os.getenv('APP_DEMO_PASSWORD',config.get('APP_DEMO_PASSWORD','LabDemo#2026'))});assert r.status_code==200,r.status_code
if a.mode=='create':
    today=date.fromisoformat(s.get(base+'/dashboard',timeout=15).json()['today']);day=today+timedelta(days=26)
    r=post('/reservations',{'resourceId':2,'startAt':str(day)+'T18:00:00','endAt':str(day)+'T19:00:00','purpose':'Persistence verification '+str(uuid.uuid4()),'participants':1,'idempotencyKey':str(uuid.uuid4())})
    assert r.status_code==201,r.text
    value=r.json();record.write_text(json.dumps({'id':value['id'],'status':value['status'],'purpose':value['purpose']}),encoding='utf-8')
    print('Created persistence record',value['id'])
else:
    before=json.loads(record.read_text());items=s.get(base+'/reservations?pageSize=100',timeout=15).json()['items'];after=next(r for r in items if r['id']==before['id'])
    assert after['status']==before['status'] and after['purpose']==before['purpose']
    cancelled=post('/reservations/'+str(after['id'])+'/action',{'action':'CANCEL','note':'Persistence verification complete'});assert cancelled.status_code==200
    result={'passed':True,'reservationId':after['id'],'statusBefore':before['status'],'statusAfterRestart':after['status'],'cleanupStatus':cancelled.json()['status']}
    output=root/'docs'/'persistence-test-results.json';output.parent.mkdir(exist_ok=True);output.write_text(json.dumps(result,indent=2),encoding='utf-8')
    print('Persistence check passed; reservation',after['id'],'retained across restart')
