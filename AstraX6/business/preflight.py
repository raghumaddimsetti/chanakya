"""Public release checks. No account credentials or customer data needed."""
import os
import re
from urllib.parse import urlsplit, parse_qs
import requests

def check(origin):
    base = urlsplit(origin)
    if (base.scheme != 'https' or not base.hostname or base.path or base.username is not None
            or base.password is not None or base.query or base.fragment
            or not re.fullmatch(r'https://[a-zA-Z0-9.-]+(:[0-9]+)?',origin)):
        raise ValueError("ASTRA_ORIGIN must be the public HTTPS origin without a path")
    for path, expected in [('/privacy','/delete-account'),('/delete-account','purpose=delete')]:
        page=requests.get(origin+path,timeout=12,allow_redirects=False)
        if page.status_code!=200 or expected not in page.text or 'Chanakya' not in page.text:
            raise RuntimeError(path+' must be a public working page')
    response=requests.get(origin+'/login',timeout=12,allow_redirects=False)
    dest=urlsplit(response.headers.get('Location',''))
    args=parse_qs(dest.query)
    if (response.status_code!=302 or dest.scheme!='https' or dest.hostname!='accounts.google.com'
            or args.get('redirect_uri')!=[origin+'/callback'] or not args.get('client_id')):
        raise RuntimeError('Check Google OAuth redirect and public origin')
    print('Public privacy, deletion and Google redirect checks passed. Verify actual sign-in on a phone.')

if __name__=='__main__':
    check(os.environ['ASTRA_ORIGIN'])
