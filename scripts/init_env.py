"""Create local secrets using only Python's standard library."""
from pathlib import Path
import argparse,secrets

parser=argparse.ArgumentParser(description='Initialize Lab Reserve settings; preserves any existing .env')
parser.add_argument('--demo',action='store_true',help='Use documented teaching login passwords. Database passwords stay random.')
args=parser.parse_args()
root=Path(__file__).resolve().parent.parent
path=root/'.env'
if path.exists():
    print('An .env already exists. It has been preserved.');raise SystemExit(0)
password=lambda prefix:prefix+'#'+secrets.token_hex(12)
values={'DB_PASSWORD':password('Lab'),'DB_SUPER_PASSWORD':password('Root'),'DB_BOOTSTRAP_PASSWORD':password('Init'),'APP_ADMIN_PASSWORD':'LabAdmin#2026' if args.demo else password('Admin'),'APP_DEMO_PASSWORD':'LabDemo#2026' if args.demo else password('Demo'),'APP_SEED':'true','APP_PORT':'8080','BIND_HOST':'127.0.0.1','COOKIE_SECURE':'false','DB_URL':'jdbc:opengauss://127.0.0.1:5432/lab_reserve','DB_USER':'lab_app'}
with path.open('w',encoding='utf-8',newline='\n') as output:
    output.write(''.join(k+'='+v+'\n' for k,v in values.items()))
try:path.chmod(0o600)
except OSError:pass
print('Created .env. Login as admin / student / teacher; read their passwords in .env.')
if args.demo:print('Teaching logins: admin / LabAdmin#2026; student or teacher / LabDemo#2026. Do not expose demo accounts publicly.')
