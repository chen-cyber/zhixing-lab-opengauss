"""Black-box integration tests against a running app and real database.

Creates clearly named fixtures and cancels them at the end. Never resets a DB.
Usage: python scripts/test_api.py --url http://localhost:8080
"""
import argparse,concurrent.futures,json,os,uuid
from datetime import date,timedelta
from pathlib import Path
import requests

p=argparse.ArgumentParser();p.add_argument('--url',default='http://127.0.0.1:8080');a=p.parse_args()
base=a.url.rstrip('/')+'/api';results=[];created=[]
config={}
env=Path(__file__).resolve().parent.parent/'.env'
if env.exists():
    for line in env.read_text(encoding='utf-8').splitlines():
        if '=' in line and not line.startswith('#'):k,v=line.split('=',1);config[k]=v
demo=os.getenv('APP_DEMO_PASSWORD',config.get('APP_DEMO_PASSWORD','LabDemo#2026'))
admin_password=os.getenv('APP_ADMIN_PASSWORD',config.get('APP_ADMIN_PASSWORD','LabAdmin#2026'))
def check(name,condition):
    results.append({'test':name,'pass':bool(condition)})
    if not condition:raise AssertionError(name)
def csrf(s):return s.get(base+'/auth/csrf',timeout=15).json()['token']
def post(s,path,payload,token=True):return s.post(base+path,json=payload,headers={'X-XSRF-TOKEN':csrf(s)} if token else {},timeout=20)
def login(username,password):
    s=requests.Session();s.trust_env=False
    r=post(s,'/auth/login',{'username':username,'password':password});check('login '+username,r.status_code==200);return s
student=login('student',demo);teacher=login('teacher',demo);admin=login('admin',admin_password)
day=date.fromisoformat(student.get(base+'/dashboard',timeout=15).json()['today'])+timedelta(days=23)
def booking(resource=1,start='09:00',end='10:00',purpose='API integration test'):
    return dict(resourceId=resource,startAt=f'{day}T{start}:00',endAt=f'{day}T{end}:00',purpose=purpose,participants=1,idempotencyKey=str(uuid.uuid4()))
try:
    check('unauthenticated access denied',requests.get(base+'/resources',timeout=15).status_code==401)
    check('student cannot read audit',student.get(base+'/audit',timeout=15).status_code==403)
    check('student cannot list others',student.get(base+'/reservations?scope=all',timeout=15).status_code==403)
    check('CSRF enforced',post(student,'/reservations',booking(),False).status_code==403)
    invalid=booking();invalid['participants']=201
    check('server-side validation',post(student,'/reservations',invalid).status_code==400)
    invalid=booking(start='09:15',end='10:15')
    check('half-hour boundary validation',post(student,'/reservations',invalid).status_code==400)
    invalid=booking(resource=6)
    check('maintenance blocks reservations',post(student,'/reservations',invalid).status_code==409)
    injection=requests.Session();injection.trust_env=False
    check('SQL injection cannot log in',post(injection,'/auth/login',{'username':"student' OR '1'='1",'password':'anything'}).status_code==401)
    data=booking(resource=1,start='10:00',end='11:00',purpose='API integration idempotency')
    first=post(student,'/reservations',data);check('create real reservation',first.status_code==201);rid=first.json()['id'];created.append((student,rid))
    again=post(student,'/reservations',data);check('idempotent retry retains same ID',again.status_code==201 and again.json()['id']==rid)
    different=dict(data,purpose='changed payload')
    check('idempotency rejects changed payload',post(student,'/reservations',different).status_code==409)
    check('other user cannot cancel',post(teacher,f'/reservations/{rid}/action',{'action':'CANCEL'}).status_code==403)
    check('student cannot approve',post(student,f'/reservations/{rid}/action',{'action':'APPROVE'}).status_code==403)
    approved=post(admin,f'/reservations/{rid}/action',{'action':'APPROVE','note':'API integration review'})
    check('admin approval persisted',approved.status_code==200 and approved.json()['status']=='APPROVED')
    check('duplicate approval rejected',post(admin,f'/reservations/{rid}/action',{'action':'APPROVE'}).status_code==409)
    adjacent=post(teacher,'/reservations',booking(resource=1,start='11:00',end='12:00'))
    check('adjacent half-open slots allowed',adjacent.status_code==201);created.append((teacher,adjacent.json()['id']))
    sdata=booking(resource=3,start='16:00',end='17:00',purpose='API integration concurrent race');tdata=booking(resource=3,start='16:00',end='17:00',purpose='API integration concurrent race')
    # Separate sessions and pre-fetched CSRF tokens, genuinely parallel requests.
    stoken=csrf(student);ttoken=csrf(teacher)
    def race(args):
        session,payload,token=args
        return session,session.post(base+'/reservations',json=payload,headers={'X-XSRF-TOKEN':token},timeout=20)
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:raced=list(pool.map(race,[(student,sdata,stoken),(teacher,tdata,ttoken)]))
    check('concurrent conflict: exactly one success',sorted(r.status_code for s,r in raced)==[201,409])
    for s,r in raced:
        if r.status_code==201:created.append((s,r.json()['id']))
    check('CSV export returns attachment',student.get(base+'/reservations/export',timeout=15).headers.get('Content-Disposition','').startswith('attachment;'))
    servlet=student.get(a.url.rstrip('/')+'/teaching/servlet?q=%3Cscript%3E',timeout=15)
    check('native Servlet executes',servlet.status_code==200 and 'Servlet' in servlet.text and '<script>' not in servlet.text)
    check('real JDBC reports openGauss',student.get(base+'/teaching/status',timeout=15).json()['database']=='openGauss')
    check('health includes database check',student.get(a.url.rstrip('/')+'/actuator/health',timeout=15).json()['status']=='UP')
finally:
    for s,rid in created:
        r=post(s,f'/reservations/{rid}/action',{'action':'CANCEL','note':'Integration test cleanup'})
        results.append({'test':f'cleanup reservation {rid}','pass':r.status_code==200})
    output=Path(__file__).resolve().parent.parent/'docs'/'api-test-results.json';output.parent.mkdir(exist_ok=True)
    output.write_text(json.dumps({'baseUrl':a.url,'results':results,'passed':sum(r['pass'] for r in results),'total':len(results)},ensure_ascii=False,indent=2),encoding='utf-8')
print(f"{sum(r['pass'] for r in results)}/{len(results)} API integration checks passed")
